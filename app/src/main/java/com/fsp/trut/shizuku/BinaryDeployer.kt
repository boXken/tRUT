package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Deploys the exploit binary that matches the running kernel.
 *
 * Two assets are shipped:
 *   fps      -> build 1200, Linux 6.1.141-android14-11-o-gf61012bbfa24
 *   fps1310  -> build 1310, Linux 6.1.157-android14-11-o-g00d81d97d759
 *
 * The kernel release is read with `uname -r` through the Shizuku user
 * service, so the app always runs the binary built for that kernel.
 */
object BinaryDeployer {
    private const val TAG = "BinaryDeployer"

    const val ASSET_FPS_NAME = "fps"
    const val DEST_FPS_PATH = "/data/local/tmp/fps"

    const val ASSET_FPS_1310_NAME = "fps1310"
    const val DEST_FPS_1310_PATH = "/data/local/tmp/fps1310"

    private const val KERNEL_1200_TAG = "6.1.141-android14-11-o-gf61012bbfa24"
    private const val KERNEL_1310_TAG = "6.1.157-android14-11-o-g00d81d97d759"

    data class KernelSelection(
        val kernelRelease: String,
        val assetName: String,
        val destPath: String,
        val profileLabel: String,
    )

    sealed class DeploymentResult {
        object Success : DeploymentResult()
        data class Error(val message: String, val cause: Throwable? = null) : DeploymentResult()
    }

    sealed class PrepareResult {
        data class Success(val selection: KernelSelection) : PrepareResult()
        data class Error(val message: String, val cause: Throwable? = null) : PrepareResult()
    }

    /** Last selection made by [selectBinaryForDevice], for UI display. */
    @Volatile
    var lastSelection: KernelSelection? = null
        private set

    private suspend fun ensureUserService(): com.fsp.trut.IUserService? {
        if (!ShizukuManager.isShizukuAvailable() || !ShizukuManager.hasPermission()) {
            return null
        }
        if (ShizukuManager.userService == null) {
            ShizukuManager.bindUserService()
        }
        var retries = 10
        while (ShizukuManager.userService == null && retries > 0) {
            delay(300)
            retries--
        }
        return ShizukuManager.userService
    }

    private fun parseCommandOutput(result: String): String {
        val body = if (result.contains("EXIT_CODE:")) {
            result.substringBeforeLast("EXIT_CODE:")
        } else {
            result
        }
        return body.trim()
    }

    /**
     * Reads `uname -r` through Shizuku and picks the matching asset.
     * Returns null when Shizuku is unavailable or the command fails.
     */
    suspend fun selectBinaryForDevice(): KernelSelection? = withContext(Dispatchers.IO) {
        val userService = ensureUserService() ?: return@withContext null
        val release = try {
            parseCommandOutput(userService.execCommand("uname -r"))
        } catch (e: Exception) {
            Log.e(TAG, "uname -r failed", e)
            return@withContext null
        }
        if (release.isBlank() || release.startsWith("ERROR:")) {
            Log.e(TAG, "uname -r returned: $release")
            return@withContext null
        }

        val selection = when {
            release.contains(KERNEL_1310_TAG) -> KernelSelection(
                kernelRelease = release,
                assetName = ASSET_FPS_1310_NAME,
                destPath = DEST_FPS_1310_PATH,
                profileLabel = "gt6t-1310",
            )
            release.contains(KERNEL_1200_TAG) -> KernelSelection(
                kernelRelease = release,
                assetName = ASSET_FPS_NAME,
                destPath = DEST_FPS_PATH,
                profileLabel = "gt6t-1200",
            )
            else -> {
                // Unknown build: the 1310 binary is dual-profile and will
                // print a clear "unsupported kernel" message instead of
                // silently doing the wrong thing.
                Log.w(TAG, "Unknown kernel '$release'; defaulting to fps1310")
                KernelSelection(
                    kernelRelease = release,
                    assetName = ASSET_FPS_1310_NAME,
                    destPath = DEST_FPS_1310_PATH,
                    profileLabel = "unknown (fps1310 fallback)",
                )
            }
        }
        lastSelection = selection
        Log.i(TAG, "kernel=$release -> ${selection.assetName} (${selection.profileLabel})")
        selection
    }

    /**
     * Selects and deploys the matching binary, chmod 755.
     */
    suspend fun prepareBinary(context: Context): PrepareResult = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isShizukuAvailable()) {
            return@withContext PrepareResult.Error(
                "Shizuku binder is not available or service is not running."
            )
        }
        if (!ShizukuManager.hasPermission()) {
            return@withContext PrepareResult.Error("Shizuku permission has not been granted.")
        }

        val selection = selectBinaryForDevice()
            ?: return@withContext PrepareResult.Error(
                "Could not read kernel version via Shizuku."
            )
        val userService = ensureUserService()
            ?: return@withContext PrepareResult.Error("UserService is not bound.")

        try {
            val bytes = context.assets.open(selection.assetName).use { it.readBytes() }
            Log.d(TAG, "Read asset ${selection.assetName} (${bytes.size} bytes)")

            val success = userService.writeBinaryFile(bytes, selection.destPath)
            if (!success) {
                return@withContext PrepareResult.Error(
                    "Failed to write ${selection.assetName} to ${selection.destPath} via Shizuku UserService."
                )
            }

            Log.i(TAG, "Deployed ${selection.assetName} -> ${selection.destPath}")
            PrepareResult.Success(selection)
        } catch (e: Exception) {
            Log.e(TAG, "Deployment of ${selection.assetName} failed", e)
            PrepareResult.Error("Exception deploying ${selection.assetName}: ${e.message}", e)
        }
    }

    /** Backwards-compatible helper used by the Prepare flow. */
    suspend fun deployFpsBinary(context: Context): DeploymentResult =
        when (val result = prepareBinary(context)) {
            is PrepareResult.Success -> DeploymentResult.Success
            is PrepareResult.Error -> DeploymentResult.Error(result.message, result.cause)
        }

    /** Checks whether [path] exists and is executable via Shizuku shell. */
    suspend fun isBinaryDeployed(path: String): Boolean = withContext(Dispatchers.IO) {
        val userService = ensureUserService() ?: return@withContext false
        try {
            val result = userService.execCommand("test -x $path")
            val exitCode = if (result.contains("EXIT_CODE:")) {
                result.substringAfterLast("EXIT_CODE:").trim().toIntOrNull() ?: -1
            } else -1
            exitCode == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error checking $path", e)
            false
        }
    }

    /** Checks whether the binary selected for this kernel is deployed. */
    suspend fun isSelectedBinaryDeployed(): Boolean {
        val selection = selectBinaryForDevice() ?: return false
        return isBinaryDeployed(selection.destPath)
    }

    /** Legacy name kept for callers that only care about the 1200 binary. */
    suspend fun isFpsBinaryDeployed(): Boolean = isBinaryDeployed(DEST_FPS_PATH)
}

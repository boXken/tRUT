package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Deploys the exploit binary for the running kernel.
 *
 * A single asset is shipped:
 *   gt6t_timer -> quad-profile binary covering
 *                 build 1200, Linux 6.1.141-android14-11-o-gf61012bbfa24
 *                 build 1310, Linux 6.1.157-android14-11-o-g00d81d97d759
 *                 build 1320, Linux 6.1.157-android14-11-o-g81a959b30460
 *                 COS17,      Linux 6.1.157-android14-11-o-gfa18a61ca1b1
 *
 * The kernel release is read with `uname -r` through the Shizuku user
 * service. The binary itself also auto-selects its profile from `uname -r`,
 * so the app only needs to know which label to display.
 */
object BinaryDeployer {
    private const val TAG = "BinaryDeployer"

    const val ASSET_BINARY_NAME = "gt6t_timer"
    const val DEST_BINARY_PATH = "/data/local/tmp/gt6t_timer"

    private const val KERNEL_1200_TAG = "6.1.141-android14-11-o-gf61012bbfa24"
    private const val KERNEL_1310_TAG = "6.1.157-android14-11-o-g00d81d97d759"
    private const val KERNEL_1320_TAG = "6.1.157-android14-11-o-g81a959b30460"
    private const val KERNEL_COS17_TAG = "6.1.157-android14-11-o-gfa18a61ca1b1"

    internal const val UNKNOWN_PROFILE_LABEL = "unknown (gt6t_timer)"

    /** Maps a `uname -r` release string to the profile label shown in the UI. */
    internal fun profileLabelForKernel(release: String): String = when {
        release.contains(KERNEL_COS17_TAG) -> "gt6t-cos17"
        release.contains(KERNEL_1320_TAG) -> "gt6t-1320"
        release.contains(KERNEL_1310_TAG) -> "gt6t-1310"
        release.contains(KERNEL_1200_TAG) -> "gt6t-1200"
        else -> UNKNOWN_PROFILE_LABEL
    }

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

        val profileLabel = profileLabelForKernel(release)
        if (profileLabel == UNKNOWN_PROFILE_LABEL) {
            // The binary is quad-profile and prints a clear "unsupported
            // kernel" message instead of silently doing the wrong thing.
            Log.w(TAG, "Unknown kernel '$release'; quad-profile binary will reject it safely")
        }
        val selection = KernelSelection(
            kernelRelease = release,
            assetName = ASSET_BINARY_NAME,
            destPath = DEST_BINARY_PATH,
            profileLabel = profileLabel,
        )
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

    /** Legacy helper kept for callers that only check the deployed path. */
    suspend fun isFpsBinaryDeployed(): Boolean = isBinaryDeployed(DEST_BINARY_PATH)
}

package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Service to deploy assets binary ('fps') to /data/local/tmp and grant executable permissions.
 */
object BinaryDeployer {
    private const val TAG = "BinaryDeployer"
    const val ASSET_FPS_NAME = "fps"
    const val DEST_FPS_PATH = "/data/local/tmp/fps"

    sealed class DeploymentResult {
        object Success : DeploymentResult()
        data class Error(val message: String, val cause: Throwable? = null) : DeploymentResult()
    }

    /**
     * Deploys the 'fps' asset binary to /data/local/tmp/fps using Shizuku process
     * and sets executable permissions (chmod 755).
     */
    suspend fun deployFpsBinary(context: Context): DeploymentResult = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isShizukuAvailable()) {
            val msg = "Shizuku binder is not available or service is not running."
            Log.e(TAG, msg)
            return@withContext DeploymentResult.Error(msg)
        }

        if (!ShizukuManager.hasPermission()) {
            val msg = "Shizuku permission has not been granted."
            Log.e(TAG, msg)
            return@withContext DeploymentResult.Error(msg)
        }
        
        if (ShizukuManager.userService == null) {
            ShizukuManager.bindUserService()
        }
        var retries = 10
        while (ShizukuManager.userService == null && retries > 0) {
            delay(300)
            retries--
        }
        val userService = ShizukuManager.userService
        if (userService == null) {
            return@withContext DeploymentResult.Error("UserService is not bound.")
        }

        try {
            val bytes = context.assets.open(ASSET_FPS_NAME).use { it.readBytes() }
            Log.d(TAG, "Read asset $ASSET_FPS_NAME binary (${bytes.size} bytes)")

            val success = userService.writeBinaryFile(bytes, DEST_FPS_PATH)
            if (!success) {
                val errorMsg = "Failed to write binary to $DEST_FPS_PATH via Shizuku UserService."
                Log.e(TAG, errorMsg)
                return@withContext DeploymentResult.Error(errorMsg)
            }

            Log.i(TAG, "Successfully wrote and granted executable permissions to $DEST_FPS_PATH")
            DeploymentResult.Success

        } catch (e: Exception) {
            val errorMsg = "Exception occurred during deployment of $ASSET_FPS_NAME: ${e.message}"
            Log.e(TAG, errorMsg, e)
            DeploymentResult.Error(errorMsg, e)
        }
    }

    /**
     * Checks whether /data/local/tmp/fps exists and is executable via Shizuku shell.
     */
    suspend fun isFpsBinaryDeployed(): Boolean = withContext(Dispatchers.IO) {
        if (!ShizukuManager.isShizukuAvailable() || !ShizukuManager.hasPermission()) {
            return@withContext false
        }
        if (ShizukuManager.userService == null) {
            ShizukuManager.bindUserService()
        }
        var retries = 10
        while (ShizukuManager.userService == null && retries > 0) {
            delay(300)
            retries--
        }
        val userService = ShizukuManager.userService ?: return@withContext false
        
        return@withContext try {
            val result = userService.execCommand("test -x $DEST_FPS_PATH")
            val exitCode = if (result.contains("EXIT_CODE:")) {
                result.substringAfterLast("EXIT_CODE:").trim().toIntOrNull() ?: -1
            } else -1
            exitCode == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if $DEST_FPS_PATH exists and is executable", e)
            false
        }
    }
}

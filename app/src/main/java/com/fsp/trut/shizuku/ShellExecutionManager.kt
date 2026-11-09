package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Shell Execution Manager for running Shizuku process commands.
 */
object ShellExecutionManager {
    private const val TAG = "ShellExecutionManager"

    const val TARGET_COMMAND = "/data/local/tmp/fps target"
    const val FAKE_DETACHED_COMMAND = "nohup /data/local/tmp/fps fake > /data/local/tmp/fps_fake.log 2>&1 &"

    /**
     * Executes a given shell command via ShizukuManager.newProcess.
     * Streams stdout and stderr line-by-line and returns the exit code.
     */
    private suspend fun ProducerScope<String>.executeCommand(command: String, logLabel: String = "EXEC"): Int {
        send("[$logLabel] $command")
        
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
            send("[ERROR] UserService is not bound.")
            return -1
        }
        
        return try {
            val result = userService.execCommand(command)
            
            val output = if (result.contains("EXIT_CODE:")) {
                result.substringBeforeLast("EXIT_CODE:")
            } else {
                result
            }
            
            val exitCode = if (result.contains("EXIT_CODE:")) {
                result.substringAfterLast("EXIT_CODE:").trim().toIntOrNull() ?: -1
            } else -1
            
            output.lines().forEach { line ->
                if (line.isNotBlank()) send("[STDOUT/STDERR] $line")
            }
            
            send("[PROCESS ENDED] Exit code: $exitCode")
            exitCode
        } catch (e: Exception) {
            send("[ERROR] ${e.message}")
            -1
        }
    }

    /**
     * Prepare Action:
     * Deploys asset binary 'fps' to /data/local/tmp/fps via Shizuku UserService
     * and executes /data/local/tmp/fps target.
     * Streams stdout/stderr and status logs.
     */
    fun prepareBinaryAndRunTarget(context: Context): Flow<String> = channelFlow {
        if (!ShizukuManager.isShizukuAvailable()) {
            send("[ERROR] Shizuku service is not running or binder is dead.")
            return@channelFlow
        }
        if (!ShizukuManager.hasPermission()) {
            send("[ERROR] Shizuku permission not granted.")
            return@channelFlow
        }

        send("[PREPARE] Deploying assets/fps binary to ${BinaryDeployer.DEST_FPS_PATH}...")
        when (val result = BinaryDeployer.deployFpsBinary(context)) {
            is BinaryDeployer.DeploymentResult.Success -> {
                send("[PREPARE] Binary copied to ${BinaryDeployer.DEST_FPS_PATH} and permissions set to 755.")
            }
            is BinaryDeployer.DeploymentResult.Error -> {
                send("[ERROR] Failed to deploy binary: ${result.message}")
                return@channelFlow
            }
        }

        executeCommand(TARGET_COMMAND, logLabel = "TARGET EXEC")
    }.flowOn(Dispatchers.IO)

    /**
     * Start Action:
     * Executes '/data/local/tmp/fps fake' as a detached process inside Shizuku shell.
     * Streams command launch, output/stderr, exit code, and confirmation logs.
     */
    fun runStartFakeDetached(): Flow<String> = channelFlow {
        if (!ShizukuManager.isShizukuAvailable()) {
            send("[ERROR] Shizuku service is not running or binder is dead.")
            return@channelFlow
        }
        if (!ShizukuManager.hasPermission()) {
            send("[ERROR] Shizuku permission not granted.")
            return@channelFlow
        }

        try {
            val exitCode = executeCommand(FAKE_DETACHED_COMMAND, logLabel = "EXEC DETACHED")
            send("[DETACHED LAUNCHED] Shell exited with code $exitCode. Detached process running in background (/data/local/tmp/fps_fake.log).")
        } catch (e: Exception) {
            Log.e(TAG, "Error executing start fake detached command", e)
            send("[ERROR] Exception: ${e.message}")
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Runs '/data/local/tmp/fps <arg>' via Shizuku shell process.
     * Supports "target", "probe", "fake", etc.
     * Streams stdout and stderr line-by-line to log flow.
     */
    fun runSingleCommand(arg: String): Flow<String> = channelFlow {
        if (!ShizukuManager.isShizukuAvailable()) {
            send("[ERROR] Shizuku service is not running or binder is dead.")
            return@channelFlow
        }
        if (!ShizukuManager.hasPermission()) {
            send("[ERROR] Shizuku permission not granted.")
            return@channelFlow
        }

        val command = "/data/local/tmp/fps $arg"
        try {
            executeCommand(command, logLabel = "SINGLE EXEC")
        } catch (e: Exception) {
            Log.e(TAG, "Error executing single command: $command", e)
            send("[ERROR] Exception: ${e.message}")
        }
    }.flowOn(Dispatchers.IO)
}

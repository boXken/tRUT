package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlin.text.isNotBlank

/**
 * Shell Execution Manager for running Shizuku process commands.
 *
 * A single quad-profile binary (gt6t_timer) is deployed for every supported
 * kernel and auto-selects its profile from `uname -r` at startup:
 *   6.1.141 (build 1200), 6.1.157 (build 1310), 6.1.157 (build 1320),
 *   6.1.157 (COS17 / 17.0.1.200)
 */
object ShellExecutionManager {
    private const val TAG = "ShellExecutionManager"

    private const val DETACHED_LOG_PATH = "/data/local/tmp/gt6t_fake.log"

    private fun targetCommand(path: String) = "$path target"

    private fun fakeDetachedCommand(path: String) =
        "nohup $path fake > $DETACHED_LOG_PATH 2>&1 &"

    private fun singleCommand(path: String, arg: String) = "$path $arg"

    /**
     * Executes a given shell command via ShizukuManager.newProcess.
     * Streams stdout and stderr line-by-line and returns the exit code.
     */
    private suspend fun ProducerScope<String>.executeCommand(
        command: String,
        logLabel: String = "EXEC"
    ): Int {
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
     * Detects the kernel, deploys the matching asset, and prints the
     * selection so it is visible in the on-screen log.
     */
    private suspend fun ProducerScope<String>.prepare(
        context: Context
    ): BinaryDeployer.KernelSelection? {
        send("[PREPARE] Detecting kernel version via Shizuku...")
        return when (val result = BinaryDeployer.prepareBinary(context)) {
            is BinaryDeployer.PrepareResult.Success -> {
                val selection = result.selection
                send("[PREPARE] Kernel: ${selection.kernelRelease}")
                send("[PREPARE] Profile: ${selection.profileLabel}")
                send(
                    "[PREPARE] Deployed assets/${selection.assetName} -> " +
                        "${selection.destPath} (chmod 755)"
                )
                selection
            }
            is BinaryDeployer.PrepareResult.Error -> {
                send("[ERROR] Failed to deploy binary: ${result.message}")
                null
            }
        }
    }

    /**
     * Prepare Action:
     * Detects the kernel, deploys the matching binary, then runs `<binary> target`.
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

        val selection = prepare(context) ?: return@channelFlow
        executeCommand(targetCommand(selection.destPath), logLabel = "TARGET EXEC")
    }.flowOn(Dispatchers.IO)

    /**
     * Start Action:
     * Detects the kernel, deploys the matching binary, and runs `<binary> fake`.
     * - If [isDetached] is true: runs via `nohup ... &` in the background.
     * - If [isDetached] is false: runs directly attached so live stdout/stderr streams to the terminal console!
     */
    fun runStartFake(context: Context, isDetached: Boolean): Flow<String> = channelFlow {
        if (!ShizukuManager.isShizukuAvailable()) {
            send("[ERROR] Shizuku service is not running or binder is dead.")
            return@channelFlow
        }
        if (!ShizukuManager.hasPermission()) {
            send("[ERROR] Shizuku permission not granted.")
            return@channelFlow
        }

        val selection = prepare(context) ?: return@channelFlow
        if (isDetached) {
            try {
                val exitCode = executeCommand(
                    fakeDetachedCommand(selection.destPath),
                    logLabel = "EXEC DETACHED"
                )
                send(
                    "[DETACHED LAUNCHED] Shell exited with code $exitCode. " +
                        "Detached process running in background ($DETACHED_LOG_PATH)."
                )
                delay(500)
                readLogFileInternal(this)
            } catch (e: Exception) {
                Log.e(TAG, "Error executing start fake detached command", e)
                send("[ERROR] Exception: ${e.message}")
            }
        } else {
            send("[ATTACHED EXEC] Running ${selection.destPath} fake live...")
            executeCommand(singleCommand(selection.destPath, "fake"), logLabel = "FAKE EXEC")
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Legacy helper kept for backward compatibility.
     */
    fun runStartFakeDetached(context: Context): Flow<String> = runStartFake(context, isDetached = true)

    /**
     * Reads and streams the current contents of `/data/local/tmp/gt6t_fake.log`.
     */
    fun readDetachedLog(): Flow<String> = channelFlow {
        readLogFileInternal(this)
    }.flowOn(Dispatchers.IO)

    private suspend fun readLogFileInternal(scope: ProducerScope<String>) {
        val userService = ShizukuManager.userService
        if (userService == null) {
            scope.send("[ERROR] UserService is not bound.")
            return
        }
        try {
            scope.send("[LOG READ] Fetching $DETACHED_LOG_PATH...")
            val result = userService.execCommand("cat $DETACHED_LOG_PATH")
            val output = if (result.contains("EXIT_CODE:")) {
                result.substringBeforeLast("EXIT_CODE:")
            } else {
                result
            }
            val lines = output.lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) {
                scope.send("[LOG READ] File $DETACHED_LOG_PATH is empty or not created yet.")
            } else {
                lines.forEach { line ->
                    scope.send("[BG LOG] $line")
                }
            }
        } catch (e: Exception) {
            scope.send("[ERROR] Failed to read log file: ${e.message}")
        }
    }

    /**
     * Runs `<selected binary> <arg>` via the Shizuku shell process.
     * Supports "target", "probe", "fake", etc.
     */
    fun runSingleCommand(context: Context, arg: String): Flow<String> = channelFlow {
        if (!ShizukuManager.isShizukuAvailable()) {
            send("[ERROR] Shizuku service is not running or binder is dead.")
            return@channelFlow
        }
        if (!ShizukuManager.hasPermission()) {
            send("[ERROR] Shizuku permission not granted.")
            return@channelFlow
        }

        val selection = prepare(context) ?: return@channelFlow
        val command = singleCommand(selection.destPath, arg)
        try {
            executeCommand(command, logLabel = "SINGLE EXEC")
        } catch (e: Exception) {
            Log.e(TAG, "Error executing single command: $command", e)
            send("[ERROR] Exception: ${e.message}")
        }
    }.flowOn(Dispatchers.IO)
}

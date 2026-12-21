package com.fsp.trut.shizuku

import android.content.Context
import android.util.Log
import com.fsp.trut.IUserService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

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

    const val DETACHED_LOG_PATH = "/data/local/tmp/gt6t_fake.log"
    private const val STREAM_POLL_INTERVAL_MS = 150L

    sealed class EnsureBinaryResult {
        data class Skipped(val selection: BinaryDeployer.KernelSelection) : EnsureBinaryResult()
        data class Deployed(val selection: BinaryDeployer.KernelSelection) : EnsureBinaryResult()
        data class Error(val message: String) : EnsureBinaryResult()
    }

    sealed class StreamEvent {
        data class Line(val text: String) : StreamEvent()
        data class Finished(val exitCode: Int) : StreamEvent()
        data class Failed(val message: String) : StreamEvent()
    }

    private suspend fun ensureUserService(): IUserService? {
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

    /**
     * Checks whether the binary is already executable at its destination path.
     * If so, skips copying; otherwise deploys it via Shizuku UserService.
     */
    suspend fun ensureBinaryDeployed(context: Context): EnsureBinaryResult =
        withContext(Dispatchers.IO) {
            if (!ShizukuManager.isShizukuAvailable()) {
                return@withContext EnsureBinaryResult.Error("Shizuku service is not running.")
            }
            if (!ShizukuManager.hasPermission()) {
                return@withContext EnsureBinaryResult.Error("Shizuku permission not granted.")
            }

            val selection = BinaryDeployer.selectBinaryForDevice()
            if (selection != null && BinaryDeployer.isBinaryDeployed(selection.destPath)) {
                return@withContext EnsureBinaryResult.Skipped(selection)
            }

            when (val result = BinaryDeployer.prepareBinary(context)) {
                is BinaryDeployer.PrepareResult.Success -> EnsureBinaryResult.Deployed(result.selection)
                is BinaryDeployer.PrepareResult.Error -> EnsureBinaryResult.Error(result.message)
            }
        }

    /**
     * Truncates any previous detached log and launches `<binary> fake` via nohup.
     * Uses a non-blocking launcher so inherited FDs from the parked child never
     * hang the Shizuku shell call.
     */
    suspend fun launchDetachedFake(destPath: String): Result<Int> = withContext(Dispatchers.IO) {
        val userService = ensureUserService()
            ?: return@withContext Result.failure(IllegalStateException("UserService is not bound."))
        try {
            // Truncate old log synchronously (returns immediately)
            userService.execCommand(": > $DETACHED_LOG_PATH")

            // Launch detached without blocking on child FDs/pipe EOF
            val command = "nohup $destPath fake </dev/null >$DETACHED_LOG_PATH 2>&1 &"
            val started = userService.startProcess("detached-fake-launcher", command)
            if (started) {
                Result.success(0)
            } else {
                Result.failure(IllegalStateException("Failed to launch detached shell process"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching detached fake", e)
            Result.failure(e)
        }
    }

    /**
     * Reads non-blank lines from `/data/local/tmp/gt6t_fake.log` for incremental polling.
     * Returns `null` if UserService is unbound or the read fails.
     */
    suspend fun fetchDetachedLogLines(): List<String>? = withContext(Dispatchers.IO) {
        val userService = ShizukuManager.userService ?: return@withContext null
        try {
            val result = userService.execCommand("cat $DETACHED_LOG_PATH 2>/dev/null")
            val output = if (result.contains("EXIT_CODE:")) {
                result.substringBeforeLast("EXIT_CODE:")
            } else {
                result
            }
            output.lines().filter { it.isNotBlank() }
        } catch (e: Exception) {
            Log.e(TAG, "Error polling detached log", e)
            null
        }
    }

    /**
     * Starts a killable shell command under [sessionId] and emits stdout/stderr
     * lines incrementally until it finishes or the collector is cancelled.
     */
    fun streamCommand(sessionId: String, command: String): Flow<StreamEvent> = channelFlow {
        val userService = ensureUserService()
        if (userService == null) {
            send(StreamEvent.Failed("UserService is not bound."))
            return@channelFlow
        }

        val started = try {
            userService.startProcess(sessionId, command)
        } catch (e: Exception) {
            send(StreamEvent.Failed("Failed to start process: ${e.message}"))
            return@channelFlow
        }
        if (!started) {
            send(StreamEvent.Failed("Failed to start shell process."))
            return@channelFlow
        }

        while (true) {
            val chunk = runCatching { userService.readProcessOutput(sessionId) }.getOrDefault("")
            if (chunk.isNotEmpty()) {
                chunk.lines().forEach { line ->
                    if (line.isNotBlank()) send(StreamEvent.Line(line))
                }
            }
            val running = runCatching { userService.isProcessRunning(sessionId) }.getOrDefault(false)
            if (!running) {
                // Final drain after exit
                val tail = runCatching { userService.readProcessOutput(sessionId) }.getOrDefault("")
                if (tail.isNotEmpty()) {
                    tail.lines().forEach { line ->
                        if (line.isNotBlank()) send(StreamEvent.Line(line))
                    }
                }
                val exitCode = runCatching { userService.getProcessExitCode(sessionId) }.getOrDefault(-1)
                send(StreamEvent.Finished(exitCode))
                return@channelFlow
            }
            delay(STREAM_POLL_INTERVAL_MS)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Forcibly terminates the running process associated with [sessionId].
     */
    suspend fun killSession(sessionId: String) = withContext(Dispatchers.IO) {
        val userService = ShizukuManager.userService ?: return@withContext
        runCatching { userService.killProcess(sessionId) }
            .onFailure { Log.e(TAG, "Failed to kill session $sessionId", it) }
    }
}

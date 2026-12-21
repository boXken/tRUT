package com.fsp.trut.ui

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fsp.trut.shizuku.BinaryDeployer
import com.fsp.trut.shizuku.ShellExecutionManager
import com.fsp.trut.shizuku.ShizukuManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.util.Locale

enum class ShizukuPermissionStatus {
    GRANTED,
    DENIED,
    NOT_AVAILABLE
}

sealed class BinaryDeploymentStatus {
    object NotDeployed : BinaryDeploymentStatus()
    object Deploying : BinaryDeploymentStatus()
    object Deployed : BinaryDeploymentStatus()
    data class Error(val message: String) : BinaryDeploymentStatus()
}

data class DiagnosticSessionState(
    val isOpen: Boolean = false,
    val isRunning: Boolean = false,
    val lines: List<String> = emptyList(),
    val exitCode: Int? = null
)

data class MainUiState(
    val shizukuPermissionState: ShizukuPermissionStatus = ShizukuPermissionStatus.NOT_AVAILABLE,
    val isUserServiceBound: Boolean = false,
    val binaryDeploymentState: BinaryDeploymentStatus = BinaryDeploymentStatus.NotDeployed,
    val isExecuting: Boolean = false,
    val isDetachedMode: Boolean = true,
    val logs: List<String> = emptyList(),
    val elapsedSeconds: Float = 0f,
    val runResultLabel: String? = null,
    val kernelRelease: String = "unknown",
    val selectedProfile: String = "auto",
    val diagnosticSessions: Map<String, DiagnosticSessionState> = emptyMap(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var mainRunJob: Job? = null
    private var timerJob: Job? = null
    private val diagnosticJobs = mutableMapOf<String, Job>()

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuManager.REQUEST_CODE_SHIZUKU_PERMISSION) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                _uiState.update { it.copy(shizukuPermissionState = ShizukuPermissionStatus.GRANTED) }
                updateShizukuPermissionState()
            } else {
                _uiState.update {
                    it.copy(
                        shizukuPermissionState = ShizukuPermissionStatus.DENIED,
                        isUserServiceBound = false
                    )
                }
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        updateShizukuPermissionState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        _uiState.update {
            it.copy(
                shizukuPermissionState = ShizukuPermissionStatus.NOT_AVAILABLE,
                isUserServiceBound = false
            )
        }
    }

    private val userServiceConnectionListener = object : ShizukuManager.UserServiceConnectionListener {
        override fun onUserServiceConnected() {
            _uiState.update { it.copy(isUserServiceBound = true) }
            checkBinaryStatus()
        }

        override fun onUserServiceDisconnected() {
            _uiState.update { it.copy(isUserServiceBound = false) }
        }
    }

    init {
        ShizukuManager.addPermissionResultListener(permissionResultListener)
        ShizukuManager.addBinderReceivedListener(binderReceivedListener)
        ShizukuManager.addBinderDeadListener(binderDeadListener)
        ShizukuManager.addUserServiceConnectionListener(userServiceConnectionListener)
        updateShizukuPermissionState()
    }

    fun setDetachedMode(enabled: Boolean) {
        _uiState.update { it.copy(isDetachedMode = enabled) }
    }

    fun updateShizukuPermissionState() {
        val newState = when {
            !ShizukuManager.isShizukuAvailable() -> ShizukuPermissionStatus.NOT_AVAILABLE
            ShizukuManager.hasPermission() -> ShizukuPermissionStatus.GRANTED
            else -> ShizukuPermissionStatus.DENIED
        }
        _uiState.update { it.copy(shizukuPermissionState = newState) }
        if (newState == ShizukuPermissionStatus.GRANTED) {
            if (!ShizukuManager.isUserServiceBound()) {
                ShizukuManager.bindUserService()
            } else {
                _uiState.update { it.copy(isUserServiceBound = true) }
                checkBinaryStatus()
            }
        } else {
            _uiState.update {
                it.copy(
                    isUserServiceBound = false,
                    binaryDeploymentState = BinaryDeploymentStatus.NotDeployed
                )
            }
        }
    }

    fun checkBinaryStatus() {
        if (!ShizukuManager.hasPermission()) {
            _uiState.update { it.copy(binaryDeploymentState = BinaryDeploymentStatus.NotDeployed) }
            return
        }
        viewModelScope.launch {
            val selection = BinaryDeployer.selectBinaryForDevice()
            if (selection != null) {
                _uiState.update {
                    it.copy(
                        kernelRelease = selection.kernelRelease,
                        selectedProfile = selection.profileLabel
                    )
                }
            }
            val exists = if (selection != null) {
                BinaryDeployer.isBinaryDeployed(selection.destPath)
            } else {
                false
            }
            _uiState.update {
                it.copy(
                    binaryDeploymentState = if (exists) {
                        BinaryDeploymentStatus.Deployed
                    } else {
                        BinaryDeploymentStatus.NotDeployed
                    }
                )
            }
        }
    }

    fun checkPermissionAndRequest() {
        if (!ShizukuManager.isShizukuAvailable()) {
            _uiState.update { it.copy(shizukuPermissionState = ShizukuPermissionStatus.NOT_AVAILABLE) }
            appendLog("[ERROR] Shizuku service is not running.")
            return
        }
        if (ShizukuManager.hasPermission()) {
            _uiState.update { it.copy(shizukuPermissionState = ShizukuPermissionStatus.GRANTED) }
            checkBinaryStatus()
        } else {
            ShizukuManager.requestPermission()
        }
    }

    /**
     * Primary Start action on the Control screen:
     * - Clears Logs and starts fresh.
     * - Starts a 30s elapsed timer.
     * - Stage 1: deploys binary if missing, otherwise logs SKIPPED.
     * - Stage 2: executes binary (detached default or live based on Debug setting).
     * - Prints separator line `-------------------------` and streams/polls output.
     * - Stops on success signature, fail signature, or 30s timeout (stuck -> cancels flow + toast).
     */
    fun runStartFake(context: Context = getApplication()) {
        cancelMainRun()

        val isDetached = _uiState.value.isDetachedMode
        val startTimeMs = System.currentTimeMillis()

        _uiState.update {
            it.copy(
                logs = emptyList(),
                isExecuting = true,
                elapsedSeconds = 0f,
                runResultLabel = null,
                binaryDeploymentState = BinaryDeploymentStatus.Deploying
            )
        }

        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000f
                _uiState.update { it.copy(elapsedSeconds = elapsed) }
                delay(TIMER_TICK_MS)
            }
        }

        mainRunJob = viewModelScope.launch {
            try {
                // Stage 1: Deploy (or skip if already deployed)
                val selection = when (val ensure = ShellExecutionManager.ensureBinaryDeployed(context)) {
                    is ShellExecutionManager.EnsureBinaryResult.Skipped -> {
                        appendLog("copying binary ... SKIPPED")
                        _uiState.update {
                            it.copy(
                                kernelRelease = ensure.selection.kernelRelease,
                                selectedProfile = ensure.selection.profileLabel,
                                binaryDeploymentState = BinaryDeploymentStatus.Deployed
                            )
                        }
                        ensure.selection
                    }
                    is ShellExecutionManager.EnsureBinaryResult.Deployed -> {
                        appendLog("copying binary ... OK")
                        _uiState.update {
                            it.copy(
                                kernelRelease = ensure.selection.kernelRelease,
                                selectedProfile = ensure.selection.profileLabel,
                                binaryDeploymentState = BinaryDeploymentStatus.Deployed
                            )
                        }
                        ensure.selection
                    }
                    is ShellExecutionManager.EnsureBinaryResult.Error -> {
                        appendLog("copying binary ... FAIL")
                        appendLog("[ERROR] ${ensure.message}")
                        _uiState.update {
                            it.copy(binaryDeploymentState = BinaryDeploymentStatus.Error(ensure.message))
                        }
                        finishRun(startTimeMs, RunOutcome.FAILED)
                        return@launch
                    }
                }

                val binLabel = "./${selection.assetName}"

                // Stage 2: Execute
                if (isDetached) {
                    val launchResult = ShellExecutionManager.launchDetachedFake(selection.destPath)
                    if (launchResult.isFailure) {
                        appendLog("executing binary $binLabel ... FAIL")
                        appendLog("[ERROR] ${launchResult.exceptionOrNull()?.message ?: "Launch failed"}")
                        finishRun(startTimeMs, RunOutcome.FAILED)
                        return@launch
                    }
                    appendLog("executing binary $binLabel ... OK")
                    appendLog(SEPARATOR_LINE)

                    // Stage 3: Wait 3s, then poll detached log silently every 2.5s until success/fail signature or 30s timeout
                    delay(DETACHED_LOG_INITIAL_DELAY_MS)
                    var seenLines = 0
                    while (System.currentTimeMillis() - startTimeMs < RUN_TIMEOUT_MS) {
                        val lines = ShellExecutionManager.fetchDetachedLogLines()
                        if (lines != null) {
                            if (lines.size < seenLines) {
                                seenLines = 0
                            }
                            if (lines.size > seenLines) {
                                val newLines = lines.subList(seenLines, lines.size)
                                seenLines = lines.size
                                for (line in newLines) {
                                    appendLog(line)
                                }
                                val outcome = matchRecentLinesOutcome(lines)
                                if (outcome != null) {
                                    finishRun(startTimeMs, outcome)
                                    return@launch
                                }
                            }
                        }
                        delay(DETACHED_LOG_POLL_INTERVAL_MS)
                    }
                    finishRun(startTimeMs, RunOutcome.STUCK)
                } else {
                    appendLog("executing binary $binLabel ... OK")
                    appendLog(SEPARATOR_LINE)

                    var matchedOutcome: RunOutcome? = null
                    val liveLines = mutableListOf<String>()
                    ShellExecutionManager.streamCommand(
                        sessionId = MAIN_LIVE_SESSION_ID,
                        command = "${selection.destPath} fake"
                    ).collect { event ->
                        when (event) {
                            is ShellExecutionManager.StreamEvent.Line -> {
                                appendLog(event.text)
                                liveLines.add(event.text)
                                val outcome = matchRecentLinesOutcome(liveLines)
                                if (outcome != null && matchedOutcome == null) {
                                    matchedOutcome = outcome
                                }
                            }
                            is ShellExecutionManager.StreamEvent.Failed -> {
                                appendLog("[ERROR] ${event.message}")
                                matchedOutcome = RunOutcome.FAILED
                            }
                            is ShellExecutionManager.StreamEvent.Finished -> {
                                if (matchedOutcome == null) {
                                    matchedOutcome = if (event.exitCode == 0) {
                                        RunOutcome.SUCCESS
                                    } else {
                                        RunOutcome.FAILED
                                    }
                                }
                            }
                        }
                        if (matchedOutcome != null) {
                            finishRun(startTimeMs, matchedOutcome!!)
                            throw RunCompletedSignal()
                        }
                        if (System.currentTimeMillis() - startTimeMs >= RUN_TIMEOUT_MS) {
                            finishRun(startTimeMs, RunOutcome.STUCK)
                            throw RunCompletedSignal()
                        }
                    }
                    if (matchedOutcome == null) {
                        finishRun(startTimeMs, RunOutcome.STUCK)
                    }
                }
            } catch (_: RunCompletedSignal) {
                // Normal completion from live stream collector
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Error in runStartFake", e)
                appendLog("[ERROR] ${e.message}")
                finishRun(startTimeMs, RunOutcome.FAILED)
            } finally {
                stopTimer()
                _uiState.update { it.copy(isExecuting = false) }
            }
        }
    }

    /**
     * Checks the last 3 lines in reverse order (last line first, then 2nd-to-last,
     * then 3rd-to-last) against [SUCCESS_SIGNATURES] and [FAIL_SIGNATURES].
     */
    private fun matchRecentLinesOutcome(allLines: List<String>): RunOutcome? {
        for (line in allLines.takeLast(3).asReversed()) {
            val outcome = matchLineOutcome(line)
            if (outcome != null) return outcome
        }
        return null
    }

    private fun matchLineOutcome(line: String): RunOutcome? {
        if (SUCCESS_SIGNATURES.isNotEmpty() &&
            SUCCESS_SIGNATURES.any { sig -> line.contains(sig, ignoreCase = true) }
        ) {
            return RunOutcome.SUCCESS
        }
        if (FAIL_SIGNATURES.isNotEmpty() &&
            FAIL_SIGNATURES.any { sig -> line.contains(sig, ignoreCase = true) }
        ) {
            return RunOutcome.FAILED
        }
        return null
    }

    private fun finishRun(startTimeMs: Long, outcome: RunOutcome) {
        stopTimer()
        val elapsedSec = (System.currentTimeMillis() - startTimeMs) / 1000f
        val formatted = formatSeconds(elapsedSec)
        val message = when (outcome) {
            RunOutcome.SUCCESS -> "Success in ${formatted}s"
            RunOutcome.FAILED -> "Failed in ${formatted}s"
            RunOutcome.STUCK -> "Process stuck — killing"
        }
        if (outcome == RunOutcome.FAILED &&
            _uiState.value.logs.any { line -> FAIL_SIGNATURES.any { sig -> line.contains(sig, ignoreCase = true) } }
        ) {
            appendLog("[WARN] Base calibration failed — reboot before retrying to avoid a kernel panic.")
        }
        appendLog(SEPARATOR_LINE)
        appendLog(message)
        _uiState.update {
            it.copy(
                elapsedSeconds = elapsedSec,
                runResultLabel = message,
                isExecuting = false
            )
        }
        _toastEvents.tryEmit(message)
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun cancelMainRun() {
        mainRunJob?.cancel()
        mainRunJob = null
        stopTimer()
    }

    /**
     * Runs a diagnostic command ("target", "probe", "fake") strictly in live mode
     * inside its own inline console below that button in the Debug tab.
     */
    fun runDiagnostic(arg: String, context: Context = getApplication()) {
        val sessionId = diagnosticSessionId(arg)
        diagnosticJobs.remove(arg)?.cancel()

        updateDiagnostic(arg) {
            DiagnosticSessionState(
                isOpen = true,
                isRunning = true,
                lines = emptyList(),
                exitCode = null
            )
        }

        val job = viewModelScope.launch {
            try {
                val selection = when (val ensure = ShellExecutionManager.ensureBinaryDeployed(context)) {
                    is ShellExecutionManager.EnsureBinaryResult.Skipped -> {
                        appendDiagnosticLine(arg, "copying binary ... SKIPPED")
                        _uiState.update {
                            it.copy(
                                kernelRelease = ensure.selection.kernelRelease,
                                selectedProfile = ensure.selection.profileLabel,
                                binaryDeploymentState = BinaryDeploymentStatus.Deployed
                            )
                        }
                        ensure.selection
                    }
                    is ShellExecutionManager.EnsureBinaryResult.Deployed -> {
                        appendDiagnosticLine(arg, "copying binary ... OK")
                        _uiState.update {
                            it.copy(
                                kernelRelease = ensure.selection.kernelRelease,
                                selectedProfile = ensure.selection.profileLabel,
                                binaryDeploymentState = BinaryDeploymentStatus.Deployed
                            )
                        }
                        ensure.selection
                    }
                    is ShellExecutionManager.EnsureBinaryResult.Error -> {
                        appendDiagnosticLine(arg, "copying binary ... FAIL")
                        appendDiagnosticLine(arg, "[ERROR] ${ensure.message}")
                        updateDiagnostic(arg) { it.copy(isRunning = false, exitCode = -1) }
                        return@launch
                    }
                }

                appendDiagnosticLine(arg, "executing ./${selection.assetName} $arg ...")
                appendDiagnosticLine(arg, SEPARATOR_LINE)

                ShellExecutionManager.streamCommand(
                    sessionId = sessionId,
                    command = "${selection.destPath} $arg"
                ).collect { event ->
                    when (event) {
                        is ShellExecutionManager.StreamEvent.Line -> {
                            appendDiagnosticLine(arg, event.text)
                        }
                        is ShellExecutionManager.StreamEvent.Failed -> {
                            appendDiagnosticLine(arg, "[ERROR] ${event.message}")
                            updateDiagnostic(arg) { it.copy(isRunning = false, exitCode = -1) }
                        }
                        is ShellExecutionManager.StreamEvent.Finished -> {
                            appendDiagnosticLine(arg, "[exit ${event.exitCode}]")
                            updateDiagnostic(arg) {
                                it.copy(isRunning = false, exitCode = event.exitCode)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                appendDiagnosticLine(arg, "[ERROR] ${e.message}")
                updateDiagnostic(arg) { it.copy(isRunning = false, exitCode = -1) }
            }
        }
        diagnosticJobs[arg] = job
    }

    /**
     * Dismisses the inline diagnostic console for [arg].
     * For "target" and "probe", kills the underlying shell process if running.
     * For "fake", intentionally leaves the process untouched and only collapses the console.
     */
    fun dismissDiagnostic(arg: String) {
        diagnosticJobs.remove(arg)?.cancel()
        if (arg != "fake") {
            val sessionId = diagnosticSessionId(arg)
            viewModelScope.launch {
                ShellExecutionManager.killSession(sessionId)
            }
        }
        updateDiagnostic(arg) { DiagnosticSessionState() }
    }

    private fun updateDiagnostic(arg: String, transform: (DiagnosticSessionState) -> DiagnosticSessionState) {
        _uiState.update { state ->
            val current = state.diagnosticSessions[arg] ?: DiagnosticSessionState()
            state.copy(
                diagnosticSessions = state.diagnosticSessions + (arg to transform(current))
            )
        }
    }

    private fun appendDiagnosticLine(arg: String, line: String) {
        updateDiagnostic(arg) { it.copy(lines = it.lines + line) }
    }

    private fun appendLog(line: String) {
        _uiState.update { it.copy(logs = it.logs + line) }
    }

    private fun diagnosticSessionId(arg: String) = "diag-$arg"

    private fun formatSeconds(sec: Float): String =
        String.format(Locale.US, "%.1f", sec)

    override fun onCleared() {
        cancelMainRun()
        diagnosticJobs.values.forEach { it.cancel() }
        diagnosticJobs.clear()
        ShizukuManager.removePermissionResultListener(permissionResultListener)
        ShizukuManager.removeBinderReceivedListener(binderReceivedListener)
        ShizukuManager.removeBinderDeadListener(binderDeadListener)
        ShizukuManager.removeUserServiceConnectionListener(userServiceConnectionListener)
        ShizukuManager.unbindUserService()
    }

    private enum class RunOutcome { SUCCESS, FAILED, STUCK }
    private class RunCompletedSignal : RuntimeException()

    companion object {
        private const val TAG = "MainViewModel"
        private const val MAIN_LIVE_SESSION_ID = "main-live-fake"
        private const val RUN_TIMEOUT_MS = 30_000L
        private const val DETACHED_LOG_INITIAL_DELAY_MS = 3_000L
        private const val DETACHED_LOG_POLL_INTERVAL_MS = 1_500L
        private const val TIMER_TICK_MS = 100L
        const val SEPARATOR_LINE = "-------------------------"

        /**
         * Log line substrings that indicate execution succeeded.
         * When matched, timer & polling stop and "Success in Xs" is shown.
         */
        private val SUCCESS_SIGNATURES: List<String> = listOf(
            "[!] fake cred page held; reboot to clean -- parking without reap (zombie held)"
        )

        /**
         * Log line substrings that indicate execution failed.
         * When matched, timer & polling stop and "Failed in Xs" is shown.
         */
        private val FAIL_SIGNATURES: List<String> = listOf(
            "[-] base calibration failed"
        )
    }
}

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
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

data class MainUiState(
    val shizukuPermissionState: ShizukuPermissionStatus = ShizukuPermissionStatus.NOT_AVAILABLE,
    val isUserServiceBound: Boolean = false,
    val binaryDeploymentState: BinaryDeploymentStatus = BinaryDeploymentStatus.NotDeployed,
    val isExecuting: Boolean = false,
    val isDebugEnabled: Boolean = false,
    val isDetachedMode: Boolean = false,
    val logs: List<String> = emptyList(),
    val kernelRelease: String = "unknown",
    val selectedProfile: String = "auto",
)

private data class DeviceInfo(
    val kernelRelease: String = "unknown",
    val profile: String = "auto",
)

private data class ExtraUiState(
    val debug: Boolean,
    val detached: Boolean,
    val logs: List<String>,
    val info: DeviceInfo,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val _shizukuPermissionState = MutableStateFlow(ShizukuPermissionStatus.NOT_AVAILABLE)
    val shizukuPermissionState: StateFlow<ShizukuPermissionStatus> = _shizukuPermissionState.asStateFlow()

    private val _isUserServiceBound = MutableStateFlow(false)
    val isUserServiceBound: StateFlow<Boolean> = _isUserServiceBound.asStateFlow()

    private val _binaryDeploymentState = MutableStateFlow<BinaryDeploymentStatus>(BinaryDeploymentStatus.NotDeployed)
    val binaryDeploymentState: StateFlow<BinaryDeploymentStatus> = _binaryDeploymentState.asStateFlow()

    private val _isExecuting = MutableStateFlow(false)
    val isExecuting: StateFlow<Boolean> = _isExecuting.asStateFlow()

    private val _isDebugEnabled = MutableStateFlow(false)
    val isDebugEnabled: StateFlow<Boolean> = _isDebugEnabled.asStateFlow()

    private val _isDetachedMode = MutableStateFlow(false)
    val isDetachedMode: StateFlow<Boolean> = _isDetachedMode.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val _deviceInfo = MutableStateFlow(DeviceInfo())

    val uiState: StateFlow<MainUiState> = combine(
        combine(shizukuPermissionState, isUserServiceBound) { perm, bound -> perm to bound },
        binaryDeploymentState,
        isExecuting,
        combine(isDebugEnabled, isDetachedMode, logs, _deviceInfo) { debug, detached, logList, info ->
            ExtraUiState(debug, detached, logList, info)
        }
    ) { (permState, boundState), deployState, executing, extra ->
        MainUiState(
            shizukuPermissionState = permState,
            isUserServiceBound = boundState,
            binaryDeploymentState = deployState,
            isExecuting = executing,
            isDebugEnabled = extra.debug,
            isDetachedMode = extra.detached,
            logs = extra.logs,
            kernelRelease = extra.info.kernelRelease,
            selectedProfile = extra.info.profile,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private val timeFormatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ShizukuManager.REQUEST_CODE_SHIZUKU_PERMISSION) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                _shizukuPermissionState.value = ShizukuPermissionStatus.GRANTED
                addLog("Shizuku permission GRANTED")
                updateShizukuPermissionState()
            } else {
                _shizukuPermissionState.value = ShizukuPermissionStatus.DENIED
                _isUserServiceBound.value = false
                addLog("Shizuku permission DENIED")
            }
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        addLog("Shizuku binder received")
        updateShizukuPermissionState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        _shizukuPermissionState.value = ShizukuPermissionStatus.NOT_AVAILABLE
        _isUserServiceBound.value = false
        addLog("Shizuku binder DEAD / Service stopped")
    }

    private val userServiceConnectionListener = object : ShizukuManager.UserServiceConnectionListener {
        override fun onUserServiceConnected() {
            _isUserServiceBound.value = true
            addLog("Shizuku UserService connected and bound.")
            checkBinaryStatus()
        }

        override fun onUserServiceDisconnected() {
            _isUserServiceBound.value = false
            addLog("Shizuku UserService disconnected.")
        }
    }

    init {
        ShizukuManager.addPermissionResultListener(permissionResultListener)
        ShizukuManager.addBinderReceivedListener(binderReceivedListener)
        ShizukuManager.addBinderDeadListener(binderDeadListener)
        ShizukuManager.addUserServiceConnectionListener(userServiceConnectionListener)
        updateShizukuPermissionState()
    }

    fun toggleDebugEnabled() {
        _isDebugEnabled.update { !it }
        addLog("Debug mode toggled to ${_isDebugEnabled.value}")
    }

    fun toggleDetachedMode() {
        setDetachedMode(!_isDetachedMode.value)
    }

    fun setDetachedMode(enabled: Boolean) {
        if (_isDetachedMode.value == enabled) return
        _isDetachedMode.value = enabled
        val modeStr = if (enabled) "Detached (Background nohup)" else "Attached (Live Terminal Console)"
        addLog("Start mode set to $modeStr")
    }

    fun updateShizukuPermissionState() {
        val newState = when {
            !ShizukuManager.isShizukuAvailable() -> ShizukuPermissionStatus.NOT_AVAILABLE
            ShizukuManager.hasPermission() -> ShizukuPermissionStatus.GRANTED
            else -> ShizukuPermissionStatus.DENIED
        }
        _shizukuPermissionState.value = newState
        if (newState == ShizukuPermissionStatus.GRANTED) {
            if (!ShizukuManager.isUserServiceBound()) {
                ShizukuManager.bindUserService()
            } else {
                _isUserServiceBound.value = true
                checkBinaryStatus()
            }
        } else {
            _isUserServiceBound.value = false
            _binaryDeploymentState.value = BinaryDeploymentStatus.NotDeployed
        }
    }

    fun checkBinaryStatus() {
        if (!ShizukuManager.hasPermission()) {
            _binaryDeploymentState.value = BinaryDeploymentStatus.NotDeployed
            return
        }
        viewModelScope.launch {
            val selection = BinaryDeployer.selectBinaryForDevice()
            if (selection != null) {
                _deviceInfo.value = DeviceInfo(selection.kernelRelease, selection.profileLabel)
            }
            val exists = if (selection != null) {
                BinaryDeployer.isBinaryDeployed(selection.destPath)
            } else {
                false
            }
            if (exists) {
                _binaryDeploymentState.value = BinaryDeploymentStatus.Deployed
            } else {
                _binaryDeploymentState.value = BinaryDeploymentStatus.NotDeployed
            }
        }
    }

    fun checkPermissionAndRequest() {
        if (!ShizukuManager.isShizukuAvailable()) {
            _shizukuPermissionState.value = ShizukuPermissionStatus.NOT_AVAILABLE
            addLog("Shizuku service is not available or binder is dead.")
            return
        }

        if (ShizukuManager.hasPermission()) {
            _shizukuPermissionState.value = ShizukuPermissionStatus.GRANTED
            addLog("Shizuku permission already GRANTED.")
            checkBinaryStatus()
        } else {
            addLog("Requesting Shizuku permission...")
            ShizukuManager.requestPermission()
        }
    }

    fun prepareBinaryAndRunTarget(context: Context = getApplication()) {
        if (_isExecuting.value) {
            addLog("[WARN] Process execution already in progress.")
            return
        }

        viewModelScope.launch {
            _isExecuting.value = true
            _binaryDeploymentState.value = BinaryDeploymentStatus.Deploying
            addLog("Triggered prepare binary and run target...")

            try {
                ShellExecutionManager.prepareBinaryAndRunTarget(context).collect { logLine ->
                    addLog(logLine)
                }
                BinaryDeployer.lastSelection?.let {
                    _deviceInfo.value = DeviceInfo(it.kernelRelease, it.profileLabel)
                }
                checkBinaryStatus()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error running prepare binary and target", e)
                addLog("[ERROR] Failed prepare and target execution: ${e.message}")
                _binaryDeploymentState.value = BinaryDeploymentStatus.Error(e.message ?: "Prepare failed")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun runStartFake(context: Context = getApplication()) {
        if (_isExecuting.value) {
            addLog("[WARN] Process execution already in progress.")
            return
        }

        val isDetached = _isDetachedMode.value
        viewModelScope.launch {
            _isExecuting.value = true
            val modeLabel = if (isDetached) "detached (nohup)" else "attached (live terminal)"
            addLog("Triggered start fake process ($modeLabel)...")

            try {
                ShellExecutionManager.runStartFake(context, isDetached).collect { logLine ->
                    addLog(logLine)
                }
                BinaryDeployer.lastSelection?.let {
                    _deviceInfo.value = DeviceInfo(it.kernelRelease, it.profileLabel)
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error running fake process", e)
                addLog("[ERROR] Failed to run fake process: ${e.message}")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun runStartFakeDetached(context: Context = getApplication()) {
        runStartFake(context)
    }

    fun readDetachedLog() {
        if (_isExecuting.value) {
            addLog("[WARN] Process execution already in progress.")
            return
        }

        viewModelScope.launch {
            _isExecuting.value = true
            try {
                ShellExecutionManager.readDetachedLog().collect { logLine ->
                    addLog(logLine)
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error reading detached log", e)
                addLog("[ERROR] Failed to read log: ${e.message}")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun runSingleCommand(arg: String, context: Context = getApplication()) {
        if (_isExecuting.value) {
            addLog("[WARN] Process execution already in progress.")
            return
        }

        viewModelScope.launch {
            _isExecuting.value = true
            addLog("Triggered single command (auto-selected binary $arg)...")

            try {
                ShellExecutionManager.runSingleCommand(context, arg).collect { logLine ->
                    addLog(logLine)
                }
                BinaryDeployer.lastSelection?.let {
                    _deviceInfo.value = DeviceInfo(it.kernelRelease, it.profileLabel)
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error running single command $arg", e)
                addLog("[ERROR] Failed to run command $arg: ${e.message}")
            } finally {
                _isExecuting.value = false
            }
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun addLog(msg: String) {
        val timestamp = synchronized(timeFormatter) {
            timeFormatter.format(Date())
        }
        val entry = "[$timestamp] $msg"
        _logs.update { current -> current + entry }
    }

    override fun onCleared() {
        ShizukuManager.removePermissionResultListener(permissionResultListener)
        ShizukuManager.removeBinderReceivedListener(binderReceivedListener)
        ShizukuManager.removeBinderDeadListener(binderDeadListener)
        ShizukuManager.removeUserServiceConnectionListener(userServiceConnectionListener)
        ShizukuManager.unbindUserService()
    }
}

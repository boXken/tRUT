package com.fsp.trut

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fsp.trut.ui.MainUiState
import com.fsp.trut.ui.MainViewModel
import com.fsp.trut.ui.ShizukuPermissionStatus
import com.fsp.trut.ui.screens.ConsoleScreen
import com.fsp.trut.ui.screens.ControlScreen
import com.fsp.trut.ui.screens.ToolsScreen
import com.fsp.trut.ui.theme.TRUTTheme

private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    CONTROL("Control", Icons.Rounded.Tune),
    CONSOLE("Console", Icons.Rounded.Terminal),
    TOOLS("Tools", Icons.Rounded.Build)
}

class MainActivity : ComponentActivity() {

    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TRUTTheme {
                val vm: MainViewModel = viewModel()
                mainViewModel = vm
                TrutApp(viewModel = vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mainViewModel.isInitialized) {
            mainViewModel.updateShizukuPermissionState()
        }
    }
}

@Composable
fun TrutApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.CONTROL) }

    TrutScaffold(
        uiState = uiState,
        currentTab = currentTab,
        onSelectTab = { currentTab = it },
        onRequestPermission = { viewModel.checkPermissionAndRequest() },
        onRefreshStatus = {
            viewModel.updateShizukuPermissionState()
            viewModel.checkBinaryStatus()
        },
        onSetDetachedMode = { viewModel.setDetachedMode(it) },
        onPrepare = { viewModel.prepareBinaryAndRunTarget(context) },
        onStart = { viewModel.runStartFake(context) },
        onReadDetachedLog = { viewModel.readDetachedLog() },
        onClearLogs = { viewModel.clearLogs() },
        onRunCommand = { arg ->
            viewModel.runSingleCommand(arg, context)
            currentTab = AppDestination.CONSOLE
        }
    )
}

@Composable
private fun TrutScaffold(
    uiState: MainUiState,
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSetDetachedMode: (Boolean) -> Unit,
    onPrepare: () -> Unit,
    onStart: () -> Unit,
    onReadDetachedLog: () -> Unit,
    onClearLogs: () -> Unit,
    onRunCommand: (String) -> Unit
) {
    val isShizukuReady =
        uiState.shizukuPermissionState == ShizukuPermissionStatus.GRANTED && uiState.isUserServiceBound
    var showInstructions by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CompactHeaderBar(
                onOpenInstructions = { showInstructions = true },
                onOpenAbout = { showAbout = true }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                AppDestination.entries.forEach { destination ->
                    val selected = currentTab == destination
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(destination) },
                        icon = {
                            if (destination == AppDestination.CONSOLE && uiState.logs.isNotEmpty()) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text(
                                                text = if (uiState.logs.size > 99) "99+" else uiState.logs.size.toString()
                                            )
                                        }
                                    }
                                ) {
                                    Icon(destination.icon, contentDescription = destination.label)
                                }
                            } else {
                                Icon(destination.icon, contentDescription = destination.label)
                            }
                        },
                        label = {
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                when (tab) {
                    AppDestination.CONTROL -> ControlScreen(
                        uiState = uiState,
                        onRequestPermission = onRequestPermission,
                        onRefreshStatus = onRefreshStatus,
                        onSetDetachedMode = onSetDetachedMode,
                        onPrepare = onPrepare,
                        onStart = onStart,
                        onClearLogs = onClearLogs,
                        onOpenConsole = { onSelectTab(AppDestination.CONSOLE) }
                    )
                    AppDestination.CONSOLE -> ConsoleScreen(
                        logs = uiState.logs,
                        isExecuting = uiState.isExecuting,
                        isShizukuReady = isShizukuReady,
                        onReadDetachedLog = onReadDetachedLog,
                        onClearLogs = onClearLogs
                    )
                    AppDestination.TOOLS -> ToolsScreen(
                        isShizukuReady = isShizukuReady,
                        isExecuting = uiState.isExecuting,
                        onRunCommand = onRunCommand
                    )
                }
            }
        }
    }

    if (showInstructions) {
        InstructionsDialog(onDismiss = { showInstructions = false })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun CompactHeaderBar(
    onOpenInstructions: () -> Unit,
    onOpenAbout: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "tRUT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenInstructions,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Instructions",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                IconButton(
                    onClick = onOpenAbout,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "About & Credits",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InstructionsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.HelpOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Instructions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Install KernelSU (or a fork).",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "2. Install Shizuku, start its server, and grant tRUT permission.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "3. Verify Shizuku Ready appears on the Control tab.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "4. Tap Deploy once to push and verify the kernel-matched binary.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "5. Tap Start Exploit and monitor Console. If \"base calibration failed\" appears, reboot before retrying.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it", maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "About tRUT",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Kernel-aware Shizuku front-end for CVE-2026-98260 on Realme GT6T.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri("https://t.me/GRUbLoader") } },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "GRUbLoader",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri("https://github.com/boXken/tRUT") } },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "GitHub",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", maxLines = 1, softWrap = false)
            }
        }
    )
}

@Preview(showBackground = true, name = "Control Dark Preview", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TrutDarkPreview() {
    TRUTTheme(darkTheme = true) {
        Surface {
            TrutScaffold(
                uiState = MainUiState(
                    shizukuPermissionState = ShizukuPermissionStatus.GRANTED,
                    isUserServiceBound = true,
                    kernelRelease = "6.1.157-android14-11-o-g00d81d97d759",
                    selectedProfile = "gt6t-1310",
                    logs = listOf(
                        "[19:20:01.100] [PREPARE] Profile: gt6t-1310",
                        "[19:20:01.300] [STDOUT/STDERR] Target site ready"
                    )
                ),
                currentTab = AppDestination.CONTROL,
                onSelectTab = {},
                onRequestPermission = {},
                onRefreshStatus = {},
                onSetDetachedMode = {},
                onPrepare = {},
                onStart = {},
                onReadDetachedLog = {},
                onClearLogs = {},
                onRunCommand = {}
            )
        }
    }
}

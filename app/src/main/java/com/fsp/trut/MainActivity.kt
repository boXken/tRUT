package com.fsp.trut

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fsp.trut.ui.BinaryDeploymentStatus
import com.fsp.trut.ui.MainViewModel
import com.fsp.trut.ui.ShizukuPermissionStatus
import com.fsp.trut.ui.theme.TRUTTheme

class MainActivity : ComponentActivity() {

    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TRUTTheme {
                val vm: MainViewModel = viewModel()
                mainViewModel = vm
                MainScreen(viewModel = vm)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "tRUT Shell Controller",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val isShizukuReady = uiState.shizukuPermissionState == ShizukuPermissionStatus.GRANTED && uiState.isUserServiceBound

            // 1. Header Card / Status Bar
            HeaderStatusCard(
                shizukuState = uiState.shizukuPermissionState,
                isUserServiceBound = uiState.isUserServiceBound,
                binaryState = uiState.binaryDeploymentState,
                onRequestPermission = { viewModel.checkPermissionAndRequest() },
                onRefreshStatus = {
                    viewModel.updateShizukuPermissionState()
                    viewModel.checkBinaryStatus()
                }
            )

            // 2. Primary Action Controls
            PrimaryActionsCard(
                isPermissionGranted = isShizukuReady,
                isExecuting = uiState.isExecuting,
                onPrepare = { viewModel.prepareBinaryAndRunTarget(context) },
                onStart = { viewModel.runStartFakeDetached() }
            )

            // 3. Debug Section
            DebugSectionCard(
                isDebugEnabled = uiState.isDebugEnabled,
                isPermissionGranted = isShizukuReady,
                isExecuting = uiState.isExecuting,
                onToggleDebug = { viewModel.toggleDebugEnabled() },
                onRunCommand = { arg -> viewModel.runSingleCommand(arg) }
            )

            // Execution progress indicator bar
            if (uiState.isExecuting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }

            // 4. Log Viewer Console
            LogConsoleCard(
                logs = uiState.logs,
                onClearLogs = { viewModel.clearLogs() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

/**
 * Header Card / Status bar displaying Shizuku Connection & Permission state,
 * Request Permission button if needed, and Binary deployment status (/data/local/tmp/fps).
 */
@Composable
fun HeaderStatusCard(
    shizukuState: ShizukuPermissionStatus,
    isUserServiceBound: Boolean,
    binaryState: BinaryDeploymentStatus,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "System Status",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onRefreshStatus, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Status",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Shizuku State Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (shizukuState) {
                        ShizukuPermissionStatus.GRANTED -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isUserServiceBound) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        ShizukuPermissionStatus.DENIED -> Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        ShizukuPermissionStatus.NOT_AVAILABLE -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Text(
                        text = "Shizuku:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = when (shizukuState) {
                            ShizukuPermissionStatus.GRANTED -> if (isUserServiceBound) "Granted & Service Bound" else "Granted (Binding Service...)"
                            ShizukuPermissionStatus.DENIED -> "Permission Denied"
                            ShizukuPermissionStatus.NOT_AVAILABLE -> "Service Unavailable"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (shizukuState) {
                            ShizukuPermissionStatus.GRANTED -> if (isUserServiceBound) Color(0xFF4CAF50) else MaterialTheme.colorScheme.primary
                            ShizukuPermissionStatus.DENIED -> MaterialTheme.colorScheme.error
                            ShizukuPermissionStatus.NOT_AVAILABLE -> MaterialTheme.colorScheme.outline
                        }
                    )
                }

                if (shizukuState != ShizukuPermissionStatus.GRANTED) {
                    OutlinedButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Grant Permission", fontSize = 12.sp)
                    }
                }
            }

            // Binary Status Row (/data/local/tmp/fps)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )

                Text(
                    text = "Binary (/data/local/tmp/fps):",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = when (binaryState) {
                        is BinaryDeploymentStatus.Deployed -> "Ready / Executable"
                        is BinaryDeploymentStatus.Deploying -> "Deploying..."
                        is BinaryDeploymentStatus.NotDeployed -> "Not Deployed"
                        is BinaryDeploymentStatus.Error -> "Error (${binaryState.message})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (binaryState) {
                        is BinaryDeploymentStatus.Deployed -> Color(0xFF4CAF50)
                        is BinaryDeploymentStatus.Deploying -> MaterialTheme.colorScheme.primary
                        is BinaryDeploymentStatus.NotDeployed -> MaterialTheme.colorScheme.secondary
                        is BinaryDeploymentStatus.Error -> MaterialTheme.colorScheme.error
                    }
                )
            }
        }
    }
}

/**
 * Primary Action Controls:
 * "Prepare" Button: copies binary from assets to /data/local/tmp/fps, chmod 755, runs ./fps target, and logs output.
 * "Start" Button: runs detached ./fps fake and displays log output.
 */
@Composable
fun PrimaryActionsCard(
    isPermissionGranted: Boolean,
    isExecuting: Boolean,
    onPrepare: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Primary Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Prepare Button
                Button(
                    onClick = onPrepare,
                    enabled = isPermissionGranted && !isExecuting,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Prepare")
                    }
                }

                // Start Button
                Button(
                    onClick = onStart,
                    enabled = isPermissionGranted && !isExecuting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Start")
                    }
                }
            }
        }
    }
}

/**
 * Debug Section:
 * Checkbox / Switch for "Debug Mode".
 * When checked, displays 3 action buttons: Target, Probe, Fake.
 */
@Composable
fun DebugSectionCard(
    isDebugEnabled: Boolean,
    isPermissionGranted: Boolean,
    isExecuting: Boolean,
    onToggleDebug: () -> Unit,
    onRunCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Debug Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Switch(
                    checked = isDebugEnabled,
                    onCheckedChange = { onToggleDebug() }
                )
            }

            AnimatedVisibility(
                visible = isDebugEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Debug Controls (/data/local/tmp/fps <cmd>):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Target Button
                        OutlinedButton(
                            onClick = { onRunCommand("target") },
                            enabled = isPermissionGranted && !isExecuting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrackChanges,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Target", fontSize = 12.sp)
                        }

                        // Probe Button
                        OutlinedButton(
                            onClick = { onRunCommand("probe") },
                            enabled = isPermissionGranted && !isExecuting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Probe", fontSize = 12.sp)
                        }

                        // Fake Button
                        OutlinedButton(
                            onClick = { onRunCommand("fake") },
                            enabled = isPermissionGranted && !isExecuting,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Fake", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Log Viewer Console:
 * Dark terminal box (#1E1E1E background, light green/white text, monospace font).
 * Header with title "Terminal Logs" and "Clear Logs" button.
 * Auto-scrolls LazyColumn to bottom as new log messages arrive.
 */
@Composable
fun LogConsoleCard(
    logs: List<String>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1E1E1E)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = Color(0xFF50FA7B),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Terminal Logs",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8F8F2)
                        )
                    )
                }

                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ClearAll,
                        contentDescription = "Clear Logs",
                        tint = Color(0xFFA6E22E)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                color = Color(0xFF181818),
                shape = RoundedCornerShape(8.dp)
            ) {
                val listState = rememberLazyListState()

                LaunchedEffect(logs.size) {
                    if (logs.isNotEmpty()) {
                        listState.animateScrollToItem(logs.size - 1)
                    }
                }

                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (logs.isEmpty()) {
                            item {
                                Text(
                                    text = "[System initialized. Awaiting user commands...]",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = Color(0xFF6272A4)
                                )
                            }
                        } else {
                            items(logs) { logLine ->
                                val textColor = when {
                                    logLine.contains("[ERROR]", ignoreCase = true) ||
                                            logLine.contains("[STDERR]", ignoreCase = true) -> Color(0xFFFF5555)
                                    logLine.contains("[WARN]", ignoreCase = true) -> Color(0xFFF1FA8C)
                                    logLine.contains("[PREPARE]", ignoreCase = true) ||
                                            logLine.contains("[DETACHED]", ignoreCase = true) ||
                                            logLine.contains("[PROCESS ENDED]", ignoreCase = true) -> Color(0xFFBD93F9)
                                    logLine.contains("[STDOUT]", ignoreCase = true) ||
                                            logLine.contains("GRANTED", ignoreCase = true) ||
                                            logLine.contains("successful", ignoreCase = true) -> Color(0xFF50FA7B)
                                    else -> Color(0xFFF8F8F2)
                                }

                                Text(
                                    text = logLine,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = textColor,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Light Theme Preview")
@Composable
fun MainScreenLightPreview() {
    TRUTTheme(darkTheme = false) {
        Surface {
            HeaderStatusCard(
                shizukuState = ShizukuPermissionStatus.GRANTED,
                isUserServiceBound = true,
                binaryState = BinaryDeploymentStatus.Deployed,
                onRequestPermission = {},
                onRefreshStatus = {}
            )
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Dark Theme Preview")
@Composable
fun MainScreenDarkPreview() {
    TRUTTheme(darkTheme = true) {
        Surface {
            LogConsoleCard(
                logs = listOf(
                    "[12:00:00.000] Shizuku binder received",
                    "[12:00:01.100] [PREPARE] Extracting assets/fps...",
                    "[12:00:02.200] [STDOUT] Target output line 1",
                    "[12:00:03.300] [ERROR] Process failed with exit code 1"
                ),
                onClearLogs = {},
                modifier = Modifier.height(200.dp)
            )
        }
    }
}

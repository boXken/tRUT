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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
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
    var showAboutDialog by remember { mutableStateOf(false) }
    var showInstructionsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "tRUT Shell Controller",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Kernel-aware Shizuku controller",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showInstructionsDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = "Usage Instructions",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showAboutDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About & Credits",
                            tint = MaterialTheme.colorScheme.primary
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
                kernelRelease = uiState.kernelRelease,
                selectedProfile = uiState.selectedProfile,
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
                isDetachedMode = uiState.isDetachedMode,
                onToggleDetached = { viewModel.toggleDetachedMode() },
                onPrepare = { viewModel.prepareBinaryAndRunTarget(context) },
                onStart = { viewModel.runStartFake(context) }
            )

            // 3. Debug Section
            DebugSectionCard(
                isDebugEnabled = uiState.isDebugEnabled,
                isPermissionGranted = isShizukuReady,
                isExecuting = uiState.isExecuting,
                onToggleDebug = { viewModel.toggleDebugEnabled() },
                onRunCommand = { arg -> viewModel.runSingleCommand(arg, context) }
            )

            // 4. Credits & Links Card
            CreditsCard()

            // Execution progress indicator bar
            if (uiState.isExecuting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }

            // 5. Log Viewer Console
            LogConsoleCard(
                logs = uiState.logs,
                onClearLogs = { viewModel.clearLogs() },
                onReadDetachedLog = { viewModel.readDetachedLog() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }

        if (showInstructionsDialog) {
            UsageInstructionsDialog(onDismiss = { showInstructionsDialog = false })
        }

        if (showAboutDialog) {
            AboutCreditsDialog(onDismiss = { showAboutDialog = false })
        }
    }
}

/**
 * Header Card / Status bar displaying Shizuku Connection & Permission state,
 * Request Permission button if needed, and Binary deployment status (auto-selected by kernel).
 */
@Composable
fun HeaderStatusCard(
    shizukuState: ShizukuPermissionStatus,
    isUserServiceBound: Boolean,
    binaryState: BinaryDeploymentStatus,
    kernelRelease: String,
    selectedProfile: String,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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

            // Binary Status Row (auto-selected by kernel)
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
                    text = "Binary (auto-select):",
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

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Kernel / profile chip (printed on screen)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Kernel: $kernelRelease",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Profile: $selectedProfile",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Primary Action Controls:
 * "Prepare" Button: detects the kernel, deploys the matching binary, runs `<binary> target`, and logs output.
 * "Start" Button: detects the kernel, deploys the matching binary, and runs `<binary> fake`.
 * Includes a toggle for Detached mode vs. Live Terminal output mode.
 */
@Composable
fun PrimaryActionsCard(
    isPermissionGranted: Boolean,
    isExecuting: Boolean,
    isDetachedMode: Boolean,
    onToggleDetached: () -> Unit,
    onPrepare: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Primary Actions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isDetachedMode) "Detached (nohup)" else "Live Terminal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = isDetachedMode,
                        onCheckedChange = { onToggleDetached() }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Prepare Button
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onPrepare,
                        enabled = isPermissionGranted && !isExecuting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Deploy + run target",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Start Button
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onStart,
                        enabled = isPermissionGranted && !isExecuting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isDetachedMode) "Background (fake)" else "Live stream (fake)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
        shape = RoundedCornerShape(16.dp),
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
                        text = "Debug Controls (auto-selected binary <cmd>):",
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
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
 * Credits & Links Card:
 * Provides direct links to Telegram (GRUbLoader -> t.me/GRUbLoader) and GitHub repository (github.com/boXken/tRUT).
 */
@Composable
fun CreditsCard(
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Credits & Links",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Telegram Button
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://t.me/GRUbLoader") }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "GRUbLoader",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // GitHub Button
                OutlinedButton(
                    onClick = {
                        runCatching { uriHandler.openUri("https://github.com/boXken/tRUT") }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "GitHub Repo",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Usage Instructions Dialog:
 * Step-by-step setup guide for tRUT.
 */
@Composable
fun UsageInstructionsDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Book,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Usage Instructions",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Follow these steps to run tRUT successfully:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "1) Install KSU (KernelSU) or any of its forks.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "2) Install Shizuku, start its server, and grant tRUT permission.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "3) Open tRUT — the Shizuku status indicator should turn green.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "4) Press Prepare and wait a second (only required on first use; next time you can directly press Start).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "5) Press Start and watch the logs below:\n" +
                                "    • If it says \"base calibration failed\", reboot your device and retry.\n" +
                                "    • If KSU opens up successfully, grant elevation!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it")
            }
        }
    )
}

/**
 * About & Credits Dialog opened from the TopAppBar Info icon.
 */
@Composable
fun AboutCreditsDialog(
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "About tRUT Shell Controller",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Kernel-aware Shizuku controller supporting automatic binary deployment based on device kernel version.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Developer & Project Links:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching { uriHandler.openUri("https://t.me/GRUbLoader") }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GRUbLoader", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching { uriHandler.openUri("https://github.com/boXken/tRUT") }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("GitHub", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

/**
 * Log Viewer Console:
 * Dark terminal box (#1E1E1E background, light green/white text, monospace font).
 * Header with title "Terminal Logs", "Fetch Log File" button (for background nohup log), and "Clear Logs" button.
 * Auto-scrolls LazyColumn to bottom as new log messages arrive.
 */
@Composable
fun LogConsoleCard(
    logs: List<String>,
    onClearLogs: () -> Unit,
    onReadDetachedLog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${logs.size} lines",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = Color(0xFF6272A4)
                    )
                    if (onReadDetachedLog != null) {
                        IconButton(
                            onClick = onReadDetachedLog,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = "Read Log File",
                                tint = Color(0xFF8BE9FD)
                            )
                        }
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
                kernelRelease = "6.1.157-android14-11-o-g00d81d97d759",
                selectedProfile = "gt6t-1310",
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
                    "[12:00:01.100] [PREPARE] Kernel: 6.1.157-android14-11-o-g00d81d97d759",
                    "[12:00:01.200] [PREPARE] Profile: gt6t-1310",
                    "[12:00:01.300] [PREPARE] Deployed assets/fps1310 -> /data/local/tmp/fps1310 (chmod 755)",
                    "[12:00:02.200] [STDOUT] Target output line 1",
                    "[12:00:03.300] [ERROR] Process failed with exit code 1"
                ),
                onClearLogs = {},
                modifier = Modifier.height(200.dp)
            )
        }
    }
}

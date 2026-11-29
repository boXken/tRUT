package com.fsp.trut.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsp.trut.ui.BinaryDeploymentStatus
import com.fsp.trut.ui.MainUiState
import com.fsp.trut.ui.ShizukuPermissionStatus
import com.fsp.trut.ui.components.KeyValueRow
import com.fsp.trut.ui.components.LogLineText
import com.fsp.trut.ui.components.SectionHeader
import com.fsp.trut.ui.components.StatusPill
import com.fsp.trut.ui.theme.TrutColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlScreen(
    uiState: MainUiState,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    onSetDetachedMode: (Boolean) -> Unit,
    onPrepare: () -> Unit,
    onStart: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenConsole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isShizukuReady =
        uiState.shizukuPermissionState == ShizukuPermissionStatus.GRANTED && uiState.isUserServiceBound

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Environment & Shizuku Status Card
        item {
            EnvironmentCard(
                uiState = uiState,
                isShizukuReady = isShizukuReady,
                onRequestPermission = onRequestPermission,
                onRefreshStatus = onRefreshStatus
            )
        }

        // 2. Execution Controls Card
        item {
            ExecutionCard(
                isShizukuReady = isShizukuReady,
                isExecuting = uiState.isExecuting,
                isDetachedMode = uiState.isDetachedMode,
                onSetDetachedMode = onSetDetachedMode,
                onPrepare = onPrepare,
                onStart = onStart
            )
        }

        // 3. Compact Safety Notice
        item {
            SafetyNoticeCard()
        }

        // 4. Recent Output Preview
        item {
            RecentOutputCard(
                logs = uiState.logs,
                onClearLogs = onClearLogs,
                onOpenConsole = onOpenConsole
            )
        }
    }
}

@Composable
private fun EnvironmentCard(
    uiState: MainUiState,
    isShizukuReady: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    val (statusLabel, statusColor) = when (uiState.shizukuPermissionState) {
        ShizukuPermissionStatus.GRANTED -> {
            if (uiState.isUserServiceBound) "Shizuku Ready" to TrutColors.StatusReady
            else "Binding Service…" to TrutColors.StatusInfo
        }
        ShizukuPermissionStatus.DENIED -> "Permission Needed" to TrutColors.StatusError
        ShizukuPermissionStatus.NOT_AVAILABLE -> "Shizuku Unavailable" to TrutColors.StatusWarning
    }

    val (binaryLabel, binaryColor) = when (val s = uiState.binaryDeploymentState) {
        is BinaryDeploymentStatus.Deployed -> "Deployed" to TrutColors.StatusReady
        is BinaryDeploymentStatus.Deploying -> "Deploying…" to TrutColors.StatusInfo
        is BinaryDeploymentStatus.NotDeployed -> "Not Deployed" to MaterialTheme.colorScheme.onSurfaceVariant
        is BinaryDeploymentStatus.Error -> "Error: ${s.message}" to TrutColors.StatusError
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "Environment",
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(label = statusLabel, color = statusColor)
                    IconButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh status",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !isShizukuReady) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (uiState.shizukuPermissionState) {
                                ShizukuPermissionStatus.DENIED -> "Grant Shizuku access to deploy & run."
                                ShizukuPermissionStatus.NOT_AVAILABLE -> "Start Shizuku server, then refresh."
                                ShizukuPermissionStatus.GRANTED -> "Waiting for Shizuku UserService…"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.shizukuPermissionState != ShizukuPermissionStatus.GRANTED) {
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRequestPermission,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    text = if (uiState.shizukuPermissionState == ShizukuPermissionStatus.DENIED) {
                                        "Grant"
                                    } else {
                                        "Retry"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            KeyValueRow(
                label = "Profile",
                value = uiState.selectedProfile,
                monospaceValue = true,
                valueColor = MaterialTheme.colorScheme.primary
            )
            KeyValueRow(
                label = "Binary",
                value = binaryLabel,
                valueColor = binaryColor
            )
            KeyValueRow(
                label = "Kernel",
                value = uiState.kernelRelease,
                monospaceValue = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExecutionCard(
    isShizukuReady: Boolean,
    isExecuting: Boolean,
    isDetachedMode: Boolean,
    onSetDetachedMode: (Boolean) -> Unit,
    onPrepare: () -> Unit,
    onStart: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SectionHeader(title = "Execution")

            // Mode Segmented Control
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !isDetachedMode,
                    onClick = { if (isDetachedMode) onSetDetachedMode(false) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    enabled = !isExecuting
                ) {
                    Text(
                        text = "Live Stream",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                SegmentedButton(
                    selected = isDetachedMode,
                    onClick = { if (!isDetachedMode) onSetDetachedMode(true) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    enabled = !isExecuting
                ) {
                    Text(
                        text = "Detached",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onPrepare,
                    enabled = isShizukuReady && !isExecuting,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Prepare",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = onStart,
                    enabled = isShizukuReady && !isExecuting,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(46.dp)
                ) {
                    if (isExecuting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Running…",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Start",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExecuting) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}

@Composable
private fun SafetyNoticeCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "If logs report \"base calibration failed\", reboot before retrying to avoid a kernel panic.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecentOutputCard(
    logs: List<String>,
    onClearLogs: () -> Unit,
    onOpenConsole: () -> Unit
) {
    val previewLines = logs.takeLast(8)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Recent Output",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (logs.isNotEmpty()) {
                        Text(
                            text = "(${logs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (logs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ClearAll,
                                contentDescription = "Clear logs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenConsole,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Console", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = TrutColors.TerminalBg,
                border = BorderStroke(1.dp, TrutColors.TerminalBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (previewLines.isEmpty()) {
                        Text(
                            text = "$ awaiting command…",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = TrutColors.TerminalMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        previewLines.forEach { line ->
                            LogLineText(logLine = line, fontSizeSp = 11)
                        }
                    }
                }
            }
        }
    }
}

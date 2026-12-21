package com.fsp.trut.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import java.util.Locale

@Composable
fun ControlScreen(
    uiState: MainUiState,
    onRequestPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isShizukuReady =
        uiState.shizukuPermissionState == ShizukuPermissionStatus.GRANTED && uiState.isUserServiceBound

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Environment & Shizuku Status Card
        EnvironmentCard(
            uiState = uiState,
            isShizukuReady = isShizukuReady,
            onRequestPermission = onRequestPermission,
            onRefreshStatus = onRefreshStatus
        )

        // 2. Execution Card (single full-width Start button; mode is configured in Debug)
        ExecutionCard(
            isShizukuReady = isShizukuReady,
            isExecuting = uiState.isExecuting,
            onStart = onStart
        )

        // 3. Merged Logs Console (fills remaining height, auto-scrolls to bottom)
        LogsCard(
            logs = uiState.logs,
            isExecuting = uiState.isExecuting,
            elapsedSeconds = uiState.elapsedSeconds,
            runResultLabel = uiState.runResultLabel,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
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
                        modifier = Modifier.size(30.dp)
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
                            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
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

@Composable
private fun ExecutionCard(
    isShizukuReady: Boolean,
    isExecuting: Boolean,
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

            Button(
                onClick = onStart,
                enabled = isShizukuReady && !isExecuting,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isExecuting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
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
private fun LogsCard(
    logs: List<String>,
    isExecuting: Boolean,
    elapsedSeconds: Float,
    runResultLabel: String?,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.size - 1)
        }
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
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
                        text = "Logs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when {
                    isExecuting -> Text(
                        text = String.format(Locale.US, "%.1fs", elapsedSeconds),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    runResultLabel != null -> Text(
                        text = runResultLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            runResultLabel.startsWith("Success", ignoreCase = true) -> TrutColors.StatusReady
                            runResultLabel.startsWith("Failed", ignoreCase = true) ||
                                runResultLabel.startsWith("Process stuck", ignoreCase = true) -> TrutColors.StatusError
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = TrutColors.TerminalBg,
                border = BorderStroke(1.dp, TrutColors.TerminalBorder)
            ) {
                if (logs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        contentAlignment = Alignment.TopStart
                    ) {
                        Text(
                            text = "$ awaiting Start…",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = TrutColors.TerminalMuted
                        )
                    }
                } else {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            items(logs) { line ->
                                LogLineText(logLine = line, fontSizeSp = 12)
                            }
                        }
                    }
                }
            }
        }
    }
}

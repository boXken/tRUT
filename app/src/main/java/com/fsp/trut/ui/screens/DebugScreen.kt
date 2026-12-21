package com.fsp.trut.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsp.trut.ui.DiagnosticSessionState
import com.fsp.trut.ui.components.KeyValueRow
import com.fsp.trut.ui.components.LogLineText
import com.fsp.trut.ui.components.SectionHeader
import com.fsp.trut.ui.theme.TrutColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugScreen(
    isShizukuReady: Boolean,
    isExecuting: Boolean,
    isDetachedMode: Boolean,
    diagnosticSessions: Map<String, DiagnosticSessionState>,
    onSetDetachedMode: (Boolean) -> Unit,
    onRunDiagnostic: (String) -> Unit,
    onDismissDiagnostic: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Execution Mode (moved from Control; Detached is default)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Execution Mode")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = isDetachedMode,
                            onClick = { if (!isDetachedMode) onSetDetachedMode(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            enabled = !isExecuting
                        ) {
                            Text(
                                text = "Detached",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        SegmentedButton(
                            selected = !isDetachedMode,
                            onClick = { if (isDetachedMode) onSetDetachedMode(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            enabled = !isExecuting
                        ) {
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Text(
                        text = if (isDetachedMode) {
                            "Start launches in the background and auto-polls the log file."
                        } else {
                            "Start streams live shell output directly into Logs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Binary Diagnostics (always run in live mode with inline console)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(title = "Binary Diagnostics")

                    DiagnosticCommandSection(
                        icon = Icons.Rounded.TrackChanges,
                        title = "Target",
                        description = "Detect kernel, print profile and timer site. No writes.",
                        session = diagnosticSessions["target"] ?: DiagnosticSessionState(),
                        enabled = isShizukuReady,
                        onRun = { onRunDiagnostic("target") },
                        onDismiss = { onDismissDiagnostic("target") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DiagnosticCommandSection(
                        icon = Icons.Rounded.Sensors,
                        title = "Probe",
                        description = "Run the page-type probe only.",
                        session = diagnosticSessions["probe"] ?: DiagnosticSessionState(),
                        enabled = isShizukuReady,
                        onRun = { onRunDiagnostic("probe") },
                        onDismiss = { onDismissDiagnostic("probe") }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DiagnosticCommandSection(
                        icon = Icons.Rounded.PlayArrow,
                        title = "Fake",
                        description = "Run the full fake-cred + KernelSU late-load chain.",
                        session = diagnosticSessions["fake"] ?: DiagnosticSessionState(),
                        enabled = isShizukuReady,
                        onRun = { onRunDiagnostic("fake") },
                        onDismiss = { onDismissDiagnostic("fake") }
                    )
                }
            }
        }

        // 3. Supported Kernels (paragraph removed as requested)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Supported Kernels (Realme GT6T)")
                    KeyValueRow(
                        label = "gt6t-1200",
                        value = "6.1.141-android14-11-o",
                        monospaceValue = true
                    )
                    KeyValueRow(
                        label = "gt6t-1310",
                        value = "6.1.157-android14-11-o",
                        monospaceValue = true
                    )
                    KeyValueRow(
                        label = "gt6t-1320",
                        value = "6.1.157-android14-11-o",
                        monospaceValue = true
                    )
                    KeyValueRow(
                        label = "gt6t-cos17",
                        value = "6.1.157-android14-11-o",
                        monospaceValue = true
                    )
                }
            }
        }

        // 4. Setup & Safety Guide
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Usage & Safety")
                    GuideStep("1", "Install KernelSU (or a fork) so late-load can hand off root.")
                    GuideStep("2", "Start the Shizuku server and grant tRUT permission.")
                    GuideStep("3", "Tap Start on Control; it deploys the matching binary if needed and streams output into Logs.")
                    GuideStep("4", "Wait for the completion status or KernelSU elevation prompt.")
                    GuideStep("5", "If a plant fails, reboot to clean parked processes; never force-kill them.")
                }
            }
        }

        // 5. About & Credits
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(title = "About & Credits")
                    Text(
                        text = "tRUT — Kernel-aware Shizuku controller for CVE-2026-98260 on Realme GT6T. Credits: YuKongA, kpgc10kai, Rikka (Shizuku), KernelSU.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri("https://t.me/GRUbLoader") } },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GRUbLoader",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri("https://github.com/boXken/tRUT") } },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GitHub",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticCommandSection(
    icon: ImageVector,
    title: String,
    description: String,
    session: DiagnosticSessionState,
    enabled: Boolean,
    onRun: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(9.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (session.isOpen) {
                FilledTonalIconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close $title console",
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onRun,
                    enabled = enabled,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "Run",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = session.isOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(session.lines.size) {
                if (session.lines.isNotEmpty()) {
                    listState.animateScrollToItem(session.lines.size - 1)
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp, max = 180.dp),
                shape = RoundedCornerShape(10.dp),
                color = TrutColors.TerminalBg,
                border = BorderStroke(1.dp, TrutColors.TerminalBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (session.isRunning) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.5.dp,
                                color = TrutColors.TerminalGreen
                            )
                            Text(
                                text = "live",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = TrutColors.TerminalGreen
                            )
                        }
                        HorizontalDivider(color = TrutColors.TerminalBorder)
                    }

                    if (session.lines.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "$ starting $title…",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = TrutColors.TerminalMuted
                            )
                        }
                    } else {
                        SelectionContainer {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(session.lines) { line ->
                                    LogLineText(logLine = line, fontSizeSp = 11)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStep(
    number: String,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(22.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

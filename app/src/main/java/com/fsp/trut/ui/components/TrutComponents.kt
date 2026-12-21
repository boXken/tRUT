package com.fsp.trut.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsp.trut.ui.theme.TrutColors

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        trailing?.invoke()
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    monospaceValue: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (monospaceValue) FontFamily.Monospace else FontFamily.Default
            ),
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}

fun resolveLogLineColor(logLine: String): Color {
    return when {
        logLine.startsWith("---") -> TrutColors.TerminalMuted
        logLine.contains("[ERROR]", ignoreCase = true) ||
            logLine.contains("[STDERR]", ignoreCase = true) ||
            logLine.contains("base calibration failed", ignoreCase = true) ||
            logLine.contains("reboot before retrying", ignoreCase = true) ||
            logLine.endsWith("FAIL", ignoreCase = true) ||
            logLine.startsWith("Failed in", ignoreCase = true) ||
            logLine.startsWith("Process stuck", ignoreCase = true) -> TrutColors.TerminalRed
        logLine.contains("[WARN]", ignoreCase = true) -> TrutColors.TerminalYellow
        logLine.endsWith("SKIPPED", ignoreCase = true) -> TrutColors.TerminalCyan
        logLine.endsWith("OK", ignoreCase = true) ||
            logLine.startsWith("Success in", ignoreCase = true) ||
            logLine.contains("[STDOUT", ignoreCase = true) ||
            logLine.contains("GRANTED", ignoreCase = true) ||
            logLine.contains("successful", ignoreCase = true) -> TrutColors.TerminalGreen
        logLine.startsWith("[exit ", ignoreCase = true) -> TrutColors.TerminalPurple
        else -> TrutColors.TerminalText
    }
}

@Composable
fun LogLineText(
    logLine: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 12
) {
    Text(
        text = logLine,
        fontFamily = FontFamily.Monospace,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 5).sp,
        color = resolveLogLineColor(logLine),
        softWrap = true,
        modifier = modifier
    )
}

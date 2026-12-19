package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Carpenter
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.EquipmentStatus
import com.example.data.model.ServiceScheduleStatus
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.OnAlertRedContainer
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OnWorkshopAmberContainer
import com.example.ui.theme.TurfEmerald
import com.example.ui.theme.WorkshopAmber
import com.example.ui.theme.WorkshopAmberContainer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun categoryIcon(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "truck" -> Icons.Rounded.LocalShipping
    "mower" -> Icons.Rounded.Agriculture
    "blower" -> Icons.Rounded.Air
    "hedge" -> Icons.Rounded.ContentCut
    "trimmer" -> Icons.Rounded.Grass
    "chainsaw" -> Icons.Rounded.Carpenter
    else -> Icons.Rounded.Build
}

fun formatCurrency(amount: Double): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(amount)

fun formatDateShort(millis: Long?): String {
    if (millis == null) return "Never"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
}

fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024 -> String.format(Locale.US, "%d KB", (bytes / 1024.0).toInt())
    else -> "$bytes B"
}

fun formatMeter(value: Double): String =
    if (value % 1.0 == 0.0) NumberFormat.getIntegerInstance(Locale.US).format(value.toLong())
    else String.format(Locale.US, "%,.1f", value)

@Composable
fun CategoryAvatar(
    iconKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    containerColor: Color = ForestGreenContainer,
    contentColor: Color = ForestGreen
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(iconKey),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
fun StatusPill(status: EquipmentStatus, modifier: Modifier = Modifier) {
    val (bg, fg, dot) = when (status) {
        EquipmentStatus.ACTIVE -> Triple(ForestGreenContainer, OnForestGreenContainer, TurfEmerald)
        EquipmentStatus.IN_SHOP -> Triple(WorkshopAmberContainer, OnWorkshopAmberContainer, WorkshopAmber)
        EquipmentStatus.RETIRED -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ServiceAlertBadge(
    status: ServiceScheduleStatus,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (status) {
        ServiceScheduleStatus.ON_TRACK -> Triple(ForestGreenContainer, OnForestGreenContainer, Icons.Rounded.Verified)
        ServiceScheduleStatus.DUE_SOON -> Triple(WorkshopAmberContainer, OnWorkshopAmberContainer, Icons.Rounded.Schedule)
        ServiceScheduleStatus.OVERDUE -> Triple(AlertRedContainer, OnAlertRedContainer, Icons.Rounded.WarningAmber)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label ?: status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PdfReadyChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                tint = ForestGreen,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OnForestGreenContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            color = ForestGreenContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.22f)),
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            color = ForestGreenContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.22f)),
            content = content
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

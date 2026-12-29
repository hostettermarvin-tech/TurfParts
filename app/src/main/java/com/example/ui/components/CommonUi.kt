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
import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@DrawableRes
fun equipmentIconRes(
    iconKey: String,
    brand: String = "",
    model: String = "",
    categoryName: String = ""
): Int? {
    val combined = "$brand $model $categoryName".lowercase()
    return when {
        // Specific machine overrides (so Rentals & Specialty units show their real silhouette)
        "snowblower" in combined || "snow blower" in combined -> R.drawable.ic_equip_tractor_snowblower
        "track loader" in combined || "skid" in combined || "mt100" in combined || "mt85" in combined || "bobcat" in combined -> R.drawable.ic_equip_mini_loader
        "lawn tractor" in combined || "garden tractor" in combined -> R.drawable.ic_equip_tractor
        "zero-turn" in combined || "zero turn" in combined || "scag" in combined || "exmark" in combined || "turf tiger" in combined || "lazer z" in combined -> R.drawable.ic_equip_zero_turn
        "blower" in combined -> R.drawable.ic_equip_blower
        "hedge" in combined -> R.drawable.ic_equip_hedge
        "trimmer" in combined || "weedeater" in combined || "weed eater" in combined -> R.drawable.ic_equip_trimmer
        "chainsaw" in combined || "chain saw" in combined -> R.drawable.ic_equip_chainsaw
        "truck" in combined || "f-350" in combined || "f-250" in combined || "silverado" in combined || "dump" in combined -> R.drawable.ic_equip_truck
        // Fallback by stored category iconKey
        else -> when (iconKey.lowercase()) {
            "truck" -> R.drawable.ic_equip_truck
            "mower", "zero_turn", "zero-turn" -> R.drawable.ic_equip_zero_turn
            "tractor" -> R.drawable.ic_equip_tractor
            "loader", "skid_steer" -> R.drawable.ic_equip_mini_loader
            "snowblower" -> R.drawable.ic_equip_tractor_snowblower
            "blower" -> R.drawable.ic_equip_blower
            "hedge" -> R.drawable.ic_equip_hedge
            "trimmer" -> R.drawable.ic_equip_trimmer
            "chainsaw" -> R.drawable.ic_equip_chainsaw
            else -> null
        }
    }
}

fun formatCurrency(amount: Double): String =
    NumberFormat.getCurrencyInstance(Locale.US).format(amount)

fun formatDateShort(millis: Long?): String {
    if (millis == null) return "Never"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
}

/** Date pickers return UTC midnight, which displays as the previous day in US time zones. */
fun pickerDateToLocal(utcMillis: Long): Long {
    val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        clear()
        set(picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), picked.get(Calendar.DAY_OF_MONTH), 12, 0)
    }.timeInMillis
}

data class PendingDelete(val title: String, val message: String, val onConfirm: () -> Unit)

@Composable
fun ConfirmDeleteDialog(pending: PendingDelete, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pending.title) },
        text = { Text(pending.message) },
        confirmButton = {
            TextButton(onClick = { pending.onConfirm(); onDismiss() }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
    brand: String = "",
    model: String = "",
    categoryName: String = "",
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    val drawableRes = equipmentIconRes(
        iconKey = iconKey,
        brand = brand,
        model = model,
        categoryName = categoryName
    )
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        if (drawableRes != null) {
            Icon(
                painter = painterResource(drawableRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(size * 0.68f)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Build,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

@Composable
fun StatusPill(status: EquipmentStatus, modifier: Modifier = Modifier) {
    val (bg, fg, dot) = when (status) {
        EquipmentStatus.ACTIVE -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.secondary)
        EquipmentStatus.IN_SHOP -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, MaterialTheme.colorScheme.tertiary)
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
        ServiceScheduleStatus.ON_TRACK -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Icons.Rounded.Verified)
        ServiceScheduleStatus.DUE_SOON -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Rounded.Schedule)
        ServiceScheduleStatus.OVERDUE -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Rounded.WarningAmber)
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
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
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

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.VeloraCatalog
import com.example.ui.theme.*
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun VeloraAvatar(
    avatarKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp? = null,
    showLiveDot: Boolean = false,
    isOnline: Boolean = false
) {
    val drawableRes = VeloraCatalog.avatarDrawable(avatarKey)
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    val boxMod = if (size != null) modifier.size(size) else modifier
    Box(modifier = boxMod) {
        AsyncImage(
            model = drawableRes,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(1.5.dp, VelvetBorder, CircleShape)
        )
        if (showLiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(ObsidianNight)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) EmeraldLive else MutedPlum)
            )
        }
    }
}

@Composable
fun VeloraHostPhoto(
    avatarKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val drawableRes = VeloraCatalog.avatarDrawable(avatarKey)
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun VeloraGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    brush: Brush = VeloraPrimaryGradient,
    testTag: String = "gradient_button"
) {
    val alpha = if (enabled) 1f else 0.45f
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brush, alpha = alpha)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ObsidianNight,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ObsidianNight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CoinPill(
    coins: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "coin_balance_pill"
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = ChampagneGoldDark.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = "Coins",
                tint = ChampagneGold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = formatNumber(coins),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = ChampagneGold
            )
        }
    }
}

@Composable
fun LiveBadge(online: Boolean, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (online) EmeraldLiveDark.copy(alpha = 0.92f) else VelvetSurfaceHigh.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, if (online) EmeraldLive.copy(alpha = 0.6f) else VelvetBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (online) EmeraldLive else MutedPlum)
            )
            Text(
                text = if (online) "LIVE" else "OFFLINE",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (online) EmeraldLive else MistLavender
            )
        }
    }
}

@Composable
fun VerifiedBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = "Verified 18+",
        tint = SkyInfo,
        modifier = modifier.size(16.dp)
    )
}

@Composable
fun StatusChip(
    label: String,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = background,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color = VelvetSurface,
    borderColor: Color = VelvetBorder,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(VelvetSurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AuroraPink,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PearlWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MistLavender
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                VeloraGradientButton(
                    text = actionLabel,
                    onClick = onAction,
                    testTag = "empty_state_action"
                )
            }
        }
    }
}

@Composable
fun RevenueSplitMiniCard(
    grossCoins: Long,
    deductionPct: Long,
    hostSharePct: Long,
    modifier: Modifier = Modifier
) {
    val ded = (grossCoins * deductionPct) / 100L
    val net = (grossCoins - ded).coerceAtLeast(0L)
    val hostCoins = (net * hostSharePct) / 100L
    val platformCoins = (net - hostCoins).coerceAtLeast(0L)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = DeepVelvet,
        borderColor = ElectricViolet.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transparent ${hostSharePct}:${100 - hostSharePct} Net Split",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricViolet
            )
            Text(
                text = "Deduction: $deductionPct%",
                style = MaterialTheme.typography.labelSmall,
                color = MistLavender
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SplitStat("Gross", "$grossCoins", PearlWhite)
            SplitStat("Eligible Net", "$net", SkyInfo)
            SplitStat("Host ($hostSharePct%)", "$hostCoins", ChampagneGold)
            SplitStat("Platform", "$platformCoins", AuroraPinkSoft)
        }
    }
}

@Composable
private fun SplitStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistLavender)
    }
}

fun formatNumber(value: Long): String = "%,d".format(Locale.US, value)

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    return SimpleDateFormat("dd MMM · hh:mm a", Locale.US).format(date)
}

fun formatDuration(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return "%02d:%02d".format(Locale.US, mins, secs)
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdUnits
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.BlockedEventEntity
import com.example.ui.MainUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalShieldColors
import com.example.vpn.NetworkTransportType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShieldScreen(
    uiState: MainUiState,
    onToggleProtection: () -> Unit,
    onToggleAppAds: (Boolean) -> Unit,
    onToggleWebAds: (Boolean) -> Unit,
    onToggleTrackers: (Boolean) -> Unit,
    onNavigateToLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val vpn = uiState.vpnState
    val isRunning = vpn.isRunning

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Shield Card
        item {
            ShieldHeroCard(
                isRunning = isRunning,
                hasInternet = vpn.hasInternet,
                transport = vpn.transportType,
                sessionBlocked = vpn.sessionBlockedCount,
                errorMessage = vpn.errorMessage,
                onToggleProtection = onToggleProtection
            )
        }

        // 3 Telemetry Metric Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    icon = Icons.Rounded.Block,
                    value = uiState.totalBlockedCount.toString(),
                    label = stringResource(R.string.metric_blocked_total),
                    accentColor = shieldColors.blocked,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.DataSaverOn,
                    value = formatBytesCompact(uiState.totalSavedBytes),
                    label = stringResource(R.string.metric_saved_traffic),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    icon = Icons.Rounded.Today,
                    value = uiState.todayBlockedCount.toString(),
                    label = stringResource(R.string.metric_blocked_today),
                    accentColor = shieldColors.active,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Filter Modules
        item {
            Text(
                text = stringResource(R.string.quick_filters_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, shieldColors.cardBorder)
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    FilterToggleRow(
                        icon = Icons.Rounded.AdUnits,
                        title = stringResource(R.string.filter_app_ads),
                        subtitle = stringResource(R.string.filter_app_ads_desc),
                        checked = uiState.settings.blockAppAds,
                        onCheckedChange = onToggleAppAds,
                        testTag = "toggle_app_ads"
                    )
                    FilterToggleRow(
                        icon = Icons.Rounded.Language,
                        title = stringResource(R.string.filter_web_ads),
                        subtitle = stringResource(R.string.filter_web_ads_desc),
                        checked = uiState.settings.blockWebAds,
                        onCheckedChange = onToggleWebAds,
                        testTag = "toggle_web_ads"
                    )
                    FilterToggleRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.filter_trackers),
                        subtitle = stringResource(R.string.filter_trackers_desc),
                        checked = uiState.settings.blockTrackers,
                        onCheckedChange = onToggleTrackers,
                        testTag = "toggle_trackers"
                    )
                }
            }
        }

        // Recent Intercepted Ads Preview Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_blocks_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onNavigateToLogs,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("see_all_logs_button")
                ) {
                    Text(text = stringResource(R.string.see_all))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (uiState.recentEvents.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, shieldColors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = stringResource(R.string.recent_blocks_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.recentEvents.take(4), key = { it.id }) { event ->
                RecentBlockRow(event = event)
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ShieldHeroCard(
    isRunning: Boolean,
    hasInternet: Boolean,
    transport: NetworkTransportType,
    sessionBlocked: Int,
    errorMessage: String?,
    onToggleProtection: () -> Unit
) {
    val shieldColors = LocalShieldColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "shield_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            isRunning && hasInternet -> shieldColors.active
            isRunning && !hasInternet -> shieldColors.waiting
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "status_color"
    )

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isRunning) statusColor.copy(alpha = 0.55f) else shieldColors.cardBorder
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Generated Hero Art Backdrop
            Image(
                painter = painterResource(id = R.drawable.img_shield_hero_1796118148999),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.extraLarge),
                alpha = if (isRunning) 0.42f else 0.18f
            )

            // Scrim gradient for sharp text legibility
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                shieldColors.heroOverlayStart,
                                shieldColors.heroOverlayEnd,
                                shieldColors.heroOverlayStart
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Live Connectivity Pill
                val (netIcon, netLabel, netTint) = when {
                    !hasInternet -> Triple(
                        Icons.Rounded.WifiOff,
                        stringResource(R.string.net_offline),
                        shieldColors.waiting
                    )
                    transport == NetworkTransportType.WIFI -> Triple(
                        Icons.Rounded.Wifi,
                        stringResource(R.string.net_online_wifi),
                        shieldColors.active
                    )
                    transport == NetworkTransportType.CELLULAR -> Triple(
                        Icons.Rounded.CellTower,
                        stringResource(R.string.net_online_cellular),
                        shieldColors.active
                    )
                    else -> Triple(
                        Icons.Rounded.Language,
                        stringResource(R.string.net_online_other),
                        shieldColors.active
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = netTint.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, netTint.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = netIcon,
                            contentDescription = null,
                            tint = netTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = netLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Animated Shield Emblem
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(124.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = this.center
                        val baseRadius = size.minDimension * 0.34f
                        if (isRunning) {
                            val expandingRadius = baseRadius + (size.minDimension * 0.16f * pulseProgress)
                            drawCircle(
                                color = statusColor.copy(alpha = (1f - pulseProgress) * 0.45f),
                                radius = expandingRadius,
                                center = center,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                        drawCircle(
                            color = statusColor.copy(alpha = if (isRunning) 0.22f else 0.10f),
                            radius = baseRadius * 1.18f,
                            center = center
                        )
                        drawCircle(
                            color = statusColor.copy(alpha = if (isRunning) 0.75f else 0.30f),
                            radius = baseRadius * 1.18f,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.GppGood else Icons.Rounded.GppBad,
                        contentDescription = stringResource(R.string.shield_title),
                        tint = if (isRunning) statusColor else Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(54.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedContent(targetState = Triple(isRunning, hasInternet, sessionBlocked), label = "status_text") { (running, online, blocked) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                running && online -> stringResource(R.string.shield_status_active)
                                running && !online -> stringResource(R.string.shield_status_waiting)
                                else -> stringResource(R.string.shield_status_inactive)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (running) {
                                "Joriy seansda bloklangan: $blocked ta • ${stringResource(R.string.shield_desc_active)}"
                            } else {
                                stringResource(R.string.shield_desc_inactive)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = shieldColors.blocked
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Primary "Ishga tushirish" / "To'xtatish" Action Button
                Button(
                    onClick = onToggleProtection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("start_stop_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) shieldColors.blocked else shieldColors.active,
                        contentColor = if (isRunning) Color.White else Color(0xFF022C22)
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) {
                            stringResource(R.string.shield_btn_stop)
                        } else {
                            stringResource(R.string.shield_btn_start)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, shieldColors.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (checked) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun RecentBlockRow(event: BlockedEventEntity) {
    val shieldColors = LocalShieldColors.current
    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestamp))

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, shieldColors.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(shieldColors.blockedContainer)
                    .border(1.dp, shieldColors.blocked.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = shieldColors.blocked,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.domain,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${event.category} • $timeStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun formatBytesCompact(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

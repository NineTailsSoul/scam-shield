package com.scamshield.app.ui.scamshield

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.scamshield.app.G
import com.scamshield.app.db.ScamCallHistoryItem
import com.scamshield.app.db.ScamHistoryStore
import com.scamshield.app.service.ai.ScamRiskLevel
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
) {
    val ctx = LocalContext.current
    val spfGlobal = remember { spf.Global(ctx) }

    var isEnabled by remember { mutableStateOf(G.globallyEnabled.value) }
    var autoProtect by remember { mutableStateOf(spfGlobal.isAutoProtectOnPickup) }
    var rootMode by remember { mutableStateOf(spfGlobal.isRootMode) }
    var history by remember { mutableStateOf(ScamHistoryStore.list(ctx)) }

    LifecycleResumeEffect(Unit) {
        isEnabled = G.globallyEnabled.value
        autoProtect = spfGlobal.isAutoProtectOnPickup
        rootMode = spfGlobal.isRootMode
        history = ScamHistoryStore.list(ctx)
        onPauseOrDispose {}
    }

    val cardColor by animateColorAsState(
        targetValue = if (isEnabled) ScamColors.BlueSafe.copy(alpha = 0.16f) else ScamColors.SurfaceCard,
        label = "homeStatusBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEnabled) ScamColors.BlueSafe else ScamColors.BorderSubtle,
        label = "homeStatusBorder"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScamColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scam Shield",
                color = ScamColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            if (rootMode) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ScamColors.AccentTeal.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Root Mode",
                        color = ScamColors.AccentTeal,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Main Protection Switch Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardColor)
                .border(1.5.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (isEnabled) ScamColors.BlueSafe else ScamColors.GreyUnknown.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isEnabled) "Protection Active" else "Protection Paused",
                    color = ScamColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        !isEnabled -> "Turn on to guard incoming & live calls"
                        autoProtect -> "Auto-starts AI on call pickup"
                        else -> "Asks you on call pickup"
                    },
                    color = ScamColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
            Switch(
                checked = isEnabled,
                onCheckedChange = { turningOn ->
                    if (turningOn) {
                        G.permissionChain.ask(
                            ctx,
                            listOf(
                                PermissionWrapper(Permission.callScreening),
                                PermissionWrapper(Permission.phoneState),
                                PermissionWrapper(Permission.recordAudio),
                            )
                        ) { granted ->
                            if (granted) {
                                spfGlobal.isGloballyEnabled = true
                                spfGlobal.isCallEnabled = true
                                G.globallyEnabled.value = true
                                G.callEnabled.value = true
                                isEnabled = true
                            } else {
                                onOpenPermissions()
                            }
                        }
                    } else {
                        spfGlobal.isGloballyEnabled = false
                        G.globallyEnabled.value = false
                        isEnabled = false
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = ScamColors.BlueSafe,
                )
            )
        }

        // Recent Call History Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Checked Calls",
                color = ScamColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (history.isNotEmpty()) {
                IconButton(onClick = {
                    ScamHistoryStore.clear(ctx)
                    history = emptyList()
                }) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Clear history",
                        tint = ScamColors.TextSecondary
                    )
                }
            }
        }

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ScamColors.SurfaceCard)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = ScamColors.GreyUnknown,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No checked calls yet",
                        color = ScamColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Protected calls will appear here with their risk colour and short reason. Audio is never saved.",
                        color = ScamColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(history, key = { it.id }) { item ->
                    HistoryRiskCard(item)
                }
            }
        }
    }
}

@Composable
private fun HistoryRiskCard(item: ScamCallHistoryItem) {
    val (color, icon, label) = when (item.risk) {
        ScamRiskLevel.LOW -> Triple(ScamColors.BlueSafe, Icons.Filled.VerifiedUser, "No scam signs yet")
        ScamRiskLevel.HIGH -> Triple(ScamColors.RedDanger, Icons.Filled.Warning, "Likely fraud")
        ScamRiskLevel.UNKNOWN -> Triple(ScamColors.GreyUnknown, Icons.Filled.CloudOff, "Cannot hear / No internet")
    }
    val timeText = remember(item.timeMillis) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.timeMillis))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ScamColors.SurfaceCard)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.number,
                    color = ScamColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = timeText,
                    color = ScamColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Text(
                text = label,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (item.reason.isNotBlank()) {
                Text(
                    text = item.reason,
                    color = ScamColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }
}

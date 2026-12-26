package com.scamshield.app.ui.scamshield

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.scamshield.app.service.ai.ScamAssessment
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
    var showAssistant by remember { mutableStateOf(false) }
    var showDemo by remember { mutableStateOf(false) }
    var demoIndex by remember { mutableIntStateOf(0) }

    val demoStates = remember {
        listOf(
            ScamAssessment(
                risk = ScamRiskLevel.LOW,
                reason = "Normal conversation, no scam signs yet.",
                questionToAsk = "Ask which office or branch they are calling from.",
                isConnected = true
            ),
            ScamAssessment(
                risk = ScamRiskLevel.DELIVERY,
                reason = "Caller mentions courier / food parcel delivery.",
                questionToAsk = "Ask which item and app the order is from.",
                isConnected = true
            ),
            ScamAssessment(
                risk = ScamRiskLevel.HIGH,
                reason = "Caller is asking for bank OTP / KYC urgency.",
                questionToAsk = "Say you will visit the bank branch directly.",
                isConnected = true
            ),
            ScamAssessment(
                risk = ScamRiskLevel.UNKNOWN,
                reason = "No internet or audio is too quiet.",
                questionToAsk = "",
                isConnected = false
            )
        )
    }

    LifecycleResumeEffect(Unit) {
        isEnabled = G.globallyEnabled.value
        autoProtect = spfGlobal.isAutoProtectOnPickup
        rootMode = spfGlobal.isRootMode
        history = ScamHistoryStore.list(ctx)
        onPauseOrDispose {}
    }

    if (showAssistant) {
        AiAssistantSheet(onDismiss = { showAssistant = false })
    }

    val cardColor by animateColorAsState(
        targetValue = if (isEnabled) ScamColors.SurfaceElevated else ScamColors.SurfaceCard,
        label = "homeStatusBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEnabled) ScamColors.MonoAccent.copy(alpha = 0.7f) else ScamColors.BorderSubtle,
        label = "homeStatusBorder"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScamColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AppUiLang.t("Scam Shield", "स्कैम शील्ड"),
                color = ScamColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            if (rootMode) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ScamColors.SurfaceElevated)
                        .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Root",
                        color = ScamColors.MonoAccent,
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
                .animateContentSize()
                .clip(RoundedCornerShape(18.dp))
                .background(cardColor)
                .border(1.dp, borderColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isEnabled) ScamColors.MonoAccent else ScamColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = if (isEnabled) ScamColors.Background else ScamColors.TextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (isEnabled) {
                        AppUiLang.t("Protection Active", "सुरक्षा चालू है")
                    } else {
                        AppUiLang.t("Protection Paused", "सुरक्षा बंद है")
                    },
                    color = ScamColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when {
                        !isEnabled -> AppUiLang.t("Turn on to guard live calls", "कॉल सुरक्षा शुरू करने के लिए चालू करें")
                        autoProtect -> AppUiLang.t("Auto-starts AI on pickup", "कॉल उठते ही AI शुरू होगा")
                        else -> AppUiLang.t("Asks you on call pickup", "कॉल उठने पर आपसे पूछेगा")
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
                    checkedThumbColor = ScamColors.Background,
                    checkedTrackColor = ScamColors.MonoAccent,
                )
            )
        }

        // Action Row: Ask Shield AI + Demo Mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showAssistant = true },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ScamColors.Background, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = AppUiLang.t("Ask Shield AI", "Shield AI से पूछें"),
                    color = ScamColors.Background,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            OutlinedButton(
                onClick = {
                    if (showDemo) {
                        demoIndex = (demoIndex + 1) % demoStates.size
                    } else {
                        showDemo = true
                    }
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ScamColors.TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = if (showDemo) "Next Demo" else "Demo Mode",
                    color = ScamColors.TextPrimary,
                    fontSize = 13.sp
                )
            }
        }

        // Demo Mode Preview Card
        AnimatedVisibility(visible = showDemo) {
            val demo = demoStates[demoIndex]
            val demoColor = when (demo.risk) {
                ScamRiskLevel.LOW -> ScamColors.MonoAccent
                ScamRiskLevel.DELIVERY -> ScamColors.OrangeDelivery
                ScamRiskLevel.HIGH -> ScamColors.RedDanger
                ScamRiskLevel.UNKNOWN -> ScamColors.GreyUnknown
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ScamColors.SurfaceCard)
                    .border(1.dp, demoColor, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DEMO MODE • ${demo.label}",
                        color = demoColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Close",
                        color = ScamColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(demo.reason, color = ScamColors.TextPrimary, fontSize = 14.sp)
                if (demo.questionToAsk.isNotBlank()) {
                    Text("Ask them this: ${demo.questionToAsk}", color = ScamColors.TextSecondary, fontSize = 13.sp)
                }
                demo.warningBanner?.let {
                    Text(it, color = ScamColors.RedDanger, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { showDemo = false },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Hide Demo", color = ScamColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }

        // Checked Calls Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AppUiLang.t("Checked Calls", "जांची गई कॉल्स"),
                color = ScamColors.TextPrimary,
                fontSize = 16.sp,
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(ScamColors.SurfaceCard)
                    .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(16.dp))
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
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = AppUiLang.t("No checked calls yet", "अभी तक कोई कॉल नहीं"),
                        color = ScamColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = AppUiLang.t(
                            "Protected calls appear here with risk colour and short reason. Audio is never saved.",
                            "सुरक्षित कॉल्स यहाँ दिखेंगी। ऑडियो कभी सेव नहीं होता।"
                        ),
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
        ScamRiskLevel.LOW -> Triple(ScamColors.MonoAccent, Icons.Filled.VerifiedUser, "No scam signs yet")
        ScamRiskLevel.DELIVERY -> Triple(ScamColors.OrangeDelivery, Icons.Filled.LocalShipping, "Delivery / Service")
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
                .size(38.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.number,
                    color = ScamColors.TextPrimary,
                    fontSize = 15.sp,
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

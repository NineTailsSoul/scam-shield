package com.scamshield.app.ui.scamshield

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import com.scamshield.app.service.CallAccessibilityService
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper

@Composable
fun OnboardingScreen(onContinue: () -> Unit) {
    val ctx = LocalContext.current

    var callScreenOk by remember { mutableStateOf(Permission.callScreening.check(ctx)) }
    var micOk by remember { mutableStateOf(Permission.recordAudio.check(ctx)) }
    var phoneOk by remember { mutableStateOf(Permission.phoneState.check(ctx)) }
    var answerOk by remember { mutableStateOf(Permission.answerCalls.check(ctx)) }
    var overlayOk by remember { mutableStateOf(Permission.showOverlay.check(ctx)) }
    var a11yOk by remember { mutableStateOf(CallAccessibilityService.isEnabled(ctx)) }

    LifecycleResumeEffect(Unit) {
        callScreenOk = Permission.callScreening.check(ctx).also { Permission.callScreening.isGranted = it }
        micOk = Permission.recordAudio.check(ctx).also { Permission.recordAudio.isGranted = it }
        phoneOk = Permission.phoneState.check(ctx).also { Permission.phoneState.isGranted = it }
        answerOk = Permission.answerCalls.check(ctx).also { Permission.answerCalls.isGranted = it }
        overlayOk = Permission.showOverlay.check(ctx).also { Permission.showOverlay.isGranted = it }
        a11yOk = CallAccessibilityService.isEnabled(ctx)
        onPauseOrDispose {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScamColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = ScamColors.BlueSafe,
                modifier = Modifier.size(34.dp)
            )
            Column {
                Text(
                    text = "Welcome to Scam Shield",
                    color = ScamColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Real-time AI call fraud protection",
                    color = ScamColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        }

        // Privacy Disclosure Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ScamColors.BlueSafe.copy(alpha = 0.14f))
                .border(1.dp, ScamColors.BlueSafe.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = ScamColors.BlueSafe)
                Text(
                    text = "How your privacy works",
                    color = ScamColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "When you turn on AI protection during a call, live call audio is sent to Google Gemini AI to check for scam signs. Audio and transcripts are NEVER saved on your phone, in Firebase, or in logs.",
                color = ScamColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }

        // One-tap Grant All Runtime + Overlay Permissions
        Button(
            onClick = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.callScreening),
                        PermissionWrapper(Permission.recordAudio),
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                        PermissionWrapper(Permission.showOverlay),
                    )
                ) {
                    callScreenOk = Permission.callScreening.check(ctx)
                    micOk = Permission.recordAudio.check(ctx)
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                    overlayOk = Permission.showOverlay.check(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Allow All Permissions (1-Tap)",
                color = ScamColors.Background,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        PermissionItemCard(
            title = "1. Caller ID & Call Screening",
            description = "Checks incoming numbers and blocks known scam callers.",
            granted = callScreenOk,
            onGrant = {
                G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.callScreening))) {
                    callScreenOk = it
                }
            }
        )

        // One-tap Grant All Runtime + Overlay Permissions
        Button(
            onClick = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.callScreening),
                        PermissionWrapper(Permission.recordAudio),
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                        PermissionWrapper(Permission.showOverlay),
                    )
                ) {
                    callScreenOk = Permission.callScreening.check(ctx)
                    micOk = Permission.recordAudio.check(ctx)
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                    overlayOk = Permission.showOverlay.check(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Allow All Permissions (1-Tap)",
                color = ScamColors.Background,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        PermissionItemCard(
            title = "2. Microphone",
            description = "Listens to the call ONLY while you are in a protected call.",
            granted = micOk,
            onGrant = {
                G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) {
                    micOk = it
                }
            }
        )

        // One-tap Grant All Runtime + Overlay Permissions
        Button(
            onClick = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.callScreening),
                        PermissionWrapper(Permission.recordAudio),
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                        PermissionWrapper(Permission.showOverlay),
                    )
                ) {
                    callScreenOk = Permission.callScreening.check(ctx)
                    micOk = Permission.recordAudio.check(ctx)
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                    overlayOk = Permission.showOverlay.check(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Allow All Permissions (1-Tap)",
                color = ScamColors.Background,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        PermissionItemCard(
            title = "3. Phone State & Cut Call",
            description = "Knows when you pick up or hang up, and lets the Cut Call button work.",
            granted = phoneOk && answerOk,
            onGrant = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                    )
                ) {
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                }
            }
        )

        // One-tap Grant All Runtime + Overlay Permissions
        Button(
            onClick = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.callScreening),
                        PermissionWrapper(Permission.recordAudio),
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                        PermissionWrapper(Permission.showOverlay),
                    )
                ) {
                    callScreenOk = Permission.callScreening.check(ctx)
                    micOk = Permission.recordAudio.check(ctx)
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                    overlayOk = Permission.showOverlay.check(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Allow All Permissions (1-Tap)",
                color = ScamColors.Background,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        PermissionItemCard(
            title = "4. Display Over Other Apps",
            description = "Shows the live BLUE / RED / GREY warning card on top of the call screen.",
            granted = overlayOk,
            onGrant = {
                G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.showOverlay))) {
                    overlayOk = it
                }
            }
        )

        // One-tap Grant All Runtime + Overlay Permissions
        Button(
            onClick = {
                G.permissionChain.ask(
                    ctx,
                    listOf(
                        PermissionWrapper(Permission.callScreening),
                        PermissionWrapper(Permission.recordAudio),
                        PermissionWrapper(Permission.phoneState),
                        PermissionWrapper(Permission.answerCalls),
                        PermissionWrapper(Permission.showOverlay),
                    )
                ) {
                    callScreenOk = Permission.callScreening.check(ctx)
                    micOk = Permission.recordAudio.check(ctx)
                    phoneOk = Permission.phoneState.check(ctx)
                    answerOk = Permission.answerCalls.check(ctx)
                    overlayOk = Permission.showOverlay.check(ctx)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Allow All Permissions (1-Tap)",
                color = ScamColors.Background,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        PermissionItemCard(
            title = "5. Accessibility Service",
            description = "Allows mic protection to start automatically during a call without root.",
            granted = a11yOk,
            onGrant = {
                ctx.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
        ) {
            Text(
                text = "Continue to Scam Shield",
                color = ScamColors.Background,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ScamColors.SurfaceCard)
            .border(
                1.dp,
                if (granted) ScamColors.AccentTeal.copy(alpha = 0.5f) else ScamColors.BorderSubtle,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                color = ScamColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                color = ScamColors.TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
        if (granted) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Granted",
                tint = ScamColors.AccentTeal,
                modifier = Modifier.size(28.dp)
            )
        } else {
            OutlinedButton(
                onClick = onGrant,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Allow", color = ScamColors.BlueSafe, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

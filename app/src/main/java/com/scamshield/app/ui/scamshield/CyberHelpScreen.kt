package com.scamshield.app.ui.scamshield

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CyberHelpScreen() {
    val ctx = LocalContext.current
    val isDark = ScamThemeState.palette.isDark

    // Softened muted terracotta/crimson palette so Cyber Help is comfortable on the eyes
    val softAlertBg by animateColorAsState(
        targetValue = if (isDark) Color(0xFF1E1517) else Color(0xFFF3E7E5),
        animationSpec = tween(300),
        label = "cyberAlertBg"
    )
    val softAlertBorder by animateColorAsState(
        targetValue = if (isDark) Color(0xFF4B2B30) else Color(0xFFDAB7B2),
        animationSpec = tween(300),
        label = "cyberAlertBorder"
    )
    val softAlertAccent by animateColorAsState(
        targetValue = if (isDark) Color(0xFFA94A47) else Color(0xFFB34B43),
        animationSpec = tween(300),
        label = "cyberAlertAccent"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScamColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Cyber Help",
            color = ScamColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        // Emergency Helpline 1930 Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(softAlertBg)
                .border(1.dp, softAlertBorder, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = softAlertAccent, modifier = Modifier.size(28.dp))
                Text(
                    text = "Lost money or shared an OTP?",
                    color = ScamColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Call the National Cybercrime Helpline immediately at 1930 to freeze the transaction before the money moves.",
                color = ScamColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(intent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = softAlertAccent)
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Dial 1930 Now",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Official Portal Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ScamColors.SurfaceCard)
                .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "File an Online Complaint",
                color = ScamColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Report cyber fraud, fake police/CBI calls, or UPI scams on the official government portal.",
                color = ScamColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://cybercrime.gov.in")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(intent)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.OpenInBrowser, contentDescription = null, tint = ScamColors.BlueSafe)
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Open cybercrime.gov.in",
                    color = ScamColors.BlueSafe,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Golden Safety Rules Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ScamColors.SurfaceCard)
                .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = ScamColors.BlueSafe)
                Text(
                    text = "Golden Safety Rules",
                    color = ScamColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("• Never share OTP, PIN, CVV, or bank passwords.", color = ScamColors.TextSecondary, fontSize = 14.sp)
            Text("• Police, CBI, and Customs NEVER arrest people on video/phone calls.", color = ScamColors.TextSecondary, fontSize = 14.sp)
            Text("• Never install AnyDesk, TeamViewer, or RustDesk for any caller.", color = ScamColors.TextSecondary, fontSize = 14.sp)
            Text("• Hang up and dial your bank's official number from the back of your card.", color = ScamColors.TextSecondary, fontSize = 14.sp)
        }
    }
}

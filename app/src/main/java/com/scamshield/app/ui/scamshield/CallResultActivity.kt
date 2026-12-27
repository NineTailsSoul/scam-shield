package com.scamshield.app.ui.scamshield

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.scamshield.app.Events
import com.scamshield.app.db.SpamTable
import com.scamshield.app.service.ai.ScamReportRepository
import com.scamshield.app.service.ai.ScamRiskLevel

class CallResultActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_NUMBER = "number"
        private const val EXTRA_RISK = "risk"
        private const val EXTRA_REASON = "reason"

        fun launch(ctx: Context, number: String, risk: ScamRiskLevel, reason: String) {
            val intent = Intent(ctx, CallResultActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_NUMBER, number)
                putExtra(EXTRA_RISK, risk.name)
                putExtra(EXTRA_REASON, reason)
            }
            ctx.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        ScamThemeState.applyPref(this, com.scamshield.app.util.spf.Global(this).uiPalette)

        val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty().ifBlank { "Unknown" }
        val riskName = intent.getStringExtra(EXTRA_RISK)
        val risk = ScamRiskLevel.entries.firstOrNull { it.name == riskName } ?: ScamRiskLevel.UNKNOWN
        val reason = intent.getStringExtra(EXTRA_REASON).orEmpty()

        val (color, icon, label) = when (risk) {
            ScamRiskLevel.LOW -> Triple(ScamColors.MonoAccent, Icons.Filled.VerifiedUser, "No scam signs yet")
            ScamRiskLevel.DELIVERY -> Triple(ScamColors.OrangeDelivery, Icons.Filled.LocalShipping, "Delivery / Service")
            ScamRiskLevel.HIGH -> Triple(ScamColors.RedDanger, Icons.Filled.Warning, "Likely fraud")
            ScamRiskLevel.UNKNOWN -> Triple(ScamColors.GreyUnknown, Icons.Filled.CloudOff, "Cannot hear / No internet")
        }

        setContent {
            ScamShieldTheme {
                val scope = rememberCoroutineScope()
                var reported by remember { mutableStateOf(false) }
                var blocked by remember {
                    mutableStateOf(SpamTable.findByNumber(this, number) != null)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ScamColors.Background)
                        .systemBarsPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Call Summary",
                        color = ScamColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(color.copy(alpha = 0.14f))
                            .border(1.5.dp, color, RoundedCornerShape(20.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(30.dp))
                            Column {
                                Text(
                                    text = label,
                                    color = color,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = number,
                                    color = ScamColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (reason.isNotBlank()) {
                            Text(
                                text = reason,
                                color = ScamColors.TextSecondary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        }
                        if (risk == ScamRiskLevel.HIGH) {
                            Text(
                                text = "Do not share OTP, PIN or password.",
                                color = ScamColors.RedDanger,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!reported) {
                                    scope.launch {
                                        val ok = ScamReportRepository.reportNumber(number)
                                        if (ok) reported = true
                                    }
                                }
                            },
                            enabled = !reported && number != "Unknown",
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.WarningAmber)
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.Black)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = if (reported) "Reported" else "Report",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                if (!blocked && number != "Unknown") {
                                    SpamTable.add(this@CallResultActivity, number)
                                    Events.spamDbUpdated.fire()
                                    blocked = true
                                }
                            },
                            enabled = !blocked && number != "Unknown",
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ScamColors.RedDanger)
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = if (blocked) "Blocked" else "Block",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    OutlinedButton(
                        onClick = { finish() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Done", color = ScamColors.TextPrimary, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

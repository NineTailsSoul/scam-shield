package com.scamshield.app.ui.scamshield

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.launch
import com.scamshield.app.G
import com.scamshield.app.db.ScamHistoryStore
import com.scamshield.app.service.ai.ScamReportRepository
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AssistantChatMsg(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val offerDial1930: Boolean = false,
    val reportCandidateNumber: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val messages = remember {
        mutableStateListOf(
            AssistantChatMsg(
                isUser = false,
                text = AppUiLang.t(
                    "Hi, I am Shield AI. Ask me about your recent calls, what to do if you shared an OTP, or ask me to report a scam number / dial 1930.",
                    "नमस्ते, मैं Shield AI हूँ। आप अपनी हाल की कॉल्स, OTP शेयर होने पर क्या करें, या किसी नंबर की रिपोर्ट / 1930 पर कॉल करने के बारे में पूछ सकते हैं।"
                )
            )
        )
    }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var listeningVoice by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    fun sendQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || loading) return
        input = ""
        messages.add(AssistantChatMsg(isUser = true, text = trimmed))
        loading = true

        scope.launch {
            val reply = askShieldAssistant(ctx, trimmed)
            messages.add(reply)
            loading = false
        }
    }

    fun stopVoiceInput() {
        listeningVoice = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun startVoiceInput() {
        if (listeningVoice) {
            stopVoiceInput()
            voiceStatus = null
            return
        }
        G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.recordAudio))) { ok ->
            if (!ok) {
                voiceStatus = "Microphone permission is required for voice."
                return@ask
            }
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                voiceStatus = "Voice recognition is not available on this device."
                return@ask
            }
            try {
                speechRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(ctx)
                speechRecognizer = sr
                listeningVoice = true
                voiceStatus = "Listening... Speak now (tap mic to stop)"
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        voiceStatus = "Listening... Speak now"
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        listeningVoice = false
                        voiceStatus = "Processing voice..."
                    }
                    override fun onError(error: Int) {
                        listeningVoice = false
                        voiceStatus = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic and try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap mic and try again."
                            SpeechRecognizer.ERROR_AUDIO -> "Mic busy or blocked."
                            else -> "Voice error ($error). Try typing or tap mic again."
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        listeningVoice = false
                        voiceStatus = null
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            sendQuery(text)
                        } else {
                            voiceStatus = "Didn't catch that. Try again."
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) input = text
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                sr.startListening(intent)
            } catch (_: Exception) {
                listeningVoice = false
                voiceStatus = "Could not start mic. Try typing."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ScamColors.SurfaceCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shield AI Assistant",
                    color = ScamColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ScamColors.TextSecondary)
                }
            }

            // Quick Prompt Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Check recent calls",
                    "I shared OTP!",
                    "Report last scam"
                ).forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ScamColors.SurfaceElevated)
                            .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { sendQuery(chip) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(chip, color = ScamColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (msg.isUser) ScamColors.MonoAccent else ScamColors.SurfaceElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isUser) ScamColors.Background else ScamColors.TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                            if (msg.offerDial1930) {
                                Button(
                                    onClick = {
                                        ctx.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930")).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ScamColors.RedDanger)
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Dial 1930 (Cybercrime)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                            msg.reportCandidateNumber?.let { num ->
                                var reported by remember(msg.id) { mutableStateOf(false) }
                                Button(
                                    onClick = {
                                        if (!reported) {
                                            scope.launch {
                                                if (ScamReportRepository.reportNumber(num)) {
                                                    reported = true
                                                }
                                            }
                                        }
                                    },
                                    enabled = !reported,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ScamColors.OrangeDelivery)
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = if (reported) "Reported $num" else "Report $num",
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
                if (loading) {
                    item {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = ScamColors.MonoAccent,
                            strokeWidth = 2.dp
                        )
                    }
                }
            }

            // Voice Listening Status Banner
            voiceStatus?.let { status ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (listeningVoice) ScamColors.RedDanger.copy(alpha = 0.16f) else ScamColors.SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (listeningVoice) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ScamColors.RedDanger)
                        )
                    }
                    Text(
                        text = status,
                        color = if (listeningVoice) ScamColors.RedDanger else ScamColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask Shield AI...", color = ScamColors.TextSecondary, fontSize = 14.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ScamColors.TextPrimary,
                        unfocusedTextColor = ScamColors.TextPrimary,
                        focusedBorderColor = ScamColors.MonoAccent,
                        unfocusedBorderColor = ScamColors.BorderSubtle
                    )
                )
                IconButton(
                    onClick = { startVoiceInput() },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (listeningVoice) ScamColors.RedDanger else ScamColors.SurfaceElevated)
                ) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Speak",
                        tint = if (listeningVoice) Color.White else ScamColors.TextPrimary
                    )
                }
                IconButton(
                    onClick = { sendQuery(input) },
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(ScamColors.MonoAccent)
                ) {
                    Icon(Icons.Filled.Send, contentDescription = "Send", tint = ScamColors.Background)
                }
            }
        }
    }
}

private suspend fun askShieldAssistant(ctx: Context, userMessage: String): AssistantChatMsg {
    val history = ScamHistoryStore.list(ctx).take(15)
    val historySummary = if (history.isEmpty()) {
        "No checked calls in history yet."
    } else {
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        history.joinToString("\n") {
            "- ${it.number} | ${fmt.format(Date(it.timeMillis))} | ${it.risk.name} | ${it.reason}"
        }
    }

    val dialTool = FunctionDeclaration(
        name = "offer_dial_1930",
        description = "Show a button for the user to dial India's 1930 cybercrime helpline.",
        parameters = mapOf(),
        optionalParameters = listOf()
    )
    val reportTool = FunctionDeclaration(
        name = "offer_report_number",
        description = "Show a button for the user to report a suspicious phone number from history.",
        parameters = mapOf(
            "number" to Schema.string("The phone number to report.")
        ),
        optionalParameters = listOf()
    )

    return try {
        ScamReportRepository.ensureSignedIn()
        val lang = spf.Global(ctx).aiLanguage
        val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-2.5-flash",
            tools = listOf(Tool.functionDeclarations(listOf(dialTool, reportTool))),
            systemInstruction = content {
                text(
                    """
                    You are Shield AI, a concise fraud-help assistant inside Scam Shield.
                    Reply in short, simple sentences ($lang).
                    Here is the user's recent call check history (number, time, risk, reason):
                    $historySummary
                    - If the user lost money, shared OTP/PIN, or asks for government helpline, call `offer_dial_1930`.
                    - If the user wants to report a suspicious call from history, call `offer_report_number` with that number.
                    """.trimIndent()
                )
            }
        )

        val response = model.generateContent(userMessage)
        var offer1930 = false
        var reportNum: String? = null
        response.functionCalls.forEach { fc ->
            when (fc.name) {
                "offer_dial_1930" -> offer1930 = true
                "offer_report_number" -> reportNum = fc.args["number"]?.jsonPrimitive?.contentOrNull
            }
        }
        val text = response.text?.trim().takeIf { !it.isNullOrBlank() }
            ?: if (offer1930) "Tap below to dial 1930 immediately." else "Here is what I found in your call history."

        AssistantChatMsg(
            isUser = false,
            text = text,
            offerDial1930 = offer1930,
            reportCandidateNumber = reportNum
        )
    } catch (e: Exception) {
        AssistantChatMsg(
            isUser = false,
            text = "Could not reach AI right now (${e.javaClass.simpleName}). If this is an emergency, dial 1930 below.",
            offerDial1930 = true
        )
    }
}

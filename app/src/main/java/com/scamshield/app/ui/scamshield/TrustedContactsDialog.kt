package com.scamshield.app.ui.scamshield

import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scamshield.app.G
import com.scamshield.app.db.TrustedContact
import com.scamshield.app.db.TrustedContactsStore
import com.scamshield.app.util.Permission
import com.scamshield.app.util.PermissionWrapper
import com.scamshield.app.util.spf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TrustedContactsDialog(
    onDismiss: () -> Unit,
    onChanged: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val spfGlobal = remember { spf.Global(ctx) }

    var hasContactsPerm by remember { mutableStateOf(Permission.contacts.check(ctx)) }
    var trustedList by remember { mutableStateOf(TrustedContactsStore.list(ctx)) }
    var phoneContacts by remember { mutableStateOf<List<TrustedContact>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var popupTimerSec by remember { mutableIntStateOf(spfGlobal.popupAutoHideSeconds) }

    LaunchedEffect(hasContactsPerm) {
        if (hasContactsPerm) {
            phoneContacts = withContext(Dispatchers.IO) {
                TrustedContactsStore.loadPhoneContacts(ctx)
            }
        }
    }

    val trustedKeys = remember(trustedList) { trustedList.map { it.key }.toSet() }
    val filteredPhoneContacts = remember(phoneContacts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            phoneContacts
        } else {
            val digitsQ = q.filter { it.isDigit() }
            phoneContacts.filter { c ->
                c.name.lowercase().contains(q) ||
                    c.number.lowercase().contains(q) ||
                    (digitsQ.isNotEmpty() && c.key.contains(digitsQ))
            }
        }
    }

    val timerOptions = listOf(
        0 to AppUiLang.t("Always", "हमेशा"),
        15 to "15s",
        30 to "30s",
        60 to "1m",
        120 to "2m",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ScamColors.Background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppUiLang.t("Trusted Contacts", "भरोसेमंद संपर्क"),
                        color = ScamColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = AppUiLang.t(
                            "AI popup stays minimized on these calls. Tap the side pill anytime to turn AI on.",
                            "इन कॉल्स पर AI पॉपअप बंद रहेगा। संदेह होने पर कॉल के बीच में चालू कर सकते हैं।"
                        ),
                        color = ScamColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = ScamColors.TextSecondary)
                }
            }

            // Popup Auto-Hide Timer Selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ScamColors.SurfaceCard)
                    .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = ScamColors.MonoAccent, modifier = Modifier.size(16.dp))
                    Text(
                        text = AppUiLang.t("Auto-hide popup timer", "पॉपअप ऑटो-हाइड टाइमर"),
                        color = ScamColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = AppUiLang.t(
                        "Minimizes the popup to a small side button after the timer (never hides Red fraud alerts).",
                        "टाइम पूरा होने पर पॉपअप छोटे बटन में बदल जाएगा (Red अलर्ट कभी नहीं छिपेगा)।"
                    ),
                    color = ScamColors.TextSecondary,
                    fontSize = 11.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(timerOptions) { (sec, label) ->
                        val selected = popupTimerSec == sec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) ScamColors.MonoAccent else ScamColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (selected) ScamColors.MonoAccent else ScamColors.BorderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    popupTimerSec = sec
                                    spfGlobal.popupAutoHideSeconds = sec
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) ScamColors.OnMonoAccent else ScamColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Search bar (name or number)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        text = AppUiLang.t("Search name or number...", "नाम या नंबर खोजें..."),
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = ScamColors.TextSecondary)
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            // Quick add raw number if user typed >= 4 digits not yet added
            val typedDigits = TrustedContactsStore.normalizeKey(query)
            if (typedDigits.length >= 4 && typedDigits !in trustedKeys &&
                phoneContacts.none { it.key == typedDigits }
            ) {
                OutlinedButton(
                    onClick = {
                        if (TrustedContactsStore.add(ctx, query.trim(), query.trim(), null)) {
                            trustedList = TrustedContactsStore.list(ctx)
                            query = ""
                            onChanged()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = ScamColors.MonoAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Add \"${query.trim()}\" to Trusted", color = ScamColors.MonoAccent)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                if (trustedList.isNotEmpty()) {
                    item {
                        Text(
                            text = AppUiLang.t("Trusted (${trustedList.size})", "भरोसेमंद (${trustedList.size})"),
                            color = ScamColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(trustedList, key = { "trusted_${it.key}" }) { contact ->
                        ContactPersonRow(
                            contact = contact,
                            isTrusted = true,
                            onAction = {
                                TrustedContactsStore.remove(ctx, contact.key)
                                trustedList = TrustedContactsStore.list(ctx)
                                onChanged()
                            }
                        )
                    }
                }

                item {
                    Text(
                        text = AppUiLang.t("Phone Contacts", "फ़ोन के संपर्क"),
                        color = ScamColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (!hasContactsPerm) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ScamColors.SurfaceCard)
                                .border(1.dp, ScamColors.BorderSubtle, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = AppUiLang.t(
                                    "Allow Contacts permission to pick contacts with photo, name, and number.",
                                    "फ़ोटो, नाम और नंबर वाले संपर्क देखने के लिए कॉन्टैक्ट्स की अनुमति दें।"
                                ),
                                color = ScamColors.TextSecondary,
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = {
                                    G.permissionChain.ask(ctx, listOf(PermissionWrapper(Permission.contacts))) { granted ->
                                        hasContactsPerm = granted || Permission.contacts.check(ctx)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ScamColors.MonoAccent)
                            ) {
                                Text("Allow Contacts", color = ScamColors.OnMonoAccent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else if (filteredPhoneContacts.isEmpty()) {
                    item {
                        Text(
                            text = AppUiLang.t("No matching contacts found.", "कोई संपर्क नहीं मिला।"),
                            color = ScamColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(filteredPhoneContacts, key = { "phone_${it.key}" }) { contact ->
                        val added = contact.key in trustedKeys
                        ContactPersonRow(
                            contact = contact,
                            isTrusted = added,
                            onAction = {
                                if (added) {
                                    TrustedContactsStore.remove(ctx, contact.key)
                                } else {
                                    TrustedContactsStore.add(ctx, contact.name, contact.number, contact.photoUri)
                                }
                                trustedList = TrustedContactsStore.list(ctx)
                                onChanged()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactPersonRow(
    contact: TrustedContact,
    isTrusted: Boolean,
    onAction: () -> Unit,
) {
    val ctx = LocalContext.current
    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, contact.photoUri) {
        value = if (contact.photoUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    ctx.contentResolver.openInputStream(Uri.parse(contact.photoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ScamColors.SurfaceCard)
            .border(
                1.dp,
                if (isTrusted) ScamColors.MonoAccent.copy(alpha = 0.55f) else ScamColors.BorderSubtle,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Photo / Monogram Avatar
        if (avatarBitmap != null) {
            Image(
                bitmap = avatarBitmap!!,
                contentDescription = contact.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ScamColors.SurfaceElevated)
                    .border(1.dp, ScamColors.BorderSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val initial = contact.name.firstOrNull()?.uppercaseChar()?.toString()
                if (initial != null && initial[0].isLetter()) {
                    Text(
                        text = initial,
                        color = ScamColors.MonoAccent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = ScamColors.TextSecondary)
                }
            }
        }

        // Name + Number
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = contact.name,
                color = ScamColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contact.number,
                color = ScamColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isTrusted) {
            IconButton(
                onClick = onAction,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Remove from trusted",
                    tint = ScamColors.RedDanger
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ScamColors.MonoAccent)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = ScamColors.OnMonoAccent, modifier = Modifier.size(15.dp))
                    Text(
                        text = AppUiLang.t("Add", "जोड़ें"),
                        color = ScamColors.OnMonoAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

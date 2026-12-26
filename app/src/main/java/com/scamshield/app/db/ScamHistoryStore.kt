package com.scamshield.app.db

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.scamshield.app.service.ai.ScamRiskLevel

@Serializable
data class ScamCallHistoryItem(
    val id: Long,
    val number: String,
    val timeMillis: Long,
    val risk: ScamRiskLevel,
    val reason: String,
)

/**
 * Stores ONLY number, time, risk, and short reason locally on the phone.
 * Never stores audio or transcripts.
 */
object ScamHistoryStore {
    private const val PREF_NAME = "scam_shield_history"
    private const val KEY_ITEMS = "items_json"
    private const val MAX_ITEMS = 100

    private val json = Json { ignoreUnknownKeys = true }

    fun list(ctx: Context): List<ScamCallHistoryItem> {
        val raw = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<ScamCallHistoryItem>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(ctx: Context, number: String, risk: ScamRiskLevel, reason: String) {
        val cleanNumber = number.ifBlank { "Unknown" }
        val cleanReason = reason.trim().take(120)
        val item = ScamCallHistoryItem(
            id = System.currentTimeMillis(),
            number = cleanNumber,
            timeMillis = System.currentTimeMillis(),
            risk = risk,
            reason = cleanReason,
        )
        val updated = (listOf(item) + list(ctx)).take(MAX_ITEMS)
        save(ctx, updated)
    }

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            remove(KEY_ITEMS)
        }
    }

    private fun save(ctx: Context, items: List<ScamCallHistoryItem>) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_ITEMS, json.encodeToString(items))
        }
    }
}

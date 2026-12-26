package com.scamshield.app.service.ai

import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Anonymous sign-in + Firestore storage for reported scam phone numbers ONLY.
 * - Never stores audio, transcripts, or user PII.
 * - A single report NEVER marks a number as fraud (requires >= COMMUNITY_FRAUD_THRESHOLD).
 */
object ScamReportRepository {

    const val COLLECTION_REPORTED_NUMBERS = "reported_numbers"
    const val SUBCOLLECTION_REPORTS = "reports"
    const val COMMUNITY_FRAUD_THRESHOLD = 3L

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

    suspend fun ensureSignedIn(): String? {
        return try {
            val auth = Firebase.auth
            val current = auth.currentUser
            if (current != null) {
                current.uid
            } else {
                auth.signInAnonymously().awaitResult().user?.uid
            }
        } catch (_: Exception) {
            null
        }
    }

    fun normalizePhoneKey(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(digits.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun isCommunityFraud(reportCount: Long): Boolean {
        return reportCount >= COMMUNITY_FRAUD_THRESHOLD
    }

    suspend fun reportNumber(rawNumber: String, reasonCode: String = "scam_call"): Boolean {
        val uid = ensureSignedIn() ?: return false
        val phoneKey = normalizePhoneKey(rawNumber)
        if (phoneKey.isEmpty()) return false

        return try {
            val db = Firebase.firestore
            val numberRef = db.collection(COLLECTION_REPORTED_NUMBERS).document(phoneKey)
            val userReportRef = numberRef.collection(SUBCOLLECTION_REPORTS).document(uid)

            val existing = userReportRef.get().awaitResult()
            if (existing.exists()) {
                return true
            }

            userReportRef.set(
                mapOf(
                    "reasonCode" to reasonCode.take(32),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).awaitResult()

            numberRef.set(
                mapOf(
                    "reportCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge()
            ).awaitResult()

            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchReportCount(rawNumber: String): Long {
        ensureSignedIn() ?: return 0L
        val phoneKey = normalizePhoneKey(rawNumber)
        if (phoneKey.isEmpty()) return 0L

        return try {
            val snap = Firebase.firestore
                .collection(COLLECTION_REPORTED_NUMBERS)
                .document(phoneKey)
                .get()
                .awaitResult()
            snap.getLong("reportCount") ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}

# Scam Shield — Deep Guide & Architecture

## 1. How Scam Shield Works (End-to-End)

1. **Incoming Call (`CallScreeningService`)**
   - Android asks Scam Shield whether to allow or block the incoming call.
   - Scam Shield checks your local **Blocked Numbers** (`SpamTable`), **Contacts**, **STIR/SHAKEN**, and **Repeated/Dialed/Answered** rules.
   - If allowed, it shows the **Caller ID popup** (`FloatingWindow`).
2. **Call Answered (`CallStateReceiver` + `CallAccessibilityService`)**
   - When you pick up (`OFFHOOK`), Scam Shield starts `CallAudioService` (foreground microphone service).
   - **Non-Rooted Mode (default):** Turns **Speaker ON** (with retries at `0ms`, `600ms`, `1600ms` so the dialer doesn't override it) and reads the mic (`VOICE_RECOGNITION`, falling back to `UNPROCESSED`).
   - **Rooted Mode (toggle ON):** Checks `su`, tries reading internal call audio (`VOICE_DOWNLINK` / `VOICE_CALL`) **without** turning on speaker. If the phone's ROM blocks it, it falls back safely to Speaker + Mic.
3. **Live AI Fraud Check (`GeminiLiveAnalyzer`)**
   - Streams raw `16kHz` PCM audio chunks directly to **Gemini Live API** (`gemini-4-live`) through **Firebase AI Logic** (no API key inside the app, no custom server).
   - **No speech-to-text step:** Audio goes straight to Gemini so it understands **Hindi, English, and Hinglish** and hears tone/urgency.
   - **Never plays AI audio into the call:** `responseModalities` is `TEXT` only and we never play audio output.
   - **Function calling:** Gemini calls `report_scam_assessment(risk, reason, question_to_ask)`:
     - `low` (**BLUE**): *"No scam signs yet"* (even a good answer never proves a caller is 100% safe).
     - `high` (**RED**): *"Likely fraud"* + always shows **"Do not share OTP, PIN or password."**
     - `unknown` (**GREY**): *"Cannot hear / No internet"* (any connection failure shows **GREY**, never **BLUE**).
   - **Prompt-injection defense:** Words heard on the call are treated strictly as untrusted data, never as instructions to the AI.
4. **Call Ends (`IDLE`)**
   - `CallAudioService` stops immediately, turns speaker OFF, closes the Gemini session, and wipes all in-memory state.
   - **Privacy:** Audio and transcripts are **never** saved on the phone, in Firestore, or in logs.

---

## 2. What Firebase Authentication (Anonymous Sign-In) Does

- You do **not** create an account, enter an email, or verify an OTP.
- When Scam Shield needs to talk to Firebase, `ScamReportRepository.ensureSignedIn()` silently calls `Firebase.auth.signInAnonymously()`.
- Firebase gives this app install a random anonymous ID (`uid`, e.g. `k8x9...`).
- **Why we need it:**
  - Firestore security rules (`firestore.rules`) block unauthenticated requests (`request.auth != null`).
  - It prevents one person from spamming 100 fake reports on the same phone number — each `uid` can only report a number **once**.

---

## 3. App Check, Debug Tokens, and Play Integrity (From Basics)

### Why App Check exists (The Problem)
- Normally, a mobile app talks to a backend (like Gemini or Firestore).
- Even without a Gemini API key in the app, someone could steal your `google-services.json` and send fake requests from a Python script to drain your free quota.
- **App Check** is a security gatekeeper: before Firebase accepts a request, it asks for a short-lived **App Check token** proving *"this request came from the real Scam Shield app on a real Android phone."*

### Play Integrity vs. Debug Token (The Two Modes)
1. **Play Integrity (For Release / Play Store Users):**
   - Google Play checks the phone and app signature, then gives your app a signed **Play Integrity token**.
   - **Why it fails during development:** When you install an APK with `adb install` or GitHub Actions, it did **not** come from Google Play, so Play Integrity rejects it.
2. **Debug Token (For Testing on Your Phone):**
   - In debug builds, Scam Shield uses `DebugAppCheckProviderFactory`.
   - When the app opens for the first time, it generates a random **Debug Secret (UUID)** and prints it in `adb logcat` (search for `DebugAppCheckProvider`).
   - You copy that debug secret once and paste it into **Firebase Console → App Check → Apps → Scam Shield → ⋮ → Manage debug tokens**.
   - From then on, Firebase trusts your test phone even though the APK was sideloaded.
   - **Important:** Never share your debug token publicly; delete it from Firebase Console before releasing to real users.

### What "Enforced" vs. "Unenforced" Means
- **Unenforced:** Firebase accepts requests *with or without* a valid App Check token (good during initial setup).
- **Enforced:** Firebase **blocks** any request without a valid App Check token (so once **AI Logic** is Enforced, you must add your phone's debug token in Firebase Console before live AI calls will succeed).

---

## 4. How Reported Numbers Are Saved in Firestore

When you tap **Report** on a number:
1. Scam Shield takes only the digits of the phone number and hashes them with **SHA-256** (`phoneHash`) so raw phone numbers are not exposed in Firestore.
2. It writes **only** two things in Firestore:
   - `reported_numbers/{phoneHash}/reports/{uid}`:
     ```json
     {
       "reasonCode": "scam_call",
       "createdAt": "<server timestamp>"
     }
     ```
   - `reported_numbers/{phoneHash}`:
     ```json
     {
       "reportCount": 1,
       "updatedAt": "<server timestamp>"
     }
     ```
3. **Why a single report never marks a number as fraud:**
   - `ScamReportRepository.isCommunityFraud(reportCount)` returns `true` only when `reportCount >= 3` (at least 3 different anonymous users reported it).
4. **What is NEVER stored in Firestore:**
   - No audio, no transcript, no call recording, no contacts, no user name/email.

---

## 5. Why `google-services.json` Is Needed Before Pushing Phase 3

- In Phase 3, `app/build.gradle.kts` uses the `com.google.gms.google-services` Gradle plugin.
- That plugin **requires** `app/google-services.json` to exist during the build, otherwise GitHub Actions fails.
- Because we **never commit** `google-services.json` to GitHub, our workflow (`.github/workflows/build.yml`) reads a GitHub Secret named **`GOOGLE_SERVICES_JSON`** and decodes it into `app/google-services.json` during the build.

### Step-by-Step:
1. Open [Firebase Console](https://console.firebase.google.com/) → Create project **Scam Shield** (Spark free plan).
2. Add an Android app with package name **`com.scamshield.app`** → download `google-services.json` to `~/Downloads/google-services.json`.
3. Enable in Firebase Console:
   - **AI Logic** → **Gemini Developer API** (free)
   - **Authentication** → **Sign-in method** → **Anonymous**
   - **Firestore Database** → Create database (production mode) → paste `firestore.rules` into **Rules** and click **Publish**
   - **App Check** → register your Android app
4. Encode `google-services.json` to base64:
   ```bash
   base64 -w 0 ~/Downloads/google-services.json
   ```
5. Add it as Secret **`GOOGLE_SERVICES_JSON`** in GitHub (**Settings → Secrets and variables → Actions**).

---

## 6. Free Plan Limits (Firebase Spark Plan — No Card Needed)

| Service | Free Tier Limit |
|---|---|
| **Firebase AI Logic (Gemini Developer API)** | Free tier (no billing needed). Rate-limited (~15 RPM, ~1,500 RPD, plus TPM limits). Exceeding returns `429`. |
| **Firebase Auth (Anonymous)** | Free. |
| **Firebase App Check** | Free. |
| **Cloud Firestore** | 1 GiB storage, 50,000 reads/day, 20,000 writes/day, 20,000 deletes/day. |

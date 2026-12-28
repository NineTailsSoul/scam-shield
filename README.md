<p align="center">
  <img src="app/src/main/res/drawable-nodpi/scam_logo_dark.png" width="128" alt="Scam Shield Logo" />
</p>

<h1 align="center">Scam Shield</h1>

<p align="center">
  Real-time AI phone call fraud protection for Android (Hindi, English &amp; Hinglish).
</p>

---

## How It Works
1. **Incoming Call:** Identifies spam/blocked numbers using built-in call screening and Caller ID.
2. **Active Call Protection:** Starts live call listening automatically on pickup (or asks via floating overlay). Enables speakerphone unless **Root Mode** is active.
3. **Live AI Fraud Check:** Streams call audio in real time via **Firebase AI Logic (Gemini Live API)** without saving any audio or transcripts.
4. **Clear Color Alerts & Verification:**
   - **Normal / Safe (`No scam signs yet`):** No scam pattern detected yet.
   - **Orange (`Delivery / Service`):** Caller sounds like a parcel, food, cab, or service agent.
   - **Red (`Likely fraud`):** Detects OTP, PIN, KYC threat, digital arrest, lottery, or UPI collect scams — locks Red for the rest of the call and always displays **"Do not share OTP, PIN or password."**
   - **Grey (`Cannot hear / No internet`):** Audio cannot be heard or AI cannot be reached.
5. **Ask Them This:** Suggests one verification question to test the caller without proving they are safe.
6. **Manual Control Only:** Large **Cut Call** button (never hangs up on its own) and **Stop AI** to pause listening mid-call.
7. **After the Call:** One-tap **Report** (hashed phone number via Firestore, requiring 3+ community reports) and local **Block**.

---

## Key Features
- **Hindi, English & Hinglish AI:** Switch AI response language anytime mid-call (`EN` / `हिं` / `Mix`) or switch app UI to Hindi.
- **Trusted Contacts:** Choose saved contacts (with photo, name, and number) whose calls stay clean with just a movable side **`AI`** button you can tap mid-call if suspicious.
- **Theme Adaptive UI:** Supports **System (Automatic)**, **Light (Warm Paper)**, and **Dark (Monochrome)** themes, plus adaptive launcher and in-app logos.
- **Cyber Help:** One-tap **1930** National Cybercrime Helpline dialer and direct link to `cybercrime.gov.in`.
- **Root Mode (Optional):** Attempts internal call capture (`VOICE_DOWNLINK` / `VOICE_CALL`) without speakerphone when root (`su`) is granted, falling back cleanly if blocked by ROM.

---

## Privacy Guarantees
- Call audio and transcripts are **never saved** on your phone, in Firebase, or in logs.
- AI audio output is **never played** into the call.
- Reported numbers are **SHA-256 hashed** before saving to Firestore, protected by Anonymous Auth and Firebase App Check.

---

## Permissions Used
| Permission | Purpose |
|---|---|
| `READ_PHONE_STATE` / `READ_CALL_LOG` | Detect call ringing, pickup, hang-up, and caller number |
| `ANSWER_PHONE_CALLS` / Call Screening | Screen incoming spam calls and power the manual **Cut Call** button |
| `RECORD_AUDIO` | Listen during protected calls only (never saved) |
| `MODIFY_AUDIO_SETTINGS` | Turn speakerphone on/off for non-root call listening |
| `SYSTEM_ALERT_WINDOW` | Show the movable floating Scam Shield popup and mid-call **`AI`** pill |
| `READ_CONTACTS` | Show contact names and pick **Trusted Contacts** with photos |
| `INTERNET` | Connect to Firebase AI Logic, App Check, Anonymous Auth, and Firestore |

---

## Credits & License
- **Created by:** Aryan ([@NineTailsSoul](https://github.com/NineTailsSoul))
- **Core Base:** Built on [SpamBlocker](https://github.com/aj3423/SpamBlocker) (`Copyright (c) 2024 aj3423`)
- **License:** [MIT License](LICENSE)

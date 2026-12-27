# JACK — Native Android Autonomous Phone Agent (Phase 1)

This is the native Android Kotlin + Jetpack Compose project for **JACK (Just An Advanced Cognitive Knowledge-assistant)** targeting modern Android (**Android 15 / API 35** and **Android 16 / API 36**, Samsung One UI first).

## Important Honesty Notice
This source project was scaffolded inside a **Node.js web-applet environment** that does **not** include JDK 17, Gradle, Kotlin, Android SDK, or `adb`.
- **Not yet compiled into an APK.**
- **Not yet tested on a real Samsung smartphone.**
- **No Supabase project was created or modified.**

## Build & Install on Your Samsung Phone (Windows / macOS / Linux)
1. Install **Android Studio** (Meerkat or newer) with **JDK 17** and **Android SDK Platform 36**.
2. Open this `android/` folder in Android Studio.
3. Let Gradle sync (`gradle/libs.versions.toml`).
4. Set `DEFAULT_BACKEND_URL` in `app/build.gradle.kts` (or configure it inside the app's **Setup** screen) to your deployed JACK HTTPS backend.
   - **Never put `GEMINI_API_KEY` inside the Android APK.**
5. On your Samsung smartphone:
   - Enable **Developer options** → **USB debugging**.
   - Connect via USB (or Wireless debugging) and click **Run** in Android Studio.
6. After launching JACK:
   - Open **Setup → Open Accessibility Settings** → **Installed apps → JACK Phone Control Engine → Turn On**.
   - Grant **Microphone** and **Notifications** permissions.
   - Set **Battery → Unrestricted** so Samsung One UI does not kill active tasks.

## Real Device Verification Checklist (Pending)
- [ ] Gradle sync & debug APK build succeed in Android Studio
- [ ] Accessibility Service binds on Samsung Android 15/16
- [ ] `captureScreenSnapshot()` reads visible non-protected UI nodes
- [ ] Protected window blocking triggers on banking, wallet, M-Pesa, password, and CAPTCHA screens
- [ ] Level 2 approval gate blocks tap/type actions until approved
- [ ] Foreground Service notification Stop button cancels execution immediately
- [ ] English & Kiswahili foreground speech recognition work on device
- [ ] HTTPS backend `/api/agent/decide` round-trip succeeds from phone

# Yasmin Voice Assistant

A native Android WebView app with an HTML/CSS/JavaScript interface, Android speech recognition and text-to-speech, a limited app-launch bridge, and Gemini text responses.

## Requirements
- Android Studio (recent stable release)
- JDK 17
- Android SDK 35
- A Gemini API key created in Google AI Studio

## Open and build
1. Extract this ZIP.
2. In Android Studio choose **Open** and select the `YasminVoiceAssistant` folder.
3. Let Gradle sync finish. Use JDK 17 if Android Studio asks.
4. Connect an Android phone with USB debugging enabled, or use an emulator.
5. Press **Run**. To create an APK, choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## First launch
1. Tap the gear icon and paste your Gemini API key.
2. Save it. The key is stored in this app's private SharedPreferences on the device.
3. Tap the microphone and grant microphone permission.
4. Try: "Explain photosynthesis" or "open YouTube".

## Supported app commands
`open YouTube`, `open Chrome`, `open WhatsApp`, `open Camera`, `open Settings`, `open Maps`, `open Gmail`, `open Play Store`, `open Calculator`.

The target app must be installed. Android package names vary by device; edit the allowlist in `MainActivity.kt` if needed.

## Security notes
- Internet permission is declared in `AndroidManifest.xml`.
- Microphone permission is requested at runtime only when the mic is tapped.
- The app-launch bridge uses a fixed allowlist, not arbitrary package names or shell commands.
- The API key is not embedded in source code or the APK. Device-private preferences are not equivalent to hardware-backed secret storage. For a public release, route Gemini requests through your own authenticated backend and apply API-key restrictions/quotas.
- Requests are sent to Google's Gemini API. Avoid sending passwords, payment details, or other sensitive information.
- WebView JavaScript is enabled because the local UI requires it. The app loads only its bundled local HTML page; do not add untrusted remote pages to this WebView.

## Notes
- This is a complete starter project, not a signed release APK. Build it in Android Studio to produce the APK for your device.
- Speech recognition availability and language support depend on the Android device's speech service.
- The current REST implementation uses `gemini-2.5-flash` and `generateContent`; update the model ID if your account's available model list changes.

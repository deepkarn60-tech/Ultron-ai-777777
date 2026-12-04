# ULTRON AI — GitHub APK project

This is the original Ultron AI Android project, not a Reel-analysis app. The existing app code and feature set have been preserved. The supplied red/black helmet artwork is applied as the in-app background/brand image and Android launcher icon.

## Existing features in the source
- AI chat with Gemini or Claude API configuration
- Hindi, Hinglish and English voice input/output
- Optional “Hey Ultron” wake phrase while the app is open
- App launching and message/call actions by contact name (as supported by Android intents)
- On-device memory and contacts
- Live weather using location permission
- Optional PIN lock, auto-lock and encrypted API key storage
- Voice style/language settings

## Build on GitHub
1. Create a new GitHub repository.
2. Upload the contents of this folder to the repository root (do not upload the outer folder itself).
3. Open the **Actions** tab and run **Build Ultron AI APK**, or push to `main`.
4. Open the completed workflow run and download the `ULTRON-AI-APK` artifact.

The APK is a debug build. Configure your own AI provider API key in the app's Settings → AI Engine. Voice recognition availability depends on Android's installed speech recognition service. The “Hey Ultron” feature works only while the app is open; it is not an always-on background listener.

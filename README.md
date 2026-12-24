# Magnet

Magnet is a native Android AI chat client with a Material 3-inspired interface, Liquid Glass composer dock, and bring-your-own-key (BYOK) API configuration.

## Highlights

- Jetpack Compose UI with rounded tonal surfaces, an adaptive-feeling chat layout, navigation drawer, model selector, and connection sheet.
- Liquid Glass composer treatment using [QWEA0/Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android).
- OpenAI-compatible Chat Completions endpoint.
- Custom API base URL, model name, and API key.
- API key encrypted locally with Android Keystore (AES-GCM).
- Conversation history stored locally.

## Build

Requires JDK 17 and Android SDK Platform 35.

```bash
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

Pushes to `main` and manual workflow dispatch build the debug APK, upload it as an artifact, and publish it to the GitHub Releases tab.

## Configure

Open Magnet, tap the settings icon, then enter your API key, base URL, and model. Defaults are `https://api.openai.com/v1` and `gpt-4o-mini`. Other providers must expose an OpenAI-compatible `/chat/completions` endpoint.

## Privacy

The API key is encrypted using Android Keystore. Chat messages are stored in app-private local preferences. Prompts and keys are sent directly to the endpoint you configure. Provider privacy policies and charges are separate from Magnet.

## License

Magnet source code: MIT. The Liquid Glass library is a separately maintained dependency; consult its upstream license.

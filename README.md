# Magnet

Magnet is a native Android AI chat client built with Jetpack Compose. Version 0.3.0 refreshes the visual system with a restrained charcoal-and-teal palette, calmer typography, expressive rounded surfaces, and a Liquid Glass composer.

## Features currently implemented

- Bring-your-own-key connection to an OpenAI-compatible `/chat/completions` endpoint.
- Configurable API base URL and model ID.
- Optional custom system prompt, saved locally and included with each chat request.
- API key encrypted on-device using Android Keystore (AES-GCM).
- Local conversation persistence.
- Model picker and quick-start prompts.
- Dark, high-contrast UI with a restrained teal accent and rounded tonal surfaces.
- GitHub Actions debug APK build and GitHub Release publishing.

## Design research

The UI takes broad inspiration from RikkaHub's Material 3 Expressive layout, Claude's readable low-noise conversation presentation, and Perplexity's restrained charcoal/teal research aesthetic. It does not copy their logos or claim feature parity.

## Build

Requires JDK 17 and Android SDK Platform 35.

```bash
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Configure

Open Magnet's settings and enter:
- API key
- API base URL (default: `https://api.openai.com/v1`)
- Model ID (default: `gpt-4o-mini`)
- Optional system prompt

Requests are sent to the endpoint you configure. The endpoint must expose an OpenAI-compatible Chat Completions API.

## Planned / not yet implemented

RikkaHub is a much larger project. Features such as full multi-provider model discovery, Markdown/code/LaTeX/Mermaid rendering, file and image attachments, web search, voice, MCP and Skills, agent/workspace execution, media generation, QR import/export, and multi-conversation management are not implemented in this build. They should be added as separate tested modules rather than represented as working when they are not.

## Privacy

The API key is encrypted using Android Keystore. Chat history and settings are stored in app-private local preferences. Prompts and the API key are sent to the endpoint you configure. Provider privacy policies and charges are separate from Magnet.

## License

Magnet source code: MIT. The Liquid Glass library is a separately maintained dependency; consult its upstream license.

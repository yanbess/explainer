# Explainer

An Android app for language learners. You type or dictate a word or phrase, and the app explains it in your own language:

- translation and meaning;
- how people actually say it in real life;
- examples;
- every word in its different tenses and forms, with examples too;
- pronunciation: IPA plus a reading in your alphabet, and text-to-speech.

Below the explanation there is an AI chat for follow-up questions.

## Features

- **Interface language.** English, Russian, Ukrainian, Spanish, German, French, Portuguese or Italian. Explanations and chat replies are written in this language too.
- **18 languages to learn:**
  - Western European: English, Spanish, French, German, Italian, Portuguese, Dutch, Swedish.
  - Central and Eastern European: Russian, Ukrainian, Polish, Greek.
  - Other: Turkish, Chinese, Japanese, Korean, Arabic, Hindi.

  The default language is chosen once and can be switched any time in the top bar.
- **Automatic language detection.**
  - A phrase in your own language is translated into the selected language, and then the translation is explained.
  - A phrase in a learnable language is explained as is.
  - Detection, spelling correction and the explanation all come from a single request.
- **Spelling correction.** Missing accents, special letters and punctuation are fixed, and the app shows what was corrected.
- **Voice input** in both fields. The top field listens in the language you learn, and the chat listens in your interface language.
- **History.** All requests and their chats are kept on the device only.
- **Floating window.** One button turns the app into a window over other apps. You can resize it by dragging its top edge, and the app underneath (for example, YouTube) keeps working. It can hide to a small arrow at the right screen edge (tap the arrow to bring it back, drag it to move it). Close it with ✕, or switch back to full screen. The keyboard covers the window instead of pushing it up, and the chat field stays right above the keyboard.
- **Quick Settings tile and text selection.** The «Explainer» tile opens the floating window. The «Explain» item in the text selection menu of any app sends the selected text to it.
- **First-launch wizard** in three steps: interface language, language to learn, AI provider. Everything can be changed later in Settings.

## AI providers

You bring your own API key:

| Provider | Default model | Notes |
|---|---|---|
| OpenAI | `gpt-4o-mini` | Structured output with a strict JSON schema |
| Anthropic (Claude) | `claude-opus-5-5` | Official Anthropic Java SDK, structured output, server-side refusal fallback |
| Google Gemini | `gemini-2.5-flash` | OpenAI-compatible endpoint |
| DeepSeek | `deepseek-chat` | JSON mode, the schema goes into the prompt |

Any other model name of the chosen provider can be typed in Settings.

## API keys

The repository contains no keys. Each key is entered in the app and stored only on the device, encrypted with EncryptedSharedPreferences and the Android Keystore. A key is sent only to its own provider's API host.

## Building

You need the Android SDK. Its path goes into `local.properties` (`sdk.dir=...`), which is not committed. You also need JDK 17 or newer.

```
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

The release build is signed with the debug key. That is enough to install it, but Google Play needs your own key.

## Code structure

- `data/`
  - `Languages.kt`: languages.
  - `AiClient.kt`: AI providers and the client.
  - `Prompts.kt`: prompts and JSON schemas.
  - Also: history, settings, text-to-speech.
- `i18n/`: interface texts in every interface language.
- `ui/`: Jetpack Compose screens (main, history, settings, first-launch wizard) and the dark theme.
- `overlay/`: the floating window (service, overlay panel, Quick Settings tile, permission flow).
- `voice/`: speech recognition and the microphone permission.
- `PanelActivity`: handles «Explain» from the text selection menu.

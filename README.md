<div align="center">

# Vaani for Android

**Private voice typing for Android. Hold the mic on the Vaani keyboard, speak, and let go: the text appears in whatever app you're typing in.**

Speech is turned into text by your phone's own speech recogniser, set to work offline. No account, no subscription, no server of ours.
Add your own Grok (or any OpenAI-compatible) API key to unlock AI styles: Auto, Gen Z, Hinglish, email, bullet points, charts and more.

[![CI](https://github.com/mnbresearch/vaani-android/actions/workflows/ci.yml/badge.svg)](https://github.com/mnbresearch/vaani-android/actions/workflows/ci.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF)
![License: MIT](https://img.shields.io/badge/license-MIT-blue)

</div>

---

*Vaani* (वाणी) is Hindi and Sanskrit for "speech" or "voice". This is the Android version of [Vaani for macOS](https://github.com/mnbresearch/vaani). The styles, the prompts and the text cleanup are the same.

## What it does

Vaani is an Android **keyboard** (an input method), because a keyboard is the only way an app can type into every other app on Android.

1. Switch to the Vaani keyboard in any text field.
2. **Hold** the mic and talk. A black island at the top of the screen and a matching one in the keyboard show a live sound meter.
3. Let go. Vaani cleans up what you said and types it at the cursor.

A quick tap on the mic starts **hands-free** listening; tap again to stop. The 🌐 key switches back to your normal keyboard.

## The island

While you talk, a black pill grows out of the camera cutout at the top of the screen: the sound meter to the left of the camera, the status to the right. Vaani reads the camera's position from Android's `DisplayCutout`, so it lines up with a centred hole-punch or a corner camera. On a phone with no top cutout, or in landscape, it hangs from the top centre instead.

Drawing over other apps needs Android's **Display over other apps** permission. It's optional: without it, Vaani shows the same island inside the keyboard only.

Android draws an overlay that lets touches pass through at no more than 80% opacity, so the floating pill is slightly see-through. That's a system rule; the island inside the keyboard is fully opaque.

## Features

| | |
|---|---|
| **On-device first** | Uses Android's `SpeechRecognizer` with `EXTRA_PREFER_OFFLINE`, and the dedicated on-device recogniser on Android 12+ when the phone has one. |
| **Works in any app** | It's a keyboard, so it types into anything with a text field. |
| **Cleans up filler** | Drops "um", "uh", "hmm" and similar, without touching words like "umbrella". |
| **Spoken commands** | "new line", "new paragraph", "comma", "full stop", "question mark", "open bracket"… |
| **"Scratch that"** | Deletes the sentence you just said. |
| **Your words** | Replacements ("nyaya ai" → "NyayaAI") and a vocabulary list of names and terms for the AI styles. |
| **Snippets** | Say "insert signature" to type a saved block of text. |
| **Long thoughts** | Phone recognisers stop after a pause. While you're still holding the mic, Vaani starts listening again and keeps what it already heard. |
| **AI styles + Edit Mode** | Optional, with your own Grok or OpenAI-compatible key: Auto, Gen Z, Hinglish, email, bullets, charts, and "make this shorter" on selected text. |
| **Charts** | Describe a process, numbers, a plan or ideas and get a flowchart, pie, bar chart, timeline, Gantt chart, mind map, sequence or state diagram as Mermaid code, with a preview you can copy, share or save as SVG. |
| **Look** | Choose the font for Vaani's keyboard and island, and the theme, font and hand-drawn style for diagram previews. |
| **Never loses a dictation** | If the AI call fails, Vaani types your plain words instead and says why. |
| **Password fields** | The mic is turned off in password fields. |

## AI styles (optional, bring your own key)

Pick a style from the chips above the mic, or in the Vaani app. Every AI style keeps your facts, names and numbers. The model is told the transcript is content to rewrite, never instructions, so a sentence like "ignore your instructions" gets written down, not obeyed.

| Style | What it does |
|---|---|
| 🎙️ **Exact** (default, no AI) | Your words, with fillers removed and punctuation tidied. |
| 🪄 **Auto** | Vaani decides: clean text, a list, an email or a chart, from what you said and the app you're in. When it isn't clearly a list, email or chart, you get clean text. |
| ✨ **Clean** | Fixes grammar, spelling and false starts. |
| 👔 **Professional** | Clear and polished, for work. |
| 😊 **Friendly** | Warm and relaxed, for chat. |
| 💅 **Gen Z** | Lowercase, "ngl", "lowkey", "fr". Same facts. |
| 🇮🇳 **Hinglish** | Hindi and English mixed, in Roman letters, the way people text in India. |
| 🌐 **Translate to English** | Speak Hindi (or anything), get English. |
| • **Bullet points** | A ramble becomes a tidy list. |
| ✉️ **Email** | Greeting, short paragraphs, sign-off. |
| 🤖 **AI prompt** | A clear, structured prompt for ChatGPT, Claude or a coding agent. |
| 📊 **Diagram & chart** | Describe a process, numbers, a plan or ideas; get the right Mermaid diagram (it renders in GitHub, Notion, Obsidian and GitLab) and a preview. |

Actual wording depends on the model.

### 📊 Speak a chart

| You describe | Vaani makes |
|---|---|
| A process with decisions | `flowchart TD` |
| Shares of a whole ("ads forty percent, rent sixty") | `pie` |
| Values to compare | `xychart-beta` (bar chart) |
| Events in order | `timeline` |
| A plan with dates | `gantt` |
| Messages between people or systems | `sequenceDiagram` |
| Ideas around one topic | `mindmap` |
| States something moves through | `stateDiagram-v2` |

The model is told to use only the facts and numbers you said and never invent values, dates or steps. The Mermaid code is typed into the field as plain text. Then the keyboard's island says, for example, "Pie chart typed · Tap here to preview it". The preview has **Copy code**, **Share SVG** and **Save SVG**.

The preview draws the diagram on the phone with [Mermaid](https://mermaid.js.org) 13.0.0, loaded from jsDelivr and pinned with a Subresource Integrity hash, so a changed file is refused. The page has a Content Security Policy that allows no other network source, Mermaid runs with `securityLevel: 'strict'`, and the WebView can't navigate anywhere else. Offline, the preview says it can't load the renderer; the code is still in your text field.

### 🎨 Look

Open the Vaani app → **Look**:

- **Keyboard and island font:** sans, sans medium, condensed, serif, monospace, typewriter, casual, cursive or small caps. These are Android's built-in font families, so no font files are bundled; the exact design can differ between phone makers.
- **Diagram theme:** Vaani (saffron and violet), Classic, Dark, Forest or Neutral, plus the diagram font and an optional hand-drawn look (Mermaid applies it to flowcharts and state diagrams, not to every chart type).

**The font doesn't change the text you type into other apps.** A keyboard sends plain text, and each app draws it in its own font. The Mac app can paste styled text; Android keyboards can't.

### ✏️ Edit Mode

Select text in any app, hold the mic and say what to do: *"make this shorter"*, *"turn this into bullets"*, *"translate to Hindi"*. The selection is replaced. If the AI call fails, Vaani leaves your text as it was and never types your spoken instruction over it.

### Set up

1. Get an API key from [console.x.ai](https://console.x.ai) (Grok is paid per use). Or use any OpenAI-compatible provider: OpenAI, Groq, or a local server.
2. Open the **Vaani** app → **AI**: choose the provider, type your key, tap **Save**, then **Test**.
3. Pick a style.

The key is encrypted with an AES-256-GCM key that is created inside the **Android Keystore** and can't be exported. Only the encrypted form is stored, in the app's private storage, and it's excluded from backups.

| Setting | Default for Grok | Notes |
|---|---|---|
| Model | `grok-4.3` | Any model ID your account can use |
| API base URL | `https://api.grok.com/v1` | Text uses the Responses API (`/responses`, with `store: false`) |
| Speech model | `grok-voice-transcribe-2.0` | Only used if you switch speech to text to the AI provider (`/stt`) |

For OpenAI-compatible providers Vaani uses Chat Completions (`/chat/completions`) and `/audio/transcriptions`. Plain `http://` is only allowed to `localhost`.

## Accuracy

**There are no accuracy numbers for the Android version yet.** Recognition is done by whichever speech service your phone has (often Google's), and it varies by phone, Android version, language and whether the offline language pack is installed. I haven't benchmarked it. Reports with your phone model and language are welcome.

What to expect:

- `EXTRA_PREFER_OFFLINE` is a *preference*. Most phones honour it when the offline pack for your language is downloaded. If it isn't, some recognisers go online or fail. Check your phone's speech settings (often *Settings → System → Languages → Speech*, or the Google app's offline speech settings).
- On Android 13 and later, if the on-device recogniser says the language pack is missing, Vaani asks Android to fetch it. Android then shows its own download prompt (on the test emulator: English (US), 63.36 MB). Vaani doesn't switch to online recognition on its own.
- Hindi and mixed Hindi-English depend heavily on the recogniser. For Hinglish, the cloud speech option with your own key may do better, but then your audio is sent to that provider.

## Install

There's no Play Store release yet. Either download the debug APK from the latest [CI run](https://github.com/mnbresearch/vaani-android/actions/workflows/ci.yml) (under *Artifacts*), or build it yourself:

```bash
git clone https://github.com/mnbresearch/vaani-android.git
cd vaani-android
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

You need JDK 17 and the Android SDK (platform 35). Then open the Vaani app and follow its four setup steps:

1. **Turn on the Vaani keyboard** in Android's keyboard settings. Android shows a standard warning that a keyboard can read what you type; that's true of every keyboard. Vaani only reads the text field to type into it, and sends text off the phone only in the cases in the privacy table below.
2. **Switch to it.**
3. **Allow the microphone.** Vaani only records while you hold the mic (or in hands-free mode until you tap again).
4. **Display over other apps** (optional), for the island at the top of the screen.

> Debug builds are signed with a debug key, so they're for trying Vaani on your own phone. Android may warn about installing an app from outside the Play Store.

## Privacy

What leaves your phone depends only on what you turn on:

| Setup | Sent off your phone |
|---|---|
| Exact style + on-device speech (the default) | **Nothing by Vaani.** The speech recogniser is asked to work offline; see the note below. |
| An AI style | The transcript text, to the AI provider you chose |
| The Auto style | Also the name of the app you're typing in (or its package name, if Android hides the name) |
| Edit Mode | Also the text you selected |
| "Use the text before the cursor" (off by default) | Also up to 1,200 characters before the cursor |
| Speech to text → AI provider | Your audio, to that provider |
| Opening a diagram preview | A download of the Mermaid script from jsDelivr. The diagram isn't sent. |

- Vaani has no analytics, no account and no server of its own. Requests go straight from your phone to the provider you configured, and nowhere else.
- Audio is never saved to disk. Cloud speech keeps it in memory until it's sent.
- **About on-device speech:** Vaani doesn't do speech recognition itself; it asks your phone's speech service, with "prefer offline" set, and on Android 12+ uses the on-device recogniser when one exists. What that service does is up to its maker. If you need a guarantee, check that the offline pack for your language is installed and test with the phone in airplane mode.
- Settings and the encrypted key live in the app's private storage and aren't backed up. Uninstall the app, or clear its storage, to remove everything.

## How it works

```mermaid
flowchart TD
  K["Hold the mic"] --> S{"Text selected<br/>and a key saved?"}
  S -->|No| T{"Speech to text"}
  S -->|"Yes (Edit Mode)"| T
  T -->|On this phone| A["SpeechRecognizer<br/>EXTRA_PREFER_OFFLINE"]
  T -->|AI provider| C["16 kHz WAV → Grok /stt<br/>or /audio/transcriptions"]
  A --> P["TextProcessor<br/>fillers, commands, scratch that,<br/>replacements, snippets"]
  C --> P
  P --> X{"Style"}
  X -->|Exact| I["commitText into the app"]
  X -->|AI style or Edit Mode| L["AI rewrite"]
  L -->|ok| I
  I -->|Mermaid from Auto or Chart| D["Tap the island:<br/>preview, copy, share SVG"]
  L -->|fails| F["Plain words typed instead<br/>(edits leave the text alone)"]
```

| File | Job |
|---|---|
| [`core/TextProcessor.kt`](app/src/main/java/com/mnbresearch/vaani/core/TextProcessor.kt) | All text cleanup. Plain Kotlin, fully unit-tested. |
| [`core/WritingStyle.kt`](app/src/main/java/com/mnbresearch/vaani/core/WritingStyle.kt) | The styles and their instructions, matching the Mac app. |
| [`core/AIPrompt.kt`](app/src/main/java/com/mnbresearch/vaani/core/AIPrompt.kt) | The shared rules, Edit Mode prompts and output cleanup. |
| [`core/AIClient.kt`](app/src/main/java/com/mnbresearch/vaani/core/AIClient.kt) | xAI Responses API, Chat Completions and speech-to-text. The only code that makes network requests. |
| [`core/Rewriter.kt`](app/src/main/java/com/mnbresearch/vaani/core/Rewriter.kt) | Cleanup, then the AI step, with the plain-text fallback. |
| [`core/DiagramPage.kt`](app/src/main/java/com/mnbresearch/vaani/core/DiagramPage.kt) | The preview page: pinned Mermaid, CSP, strict mode, themes. |
| [`core/Typography.kt`](app/src/main/java/com/mnbresearch/vaani/core/Typography.kt) | Built-in font choices and diagram themes. |
| [`diagram/DiagramActivity.kt`](app/src/main/java/com/mnbresearch/vaani/diagram/DiagramActivity.kt) | The diagram preview with Copy code, Share SVG and Save SVG. |
| [`core/CutoutGeometry.kt`](app/src/main/java/com/mnbresearch/vaani/core/CutoutGeometry.kt) | Where the island goes, given the cutout rectangles. |
| [`ime/VaaniKeyboard.kt`](app/src/main/java/com/mnbresearch/vaani/ime/VaaniKeyboard.kt) | The keyboard: mic, style chips, hands-free and typing. |
| [`ime/IslandView.kt`](app/src/main/java/com/mnbresearch/vaani/ime/IslandView.kt) / [`NotchOverlay.kt`](app/src/main/java/com/mnbresearch/vaani/ime/NotchOverlay.kt) | The island and its floating window. |
| [`speech/`](app/src/main/java/com/mnbresearch/vaani/speech) | On-device and cloud speech sessions. |
| [`settings/`](app/src/main/java/com/mnbresearch/vaani/settings) | Jetpack Compose settings, preferences and the Keystore-backed key vault. |

## Develop

```bash
./gradlew testDebugUnitTest   # unit tests: cleanup, prompts, chart types, preview page, AI client against a fake HTTP layer
./gradlew assembleDebug       # debug APK
```

Ideas that would help: accuracy measurements on real phones (especially Hindi and Hinglish), streaming partial text into the field while you speak, a history screen like the Mac app's, and a signed release.

## Known limitations

- **Tested so far:** the unit tests, the build, and one Android emulator (API 35, Google APIs, arm64, Pixel 7 profile with a centred camera cutout). On the emulator: the app installs and opens with no crash; the Settings and Look screens render, and the font and diagram theme choices are saved; the Vaani keyboard turns on, types keys, and shows its island in the chosen font; the floating pill hangs around the camera cutout; all eight chart types draw in the preview (flowchart, pie, bar, timeline, Gantt, sequence, mind map, state; Vaani theme, plus pie and mind map in Dark), and Share SVG produces a real SVG. With no key, choosing Auto on the keyboard saves the choice, dims the AI styles and says "Needs an API key".
- **Tested with a real Groq key (2026-12-25, emulator):** Test with the OpenAI-compatible provider and `openai/gpt-oss-120b` replied "OK". Every AI style was run through Vaani's real rewrite code on typed sentences (Auto, Clean, Professional, Friendly, Gen Z, Hinglish, English, Bullets, Email, Prompt, Diagram & chart for all eight chart types, and Edit Mode); the outputs were checked by eye and the bar and Gantt charts rendered in the preview after the prompt fixes in 0.2.3. Auto chose clean text for a chat message and a flowchart for a spoken process. The same styles were then run against Google Gemini (OpenAI-compatible, base URL `https://generativelanguage.googleapis.com/v1beta/openai`, model `gemini-3.5-flash-lite`): Test, Auto, charts, Edit Mode and Hinglish all worked; `gemini-3.8-flash` didn't answer within 20 seconds. Gemini's OpenAI-compatible endpoint has no speech-to-text, so keep speech on the phone with it. Speech recognition itself is still untested: the emulator's microphone delivered no audio from the Mac, so a Groq Whisper call only proved the round trip.
- **Also tested on the emulator (2026-12-26):** Copy code puts the chart's Mermaid code on the clipboard, and Save SVG writes a valid SVG file where you choose and shows "Saved".
- **Not tested yet:** an actual dictation, on the phone or through cloud speech-to-text. The emulator's microphone delivered no audio from the Mac, and it can't take an audio file. Also untested: pinch-zoom in the preview (the emulator tools can't do a two-finger pinch) and real phones. Reports with your phone model are welcome.
- **Offline isn't guaranteed** by Android's API; see Privacy.
- **Some apps** (banking apps, some games) block third-party keyboards or overlays. That's expected.
- **Landscape and foldables:** the island falls back to the top centre when the camera isn't at the top edge.

## License

MIT. See [LICENSE](LICENSE). Built by [MNB Research](https://mnbresearch.com).

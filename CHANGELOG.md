# Changelog

## 0.2.4 (2026-12-25)

Found by running the styles against Google Gemini through its OpenAI-compatible endpoint.

- Gantt charts: the prompt's example no longer contains a real date. Gemini copied it (2026-01-05) instead of working out the year from today's date; it now gets 2027 for a "January 5th" said in December 2026.
- A request that runs past 20 seconds now says the provider didn't answer in time and suggests a faster model, instead of showing only "timeout". `gemini-3.8-flash` timed out on the Test button; `gemini-3.5-flash-lite` answered in about 5 seconds.

## 0.2.3 (2026-12-25)

Found by running every style against Groq (`openai/gpt-oss-120b`).

- Bar charts: the prompt now shows the exact `xychart-beta` syntax. The model had written `bar ["q1",…] : [40,…]`, which Mermaid can't draw, and later a y-axis starting at 40 that made the smallest bar look empty. The axis now starts at 0.
- Gantt charts: exact syntax with task ids. The model had written `after Wireframes` (a name, not an id), which put later tasks months out.
- Chart requests (Diagram & chart, Auto) include today's date, so "January 5th" gets the right year. No other style sends it.
- Trailing spaces at the ends of lines in AI output are removed (Markdown's two-space line break showed up in bullet lists).

## 0.2.2 (2026-12-25)

Found while testing with a real Groq key.

- Silent recordings are no longer sent for cloud speech-to-text. Whisper-style models invent text for silence (it typed "Thank you."); now the keyboard says "Didn't catch that" instead.
- The default model for OpenAI-compatible providers is now `openai/gpt-oss-120b`. Groq retired the old default, `llama-3.3-70b-versatile`, for free and developer accounts in August 2026, so Test failed with a 404 until you typed a model yourself.

## 0.2.1 (2026-12-23)

Fixes found by running the app on an Android 15 emulator.

- Diagram preview: the page itself was being blocked by the request filter, so every chart showed "Webpage not available". The filter now allows only the pinned Mermaid file and the page's own `data:` URL; everything else is still refused.
- Diagram preview: with the Dark theme the chart's background covered the title and buttons. The preview is now clipped to its own area.
- Island: the status text was drawn at a third of its intended size (a name clash with `TextPaint.density`).
- Keyboard: on Android 15 the bottom row sat under the navigation bar's buttons. It now leaves room for them.
- Floating pill: wider around a camera cutout, so the status isn't cut to a few letters. It's added with a window context of its own type, which Android 12+ expects.
- Set up: step 2 ("Switch to it") now shows as done on Android 14+ when Vaani is the current keyboard.
- Diagram preview: pinch to zoom, for wide charts such as Gantt charts and timelines that get small when fitted to a phone screen.
- Missing offline language pack: on Android 13+ Vaani asks Android to download it and says so, instead of only reporting an error.

## 0.2.0 (2026-12-22)

Brings over Vaani for macOS 0.3.0.

- Auto style: Vaani decides between clean text, a list, an email or a chart from what you said and the app you're in. When unsure, it writes clean text.
- Flowchart is now **Diagram & chart**: flowchart, pie, bar (`xychart-beta`), timeline, Gantt, sequence, mind map and state diagrams. The prompt forbids inventing numbers, dates or steps.
- Diagram preview: tap the keyboard's island after a chart is typed. Mermaid 13.0.0 pinned with an integrity hash, a Content Security Policy, `securityLevel: 'strict'`, and no navigation. Copy code, Share SVG, Save SVG.
- Look screen: font for the keyboard and island (Android's built-in font families), diagram theme (Vaani, Classic, Dark, Forest, Neutral), diagram font and hand-drawn look. The font can't style text inside other apps, and the app says so.
- Block styles (bullets, email, prompt, charts) and multi-line results no longer get a trailing space.
- Settings from 0.1.0 still load: missing or unknown values fall back to defaults, and the chart style keeps its old id.

## 0.1.0 (2026-12-22)

First release.

- Android keyboard: hold the mic to talk, release to type; quick tap for hands-free.
- On-device `SpeechRecognizer` with `EXTRA_PREFER_OFFLINE`; optional cloud speech-to-text with your own key.
- The macOS app's writing styles, prompts and text cleanup; Edit Mode; plain-text fallback when the AI fails.
- API key encrypted with an Android Keystore key.
- Listening island under the camera cutout (optional overlay permission) and inside the keyboard.

# Changelog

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

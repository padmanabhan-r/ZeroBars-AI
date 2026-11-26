<div align="center">

<img src="assets/banner.jpg" width="100%" alt="ZeroBars AI: a triage result saying Access emergency services now, and the offline map of Mount Seymour Trail with the hiker at Brockton Point" />

# ZeroBars AI

**The AI that works at zero bars.**

[![Privacy](https://img.shields.io/badge/Privacy_policy-2D6A4F?style=for-the-badge)](https://zerobars-ai.web.app/privacy)
[![Website](https://img.shields.io/badge/zerobars--ai.web.app-1B4332?style=for-the-badge)](https://zerobars-ai.web.app)
[![Design](https://img.shields.io/badge/Design_system-0F1A14?style=for-the-badge)](DESIGN.md)
[![Devlog](https://img.shields.io/badge/Devlog-46524B?style=for-the-badge)](devlog.md)

![BuildHybridAI](https://img.shields.io/badge/%23BuildHybridAI-2026-2D6A4F?style=flat-square&labelColor=0F1A14)
![Platform](https://img.shields.io/badge/platform-Android-2D6A4F?style=flat-square&labelColor=0F1A14)
![Inference](https://img.shields.io/badge/inference-on--device_first-2D6A4F?style=flat-square&labelColor=0F1A14)
![License](https://img.shields.io/badge/license-Apache--2.0-2D6A4F?style=flat-square&labelColor=0F1A14)

<table align="center">
<tr>
<td align="center" valign="top" width="160"><img src="assets/logos/firebase.svg" width="56" height="56" alt="" /><br /><b>Firebase AI Logic</b><br /><sub>The router. Hybrid inference, App Check, Hosting.</sub></td>
<td align="center" valign="top" width="160"><img src="assets/logos/googlegemini.svg" width="56" height="56" alt="" /><br /><b>Gemini Nano + Gemini</b><br /><sub>The reader. On the phone first, the cloud when it can't.</sub></td>
<td align="center" valign="top" width="160"><img src="assets/logos/jetpackcompose.svg" width="56" height="56" alt="" /><br /><b>Jetpack Compose</b><br /><sub>The app. Kotlin, Material 3, drawn offline map.</sub></td>
</tr>
</table>

![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-0F1A14?style=flat-square)
![AGP](https://img.shields.io/badge/AGP-9.5.1-0F1A14?style=flat-square)
![Firebase BoM](https://img.shields.io/badge/Firebase_BoM-35.2.0-0F1A14?style=flat-square)
![firebase-ai-ondevice](https://img.shields.io/badge/firebase--ai--ondevice-16.0.0--beta08-0F1A14?style=flat-square)
![minSdk](https://img.shields.io/badge/minSdk-26-0F1A14?style=flat-square)

</div>

Something has gone wrong on the trail, and the phone shows no bars. ZeroBars AI walks you through first aid one question at a time, tells you how urgent it is, and drafts an SOS text with your exact coordinates, all on the phone. Anything it was unsure about is asked again online once you are back in range. While you still have signal, it prepares the trip: the trail, an offline map, water, bail-out points and a short brief.

Built for **#BuildHybridAI 2026** (Google and Firebase) with Firebase AI Logic hybrid inference.

**For the judges:** the safety loop is Triage → SOS → Re-check. To see where each answer was made, look at the marker under it ("On this phone" or "Checked online"), or open Log → Developer details for the model, its name and every call's latency. On a phone without an on-device model, answers come from the cloud, and triage and SOS fall back to code (a keyword matcher and a template), because they never leave the phone.

## How it works

1. **Triage, on the phone.** Say what happened in your own words. Gemini Nano reads them and picks one of seven situations (not responding, injured limb, heat, head knock, snake bite, cold and wet, bleeding). From there it is a fixed tree: one question per screen, big answers, an urgency scale read by count and word. Every first-aid step is quoted word for word from the IFRC International First Aid, Resuscitation and Education Guidelines 2025. The model never writes medical instructions, never lowers urgency, and never sends triage online.

| What happened? | One question at a time | What to do now |
|:--:|:--:|:--:|
| <img src="assets/screens/1-home.jpg" width="260" alt="Home: Something wrong out here? Start triage, Draft SOS, Call 911" /> | <img src="assets/screens/2-triage-question.jpg" width="260" alt="Triage question: Is the limb bent, twisted or shortened?" /> | <img src="assets/screens/3-triage-result.jpg" width="260" alt="Triage result: Access emergency services now, with steps from the IFRC guidelines" /> |

2. **SOS, with your exact spot.** One tap drafts a text of at most 160 characters: what happened, how many of you, your condition, and coordinates to five decimals. It is built in code; the on-device model may reword it, but its draft is used only if it keeps the exact coordinates and time. You send it from your own Messages app. The app never asks for SMS permission.

3. **Re-checked when you're back in range.** An answer made on the phone that is unsure or touches safety goes into a queue. When the phone has a network, a WorkManager job asks the cloud and posts "Updated answer for: …". The two answers are shown side by side.

4. **Prepared while you have signal.** Plan a trip by name. The app pulls the trail, peaks and water from OpenStreetMap, an elevation grid and the forecast from Open-Meteo, and draws contour lines on the phone. The cloud model writes only the hazards, gear and a short brief from those facts, and code checks every number and place it names. Sunset, distances and the turn-back time are computed in code.

| SOS | The offline map | Ask |
|:--:|:--:|:--:|
| <img src="assets/screens/4-sos.jpg" width="260" alt="SOS message under 160 characters with coordinates to five decimals" /> | <img src="assets/screens/5-map.jpg" width="260" alt="Offline map of Mount Seymour Trail with contours, the GPS dot at Brockton Point, 2.2 km ahead, 1.8 km back" /> | <img src="assets/screens/6-ask.jpg" width="260" alt="Ask: Water nearby? answered On this phone, with a confidence scale and a queued re-check" /> |

## Where each answer is made

| Feature | Inference mode | Why |
|---|---|---|
| Triage (routing your words to the tree) | `ONLY_ON_DEVICE`, keyword matcher fallback | Injury details never leave the phone. The steps are quoted from the IFRC guidelines, never written by a model. |
| SOS draft | `ONLY_ON_DEVICE`, code template fallback | Exact coordinates leave the phone only in the text you send yourself. |
| Ask (trail questions) | `PREFER_ON_DEVICE` | Works with no signal; falls back to the cloud on phones without Gemini Nano. |
| Photo check ("What's this?") | `PREFER_ON_DEVICE` (one Bitmap) | Plants are never called safe; a bite or wound photo goes to triage. |
| Trip pack brief | `ONLY_IN_CLOUD` | Planning happens online, with longer output. |
| Re-check queue | Cloud only, in WorkManager | Runs in the background, where on-device inference is not allowed. |

```mermaid
flowchart LR
  subgraph Online["Online, before the trip"]
    OSM["OpenStreetMap<br/>trails, peaks, water"] --> Pack
    OM["Open-Meteo<br/>elevation, forecast"] --> Pack
    Cloud["Gemini in the cloud<br/>(Firebase AI Logic)"] -->|hazards, gear, brief<br/>checked in code| Pack["Trip pack<br/>on the phone"]
  end
  subgraph Offline["Offline, on the trail"]
    Pack --> Map["Offline map<br/>distances, sunset, off-trail"]
    Pack --> Ask
    Nano["Gemini Nano<br/>(AICore)"] --> Ask
    Nano --> Triage["Triage<br/>IFRC tree"]
    Triage --> SOS["SOS text<br/>Messages app"]
    Ask -->|unsure or safety| Queue["Re-check queue"]
  end
  Queue -->|signal back| Cloud
```

## Real runs

| Run | Phone | Result |
|---|---|---|
| Measured test set: 20 trail questions, on the phone and online | Galaxy S25 | Pending: runs on 28 Nov 2026 |
| Measured test set: 20 triage openings, on the phone and by keywords | Galaxy S25 | Pending: runs on 28 Nov 2026 |
| The same prompt with no on-device model | OnePlus 11R | Pending: runs on 28 Nov 2026 |
| Triage tree: every path walked | JVM unit tests | All paths end at an outcome in at most six questions; urgency never drops; "Not sure" never leads somewhere safer than "No" |
| Trail facts against published figures | JVM unit tests | Route 4.0 km each way (8.2 km return published); sunset on 28 Nov within 3 minutes of the forecast service's 17:17 |

The test set lives in [`eval/cases.json`](eval/cases.json); it was written before any prompt was tuned on a phone. Debug builds run it from Developer details and export a CSV.

## The tech, part by part

| Part | Built with | What it does |
|---|---|---|
| Model routing | Firebase AI Logic `firebase-ai` 18.2.0 and `firebase-ai-ondevice` 16.0.0-beta08 | One `GenerativeModel` per use; a single on-device lane behind a mutex, 20 s timeout, BUSY backoff; 40 cloud answers per install per day. [`AiRouter.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/ai/AiRouter.kt) |
| On-device model | Gemini Nano through Android AICore (STABLE, PREVIEW switchable) | Ask, triage routing, the SOS rewording, photo check |
| Cloud model | `gemini-3.5-flash-lite` (free tier) | Trip brief, Ask fallback, re-checks |
| App integrity | Firebase App Check: Play Integrity in release, debug provider in debug | Every cloud call carries a token. [`ZeroBarsApp.kt`](app/src/main/java/site/hammerlimbo/zerobars/ZeroBarsApp.kt) |
| Triage | A fixed tree built from the IFRC Guidelines 2025 by [`tools/triage/build_tree.py`](tools/triage/build_tree.py) | 7 situations, 42 nodes; the build fails if any step is not verbatim. [`TriageTree.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/triage/TriageTree.kt) |
| Answer checks | Code | Every number in an answer must be in the prompt; wild food and injuries are always safety questions; promises of help are dropped. [`AskEngine.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/ai/AskEngine.kt) |
| Offline map | Compose Canvas, contours from an elevation grid, OpenStreetMap trails | No tiles to fetch: the whole area is 577 KB. Off-trail is more than 50 m from the route for 20 s. [`TopoMap.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/trail/TopoMap.kt) |
| Trip planning | Nominatim, Overpass API (four mirrors), Open-Meteo, Open Topo Data as the elevation fallback | Trails, peaks, water, elevation and the forecast, saved as files. [`Planner.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/plan/Planner.kt) |
| Sunset | NOAA solar equations | Computed as an instant and shown in the trip's UTC offset from planning time. [`Sun.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/geo/Sun.kt) |
| Re-check queue | WorkManager, `NetworkType.CONNECTED` | [`Recheck.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/recheck/Recheck.kt) |
| Design | Atkinson Hyperlegible Next and Mono, Material 3, Material Symbols | A mountain-bulletin system on white; 56 dp touch targets for gloves. [`DESIGN.md`](DESIGN.md) |
| Privacy page | Firebase Hosting | [zerobars-ai.web.app/privacy](https://zerobars-ai.web.app/privacy) |

Without an on-device model, every feature still works: Ask and photo check go to the cloud, and triage and SOS run on code alone. Coming soon to iOS.

## Run it yourself

Prerequisites: JDK 17 or later (Android Studio's bundled JDK is fine), the Android SDK with platform 37.2, and a Firebase project of your own for the cloud half.

```bash
git clone https://github.com/padmanabhan-r/ZeroBars-AI.git && cd ZeroBars-AI
./gradlew :app:assembleDebug          # builds with no Firebase config: on-device and code paths only
./gradlew :app:testDebugUnitTest      # JVM tests, no model calls
```

For the cloud half, create a Firebase project, enable **Firebase AI Logic** with the Gemini Developer API and **App Check**, register an Android app with package `site.hammerlimbo.zerobars`, and put its `google-services.json` in `app/`. Debug builds use the App Check debug provider: add the debug token the app prints to logcat in the console. `sh phone.sh build` installs the release-speed build on every phone attached by USB and copies that token to the clipboard.

| Variable | For |
|---|---|
| `ZEROBARS_SIGNING` (optional) | Path to the upload key's properties file for signed release builds. Without it, release builds are unsigned. |

## Status and limits

- The offline loop (map, Ask, triage, SOS, the log) works with no network; the cloud half (planning, re-checks, Ask fallback) needs App Check to accept the build.
- Gemini Nano answers are short by design: the on-device output cap is 256 tokens, so answers ask for compact JSON and an answer that does not parse is asked online once when there is signal.
- The map is drawn from a 32 × 32 elevation grid per area, so contours are smooth rather than detailed.
- English only, as the on-device model is validated for English.

## Next steps

- **Measured runs** of the test set on the Galaxy S25 and the OnePlus 11R, with the misses published here.
- **More modes**: Flight, Disaster and Remote Work are on Home as coming soon.
- **iOS**, on the Firebase Apple SDK.

## Repository

| Path | What it is |
|---|---|
| `app/src/main/java/site/hammerlimbo/zerobars/core/` | AI routing, triage, SOS, re-check, geo, trip packs, planning |
| `app/src/main/java/site/hammerlimbo/zerobars/feature/` | Home, Trail mode screens, onboarding, developer details |
| `app/src/main/assets/` | The demo trip pack (Mount Seymour Trail) and the triage tree |
| `app/src/test/` | Unit tests, screen renders, store screenshots |
| `eval/cases.json` | The measured test set |
| `tools/` | Builders for the demo pack and the triage tree |
| `web/public/` | The website and privacy page |
| `DESIGN.md`, `devlog.md` | Design system, build log |

```bash
./gradlew :app:testDebugUnitTest                                   # unit tests and screen renders (app/build/shots)
STORE_SHOTS=1 ./gradlew :app:testDebugUnitTest --tests '*StoreShots*'   # Play screenshots (app/build/store)
```

## License

Apache-2.0. See [LICENSE](LICENSE). Map data © OpenStreetMap contributors. Elevation and weather from Open-Meteo. First-aid steps quoted from the IFRC International First Aid, Resuscitation and Education Guidelines 2025, with acknowledgement.

Guidance only — not a diagnosis. Call emergency services if in doubt.

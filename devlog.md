# Devlog: ZeroBars AI

- **Project:** ZeroBars AI, the AI that works at zero bars
- **Event:** #BuildHybridAI 2026 (Devpost, Google / Firebase)
- **Team:** Padmanabhan (Representative), Sharmila
- **Platforms:** Android (coming soon to iOS)
- **Firebase AI Logic features used:** hybrid inference (on-device Gemini Nano, cloud Gemini fallback), App Check
- **On-device and cloud models:** Gemini Nano through AICore (STABLE by default, PREVIEW switchable); `gemini-3.5-flash-lite` in the cloud. To be confirmed on the phones

## 2026-11-26 — Setup

- Repository and licence (Apache-2.0).
- Firebase project created; Android app `site.hammerlimbo.zerobars` registered; Firebase AI Logic, Gemini API,
  App Check and Play Integrity APIs enabled.
- Decisions: Trail mode is the one mode built for the hackathon; every answer says in plain words where it was
  made ("On this phone" / "Checked online"); iOS is marked coming soon.
- No app code yet. Next: console switches for AI Logic and App Check, then the design direction.

## 2026-11-26/27 — Design direction, then the whole offline loop in code

- **Design:** Direction: every screen reads as a mountain hazard bulletin. White leads
  and green follows (Paddy's call mid-build); amber and red mean urgency only, always with words and a filled-step
  count. Faces: Atkinson Hyperlegible Next and Mono. A finish review found 8 issues (a missing escalation line, an
  SOS line that over-promised, placeholder first-aid wording credited to the IFRC, touch targets under 56 dp,
  amber contrast). `DESIGN.md` is committed.
- **Facts found while building:** British Columbia stays on daylight time from 1 Nov 2026, so sunset on Mount
  Seymour on 28 Nov is 17:17, not 16:19. The pack now stores the UTC offset from planning time, because a phone's
  zone data can be older than the rule. The comp's map script had counted a routing penalty as distance; the real
  route is 4.0 km each way (8.2 km published).
- **App (steps 3 to 9, 11 to 13):** Kotlin and Compose on the pinned toolchain, with manual DI and JSON files (no
  Hilt, Room or KSP).
  - `AiRouter`: one model per use; triage and SOS never leave the phone; a mutex, a 20 s timeout and BUSY backoff;
    40 online answers per install per day.
  - Ask checks every number in an answer against what the model was given.
  - Triage is a fixed tree, 7 situations and 42 nodes, with every step quoted from the IFRC International First Aid,
    Resuscitation and Education Guidelines 2025. The build asserts the quotes are verbatim, and tests walk every
    path.
  - SOS is a template in code; a model draft is used only if it keeps the exact coordinates.
  - The offline map is drawn on the phone from the pack's contours (elevation grid) and OSM trails, in place of
    MapLibre and PMTiles.
  - Photo check never calls a plant safe. The re-check queue runs in WorkManager.
- **Ship (step 14, part of 15):** privacy page live at zerobars-ai.web.app/privacy; signed release bundle 6.8 MB;
  store icon, feature graphic, screenshots rendered from the real screens with Roborazzi, and listing text.
- **Tests:** 51 JVM tests (Robolectric), none calling a model. No phone runs yet: on-device latency, the S25's
  model name and airplane-mode checks are all still open.

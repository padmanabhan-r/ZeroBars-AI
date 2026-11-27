# Devlog: ZeroBars AI

- **Project:** ZeroBars AI, the only AI you'll need when you have zero bars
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

- **Design (step 2):** Direction: every screen reads as a mountain hazard bulletin. White leads
  and green follows (Paddy's call mid-build); amber and red mean urgency only, always with words and a filled-step
  count. Faces: Atkinson Hyperlegible Next and Mono. Eight design issues were fixed before code (a missing escalation line, an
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

## 2026-11-27 (after midnight) — Plan trip, the test set, README

- **Plan trip:** find a place by name (Nominatim), pull its trails, peaks and water (Overpass), build an elevation
  grid and contours on the phone, fetch the forecast and UTC offset (Open-Meteo), and let the cloud model write only
  the hazards, gear and brief, which code checks for invented numbers and names. A live run planned Mount Seymour
  Trail from scratch: 8.4 km return, 460 m, summit 1,449 m. That run found three bugs, all fixed: pieces of one
  trail with different suffixes, gaps in the mapping, and a sunset in UTC when the forecast failed. The public
  Overpass servers and Open-Meteo were both refusing requests at times, so the planner retries across four Overpass
  mirrors and falls back to Open Topo Data for elevation.
- **Measured test set:** 40 held-out cases with pass rules and a runner on the phone (debug builds). No results yet.
- **Also:** onboarding, "Report this answer", store screenshots at Play's sizes, `phone.sh`, the README. CI is
  green on GitHub.
- **Play:** the app's Create form is filled on the HammerLimbo account and waits for Paddy's two declarations.

## 2026-11-27 (morning, IST) — On Google Play; Assistant, Flight, Disaster and Field work

- **Google Play:** the app is created on the HammerLimbo account. 0.1.0, 0.2.0, 0.3.0 and 0.3.1 went to internal
  testing; every App content declaration, the listing (icon, feature graphic, 8 phone and 3 + 3 tablet screenshots)
  and store settings are filled. The first review was sent through closed testing at 10:08 IST, so approval publishes
  nothing; production waits for Paddy.
- **App Check on the Play build:** Play Integrity returned "App attestation failed" (403) while the app has never
  passed a review. With Paddy's OK, App Check for Firebase AI Logic is in monitor mode until the review passes; it
  goes back to enforced then. Developer details now shows App Check's result in words, which is how this was found
  from a phone across the world.
- **Assistant mode** (the default): a chat with memory. Auto answers online with signal and on the phone without;
  the person can fix it to Online or On this phone. The app runs its own tool loop on both paths (on-device function
  calling in the SDK is new, depends on the phone's model and falls back to the cloud, so tools stay offline this way): 20 tools, from a calculator and unit conversion to a cooking timer, the flashlight, sunset and
  the saved trail; online it adds live weather, Wikipedia and web search (Tavily). Answers stream.
- **Flight, Disaster and Field work** on the same engine. Disaster's nine Ready.gov guides are 197 sentences checked
  word for word against the saved pages; the model only opens and summarises them. Field work reads manuals on the
  phone (pdfbox-android) and searches them with BM25 in code, citing pages.
- **The two models hand work to each other:** online answers leave a memo the phone's model picks the chat up from
  if the signal drops; the cloud writes destination packs and manual digests the phone carries; the phone drafts the
  Flight landing queue and the cloud finishes it after landing.
- **From Paddy's phone tests:** starter questions did nothing (an empty list covered them), the logo's bars looked
  full at header size (a fixed outline closed them up), the opening was too fast, and tabs became a side menu. All
  fixed in 0.3.0 and 0.3.1.
- **Tests:** 72 JVM tests, 0 failures; screen renders for every mode. No measured phone runs yet: the S25 run is next.

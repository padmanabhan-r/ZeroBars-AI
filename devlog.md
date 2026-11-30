# Devlog: ZeroBars AI

- **Project:** ZeroBars AI, the only AI you'll need when you have zero bars
- **Event:** #BuildHybridAI 2026 (Devpost, Google / Firebase)
- **Team:** Padmanabhan (lead developer), Sharmila (ideas, suggestions and testing)
- **Platforms:** Android (coming soon to iOS)
- **Demo:** https://www.youtube.com/watch?v=J83_ZLToNhY (2:47)
- **Firebase AI Logic features used:** hybrid inference (`PREFER_ON_DEVICE`, `ONLY_ON_DEVICE`, `ONLY_IN_CLOUD`), on-device
  function calling, `generateObject` with `JsonSchema`, streaming, App Check with Play Integrity (enforced)
- **On-device and cloud models:** Gemini Nano 4 through AICore (`nano-v4-fast` on the Galaxy S25, STABLE option; PREVIEW switchable); `gemini-3.5-flash-lite` in the cloud

## 2026-11-26 — Setup

- Repository and licence (Apache-2.0).
- Firebase project created; Android app `site.hammerlimbo.zerobars` registered; Firebase AI Logic, Gemini API,
  App Check and Play Integrity APIs enabled.
- Decisions: Trail mode is the one mode built for the hackathon; every answer says in plain words where it was
  made ("On this phone" / "Checked online"); iOS is marked coming soon.
- No app code yet. Next: console switches for AI Logic and App Check, then the design direction.

## 2026-11-26/27 — Design direction, then the whole offline loop in code

- **Design:** Direction: every screen reads as a mountain hazard bulletin. White leads
  and green follows; amber and red mean urgency only, always with words and a filled-step count. Faces: Atkinson
  Hyperlegible Next and Mono. Safety wording was settled before code: every outcome keeps its escalation line, the
  SOS never promises help, first-aid text is quoted only from the IFRC, touch targets are at least 56 dp, and amber
  meets contrast. `DESIGN.md` is committed.
- **Facts found while building:** British Columbia stays on daylight time from 1 Nov 2026, so sunset on Mount
  Seymour on 28 Nov is 17:17, not 16:19. The pack now stores the UTC offset from planning time, because a phone's
  zone data can be older than the rule. The map script had counted a routing penalty as distance; the real
  route is 4.0 km each way (8.2 km published).
- **App:** Kotlin and Compose on the pinned toolchain, with manual DI and JSON files (no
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
- **Ship:** privacy page live at zerobars-ai.web.app/privacy; signed release bundle 6.8 MB;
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
- **Play:** the app's Create form is filled on the HammerLimbo account, waiting for the two owner declarations.

## 2026-11-27 (morning, IST) — On Google Play; Assistant, Flight, Disaster and Field work

- **Google Play:** the app is created on the HammerLimbo account. 0.1.0, 0.2.0, 0.3.0 and 0.3.1 went to internal
  testing; every App content declaration, the listing (icon, feature graphic, 8 phone and 3 + 3 tablet screenshots)
  and store settings are filled. The first review was sent through closed testing at 10:08 IST, so approval publishes
  nothing; production comes next.
- **App Check on the Play build:** Play Integrity returned "App attestation failed" (403) while the app has never
  passed a review. App Check for Firebase AI Logic is in monitor mode until the review passes; it
  goes back to enforced then. Developer details now shows App Check's result in words, which is how this was found
  from a phone across the world.
- **Assistant mode** (the default): a chat with memory. Auto answers online with signal and on the phone without;
  the person can fix it to Online or On this phone. The app runs its own tool loop on both paths (on-device function
  calling in the SDK is new and depends on the phone's model, so tools stay offline this way): 20 tools, from a calculator and unit conversion to a cooking timer, the flashlight, sunset and
  the saved trail; online it adds live weather, Wikipedia and web search (Tavily). Answers stream.
- **Flight, Disaster and Field work** on the same engine. Disaster's nine safety guides from Ready.gov are 197 sentences checked
  word for word against the saved pages; the model only opens and summarises them. Field work reads manuals on the
  phone (pdfbox-android) and searches them with BM25 in code, citing pages.
- **The two models hand work to each other:** online answers leave a memo the phone's model picks the chat up from
  if the signal drops; the cloud writes destination packs and manual digests the phone carries; the phone drafts the
  Flight landing queue and the cloud finishes it after landing.
- **From phone tests:** starter questions did nothing (an empty list covered them), the logo's bars looked
  full at header size (a fixed outline closed them up), the opening was too fast, and tabs became a side menu. All
  fixed in 0.3.0 and 0.3.1.
- **Tests:** 72 JVM tests, 0 failures; screen renders for every mode. No measured phone runs yet: the S25 run is next.

## 2026-11-27 (evening) and 2026-11-28 — Live in production; measured on a Galaxy S25

- **Google Play:** the first production release (0.4.3) was approved and the app was live on Google Play by 28 Nov;
  0.4.4 to 0.5.3 followed through internal testing, then production (0.5.1 was live about three hours after it was
  sent).
- **App Check:** every Play install was refused attestation (403) because Firebase did not yet have Play's
  app-signing certificate. Registered on 28 Nov at 12:06 IST; tokens were issued at once, and App Check is enforced
  for Firebase AI Logic. Developer details shows "Passed (Play Integrity)" on the S25.
- **SDK features on the phone:** on-device function calling (new in `firebase-ai-ondevice` 16.0.0-beta08) is used for
  the assistant's 20 tools where the phone's model serves it; on the S25 in airplane mode Gemini Nano 4 chose
  `set_timer` in 0.7 s and `queue_task` in 1.6 s. `generateObject` with a `JsonSchema` serves Ask and triage routing
  where it is available; the S25's `nano-v4-fast` does not serve it yet, so on the phone the same JSON comes as text
  that code checks.
- **Measured test set on the S25** (held out, written before tuning): trail questions 19/20 on the phone (median
  1.2 s), 20/20 online (median 1.6 s); triage openings 20/20 on the phone (median 0.9 s); the keyword fallback 17/20.
  The misses were fixed in 0.5.2 (the keyword matcher and one Trail Ask prompt) and re-run: phone 19/20 and 20/20,
  keyword fallback 20/20, no longer held out. Every answer is in `eval/results/`.
- **Back in range:** a safety answer made on the phone in airplane mode was re-checked online, and the "Updated
  answer" notice arrived about 4 s after signal returned.
- **No on-device model (OnePlus 11R):** online answers and tools, a trip pack for a new trail in under a minute, a
  destination pack and a sea forecast; in airplane mode triage and SOS by the keyword matcher and template, and a
  Flight question waits in the landing queue until landing.
- **Fixes from phone tests:** weather and sun times use where you are; the map no longer acts as if you're on a trail
  far away; on-device answers stream in full; re-checked answers open beside the phone's answer; Ask can be cleared;
  the assistant knows today's date (0.5.3).

## 2026-11-29 — 0.5.4

- The app's own words no longer name models: "Made online" and "Made on this phone" (model names stay in Developer
  details).
- "Trails near me" sends a location rounded to two decimals (about 1 km), like every other online lookup.
- The assistant's food-safety rule covers wild plants, mushrooms, berries, fish and shellfish.
- 0.5.4 (versionCode 28) is live in production on Google Play, 178 countries and regions. Tests: 95 JVM tests, 0 failures.


## 2026-11-29 — 0.5.5: a second held-out test set

- **Held-out set 2** (`eval/heldout2.json`): 55 cases across Assistant, Trail, Flight, Disaster, Field work and
  triage, written from the fixed context each mode's model is given, without sight of the app's prompts, its code or
  the first set, and committed before its first run. Five of the 60 written were dropped before any run, because
  calling a live-data tool (time, location, search) was an equally right answer. Nothing is tuned on it.
- **Runner:** Developer details › Run held-out set 2 runs every case on the phone and online and exports
  `heldout2-….csv` to share. Each chat case reads the same facts on every phone: one moment, one country, the demo
  destination pack, one sea forecast and the sample manual.
- Not measured yet: runs on the Galaxy S25 and the OnePlus 11R are next, published in `eval/results/` with every miss.
- 0.5.5 (versionCode 29) went to Google Play internal testing at 18:59 IST and to production the same evening, live in
  178 countries and regions by 20:01 IST. Tests:
  `./gradlew :app:testDebugUnitTest`, 97 JVM tests, 0 failures (16 skipped by default: store-screenshot renders and
  live-network checks).

## 2026-11-30 — 0.5.6: triage puts the emergency call first

- **Held-out set 2 on the OnePlus 11R** (no on-device model, 0.5.5): online 32/36 (Assistant 10/10, Flight 6/6, Trail
  9/10, Disaster 5/6, Field work 2/4); keyword triage 10/16. A spurting gash beside a twisted ankle, a snake bite on
  the foot, a scald and chest pain down the left arm went to the sprain guide; a forehead knock and heat described
  without the word "hot" matched no guide. `eval/results/oneplus-11r-2026-11-29-heldout2.csv`.
- **0.5.6** (`c553c4f`): chest pain, burns and scalds, seizures, strokes, choking, trouble breathing, allergic
  reactions, poisoning and electric shocks go straight to "Call 112 now." with the call button, then the guides.
  Heavy bleeding opens the bleeding guide first. Code decides both before any model reads the words, on every phone.
  With no on-device model, a keyword tie goes to the more urgent guide, and new words cover heat, forehead knocks and
  bites that leave two holes. On set 2's 16 openings the keyword path now routes 16/16: a check after the fix, so set
  2 is no longer held out for keyword triage.
- Internal testing 09:15 IST, production sent for review 09:17, live by 11:41 (178 countries and regions).

## 2026-11-30 — 0.5.7, and both test sets on the Galaxy S25

- **Held-out set 2 on the S25, airplane mode, 0.5.6** (its first S25 run): on the phone Assistant 9/9 (median
  1.4 s), Flight 5/6, Trail 6/10, Disaster 2/7; triage routed by the model alone 12/16 (median 1.0 s), keywords
  16/16. Field work's sample manual is fetched by the runner, so with no signal it was missing; those cases are scored
  from the run with signal. `eval/results/galaxy-s25-2026-11-30-heldout2-airplane-v0.5.6.csv`.
- **Found there:** in Disaster mode with no signal, Gemini Nano opened the right guide (wildfire, earthquake, flood)
  and then asked for it again instead of answering. **0.5.7** (`aea774b`): the chat answers in code from what the
  tools did; for a guide, its steps for right now quoted word for word, the local number where a step says 9-1-1, and
  "Always follow your local authorities first". Checked on the S25 in airplane mode with a wildfire question.
- **Held-out set 2 with signal, 0.5.7:** online Assistant 10/10 (median 1.2 s), Flight 6/6, Trail 9/10, Disaster 5/6,
  Field work 3/4; on the phone Disaster 5/7 after the fix, Field work 2/5.
  `eval/results/galaxy-s25-2026-11-30-heldout2-v0.5.7.csv`.
- **First test set again:** on the phone trail questions 19/20 (median 1.2 s in airplane mode, 1.1 s with signal),
  triage 20/20 (0.9 s), keywords 20/20; online 19/20 (1.4 s). The same two misses as on 28 Nov.
  `eval/results/galaxy-s25-2026-11-30-airplane-v0.5.6.csv`, `galaxy-s25-2026-11-30-v0.5.7.csv`.
- **On the S25 by hand, airplane mode:** chest pain opened "Call 112 now."; a spurting gash beside a twisted ankle
  opened the bleeding guide; a Trail Ask water question answered on the phone was re-checked online within about a
  minute of signal returning; a Flight email waited in the landing queue and was ready once signal returned.
- 0.5.7 (versionCode 31): internal testing 11:41 IST, production sent for review about 11:53. Tests:
  `./gradlew :app:testDebugUnitTest`, 104 JVM tests, 0 failures (16 skipped by default: store-screenshot renders and
  live-network checks).

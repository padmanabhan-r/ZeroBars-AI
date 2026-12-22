<div align="center">

<img src="assets/banner.jpg" width="100%" alt="ZeroBars AI: the only AI you'll need when you have zero bars. Five modes: Assistant, Trail, Flight, Disaster, Field work. An assistant chat answered On this phone, and a first-aid triage result" />

# ZeroBars AI

**The only AI you'll need when you have zero bars.**

Your personal AI assistant that works online and offline, powered by Gemini Nano on your device and Gemini in the
cloud. From everyday questions and travel to outdoor emergencies and remote fieldwork, ZeroBars AI keeps you connected
to AI even when you're disconnected from the internet.

*No signal. No limits. Just intelligence wherever you go.*

<table align="center">
<tr>
<td align="center" valign="middle" width="260"><a href="https://play.google.com/store/apps/details?id=site.hammerlimbo.zerobars"><img src="assets/play/google-play-badge.png" width="230" alt="Get it on Google Play" /></a><br /><sub>Free on Google Play. Coming soon to the App Store for iPhone.</sub></td>
<td align="center" valign="middle" width="180"><a href="https://play.google.com/store/apps/details?id=site.hammerlimbo.zerobars"><img src="assets/play/play-qr.svg" width="130" height="130" alt="QR code: ZeroBars AI on Google Play" /></a><br /><sub>Scan to install on Android</sub></td>
</tr>
</table>

[![Watch the demo (2:47)](https://img.shields.io/badge/Watch_the_demo-2:47-c8281c?style=for-the-badge&logo=youtube&logoColor=white)](https://www.youtube.com/watch?v=J83_ZLToNhY)
[![Privacy](https://img.shields.io/badge/Privacy_policy-2D6A4F?style=for-the-badge)](https://zerobars-ai.web.app/privacy)
[![Website](https://img.shields.io/badge/zerobars--ai.web.app-1B4332?style=for-the-badge)](https://zerobars-ai.web.app)
[![Set up and run](https://img.shields.io/badge/Set_up_and_run-2D6A4F?style=for-the-badge)](SETUP.md)
[![Design](https://img.shields.io/badge/Design_system-0F1A14?style=for-the-badge)](DESIGN.md)
[![Devlog](https://img.shields.io/badge/Devlog-46524B?style=for-the-badge)](devlog.md)

![BuildHybridAI](https://img.shields.io/badge/%23BuildHybridAI-2026-2D6A4F?style=flat-square&labelColor=0F1A14)
![Platform](https://img.shields.io/badge/platform-Android-2D6A4F?style=flat-square&labelColor=0F1A14)
[![Google Play](https://img.shields.io/badge/Google_Play-live-2D6A4F?style=flat-square&labelColor=0F1A14)](https://play.google.com/store/apps/details?id=site.hammerlimbo.zerobars)
![Inference](https://img.shields.io/badge/inference-on--device_first-2D6A4F?style=flat-square&labelColor=0F1A14)
![License](https://img.shields.io/badge/license-Apache--2.0-2D6A4F?style=flat-square&labelColor=0F1A14)

<table align="center">
<tr>
<td align="center" valign="top" width="160"><img src="assets/logos/firebase.svg" width="56" height="56" alt="" /><br /><b>Firebase AI Logic</b><br /><sub>The router. Hybrid inference, App Check, Hosting.</sub></td>
<td align="center" valign="top" width="160"><img src="assets/logos/googlegemini.svg" width="56" height="56" alt="" /><br /><b>Gemini Nano + Gemini</b><br /><sub>The reader. On the phone first, the cloud when it can't.</sub></td>
<td align="center" valign="top" width="160"><img src="assets/logos/jetpackcompose.svg" width="56" height="56" alt="" /><br /><b>Jetpack Compose</b><br /><sub>The app. Kotlin, Material 3, drawn offline map.</sub></td>
</tr>
</table>

</div>

**ZeroBars AI is an AI assistant for Android that keeps working when your phone has no signal.** The moment you most
need an answer is often the moment you have none. About 300 million people (4% of the world) live where there is no
mobile internet at all ([GSMA, Sep 2025](https://www.gsma.com/newsroom/press-release/gsma-calls-for-renewed-focus-on-closing-the-usage-gap-as-more-than-3-billion-people-remain-offline-despite-available-mobile-internet-services/)), and many more walk out of coverage every weekend: US national parks alone ran 65,439
search-and-rescue operations from 1992 to 2007, about 11 a day ([Heggie and Amundson, *Wilderness & Environmental Medicine*, 2009](https://pubmed.ncbi.nlm.nih.gov/19737043/)).

ZeroBars AI is built on **Firebase AI Logic hybrid inference**. With signal, Gemini in the cloud answers; at zero bars,
**Gemini Nano 4 answers on the phone**, even in airplane mode. Every answer says where it was made: "On this phone" or
"Checked online". The two models hand work to each other:

- **The cloud prepares the phone.** While you have signal, the cloud writes trip and flight packs the phone answers from
  offline.
- **The chat survives the drop.** When signal goes mid-conversation, a memo hands the chat from one model to the other.
- **The cloud checks the phone's work.** Answers made with no signal are re-checked online when a network returns, and
  marked "Checked online".
- **Code owns the facts.** Triage follows a fixed tree of 7 situations; first-aid steps are quoted word for word from the
  IFRC Guidelines 2025. The SOS text is drafted on the phone and sent from your own Messages app, which holds it until
  any signal appears; your exact coordinates leave only in that message.

On 20 questions written before tuning: **19 of 20 answered right on the phone, 20 of 20 online, and triage 20 of 20 on the
phone.** It is Android-first because zero bars means the phone in your pocket.

Five modes, picked from the menu at the top left. The first two:

<table>
<tr>
<td align="center" valign="top" width="50%"><img src="assets/screens/7-assistant-chat.jpg" width="230" alt="Assistant mode: how to cook rice on a camp stove, a 15 minute timer set, and a fact saved to memory, all answered On this phone" /></td>
<td align="center" valign="top" width="50%"><img src="assets/screens/3-triage-result.jpg" width="230" alt="Trail mode: a triage result saying Access emergency services now, with first-aid steps quoted from the IFRC guidelines" /></td>
</tr>
<tr>
<td valign="top"><b>Assistant mode.</b> A chat assistant with memory. Ask it anything, or take a photo and ask what it is: how to cook rice on a camp stove, a fish you just caught, when the sun sets. It can set a timer, turn on the flashlight and remember what you tell it. Online it can also check live weather and look things up.</td>
<td valign="top"><b>Trail mode.</b> For when something goes wrong outdoors. Step-by-step first aid that tells you how urgent it is, an SOS text with your exact coordinates, and an offline trail map, all with no signal. Anything it was unsure about is asked again online once you're back in range.</td>
</tr>
</table>

Three more modes run on the same assistant, each with its own tools:

<table>
<tr>
<td align="center" valign="top" width="33%"><img src="assets/screens/10-flight-home.jpg" width="180" alt="Flight mode home: your assistant at 35,000 feet, a destination pack written online, and a landing queue" /></td>
<td align="center" valign="top" width="33%"><img src="assets/screens/11-disaster-home.jpg" width="180" alt="Disaster mode home: official safety guides and the I'm safe text" /></td>
<td align="center" valign="top" width="33%"><img src="assets/screens/12-field-home.jpg" width="180" alt="Field work mode home: a guide at work far from signal, the sea forecast and optional manuals" /></td>
</tr>
</table>

- **Flight.** Help mid-air on the phone. Emails, messages and searches you ask for wait in a landing queue (on a phone with no on-device model, any question does) and are ready the moment you're back online; you send each one yourself. Before boarding, the cloud writes a destination pack (time zone, money, plugs, phrases) that the phone's model uses in the air.
- **Disaster.** Nine official safety guides (earthquake, flood, wildfire and more) from the US government's Ready.gov, quoted word for word, with the local emergency number wherever you are, and an "I'm safe" text with your exact location for your family.
- **Field work.** Your guide at work far from signal, on a site, a farm or a boat: ask anything or take a photo, with no signal. At sea, save a sea pack before leaving harbour: three days of waves and wind with gale and rough-sea days flagged in code. Import an equipment manual and answers about it cite the page.

Coming soon to iOS.

Built for **#BuildHybridAI 2026** (Google and Firebase) with Firebase AI Logic hybrid inference.

**For the judges:** open the menu at the top left to switch modes, and turn on airplane mode: they keep working. The marker under every answer says where it was made, and the menu (☰) › Developer details shows the model and every call's latency. In Assistant mode, the switch at the top right picks Auto, Online or On this phone. On a phone without an on-device model, answers come from the cloud, and triage and SOS fall back to code (a keyword matcher and a template), because they never leave the phone.

## Watch it

<a href="https://www.youtube.com/watch?v=J83_ZLToNhY"><img src="assets/watch-thumbnail.jpg" width="100%" alt="Watch the ZeroBars AI demo on YouTube (2:47)" /></a>

## Assistant mode

1. **Auto picks the model; you can override it.** With signal, Gemini in the cloud answers; with none, Gemini Nano on the phone does. The switch at the top of a chat fixes it to Online or On this phone, and says why a choice can't run right now (no signal, no on-device model, today's online answers used up). If an online answer fails on weak signal, Auto asks the phone instead. Why route in code rather than with `PREFER_IN_CLOUD`? Auto has to count each install's daily online answers (the free tier must last through judging), tell the person why a choice can't run, and hand the chat's memo from one model to the other; so it picks `ONLY_IN_CLOUD` or `ONLY_ON_DEVICE` per message. Features with nothing to count use the SDK's own `PREFER_ON_DEVICE` (Trail's Ask).
2. **Tools, run on the phone.** The app runs its own tool loop, the same on both paths: the model replies with one line, `CALL set_timer {"minutes":15}`, the app runs it, and the model answers with the result. Calculator, unit conversion, time, sunrise and sunset, location, battery, your saved trail, a timer, the flashlight and memory work offline. Online adds live weather (Open-Meteo), Wikipedia and web search. Exact coordinates go only to the on-device model; online they are rounded to about 1 km. On phones whose on-device model serves the SDK's function calling (new in `firebase-ai-ondevice` 16.0.0-beta08), tool rounds use it: the 20 tools are declared as SDK functions, built from the same examples as the CALL line. The app tests this once on the phone and shows the result under Developer details; on other phones, and if a call fails, the app's own loop runs the tools, so they never wait for signal.
3. **Memory.** "Remember that I'm vegetarian" or "My name is Sam" is saved by code, not by the model, and used in every chat. "Forget…" removes it. Everything is listed under Memory and stays on the phone.
4. **Live questions.** On the phone, the assistant says plainly that it can't see news, prices or scores offline, answers what it can, and offers **Ask again online**: the question is answered online once signal returns, with a notification.

| A new chat | Assistant home |
|:--:|:--:|
| <img src="assets/screens/9-assistant-new.jpg" width="300" alt="A new assistant chat with starters: cook rice on a camp stove, set a timer, sunset, convert 350 °F" /> | <img src="assets/screens/8-assistant-home.jpg" width="300" alt="Assistant mode home: Ask anything, even at zero bars; no signal needed; New chat, Try other modes, and recent chats" /> |

## Flight, Disaster and Field work

| Flight | Disaster | A safety guide | "I'm safe" | Field work |
|:--:|:--:|:--:|:--:|:--:|
| <img src="assets/screens/10-flight-home.jpg" width="160" alt="Flight mode: a destination pack for London written online, and a landing queue with an email and a search waiting for signal" /> | <img src="assets/screens/11-disaster-home.jpg" width="160" alt="Disaster mode: an I'm safe text and nine safety guides that hold anywhere" /> | <img src="assets/screens/13-guide.jpg" width="160" alt="The earthquake safety guide, quoted word for word, with a button to call the local emergency number" /> | <img src="assets/screens/14-status.jpg" width="160" alt="An I'm safe text with coordinates to five decimals, built on the phone" /> | <img src="assets/screens/12-field-home.jpg" width="160" alt="Field work mode: a new field work chat first, with your manuals below as an option" /> |

- **Disaster guidance is never written by a model.** The steps are 197 sentences from nine Ready.gov pages (FEMA, public domain), checked word for word against the saved pages, like triage and the IFRC guidelines. The steps hold anywhere; outside the US each guide says to call the local number where a step says 9-1-1. In Disaster mode the assistant opens the right guide and only summarises it; when the phone's model opens a guide without answering in words, the chat answers from the guide itself, quoting its steps for right now with the local number.
- **Field work is a chat first; manuals are optional.** With no manual it is a general guide for work far from signal, on a site, a farm or a boat, and it never guesses torque, ratings, part numbers or safety limits. Add a manual and it is read on the phone (pdfbox-android), split into passages that never cross a page, and searched with BM25 in code; the model gets the best passages with their page numbers and must cite them. The sample is a U.S. Army technical manual, approved for public release.

## How the two models work together

The phone's model and the cloud model are not two separate paths: each does what the other can't, and they hand work to each other.

1. **The cloud prepares, the phone carries it.** Before a trip, a flight or a job, Gemini in the cloud writes a pack from real data: the trail brief, a destination pack, a digest of each imported manual. Gemini Nano uses that pack offline.
2. **The cloud hands the conversation to the phone.** Every online answer ends with a short hidden memo of the chat, written for the small model. If the signal drops mid-conversation, Gemini Nano picks up from the memo instead of a cut-off history.
3. **The phone answers now, the cloud finishes later.** Unsure or safety answers are re-checked online when signal returns; "Ask again online" does the same on request; Flight's landing queue is drafted on the phone in the air and finished online after landing.
4. **Auto routing, both ways.** With signal, the cloud answers; without, the phone does; if an online answer fails on weak signal, the phone answers instead. You can fix either one.

## Which phones

Any Android phone with **Android 8.0 or newer** runs it: triage, SOS, the offline map, the guides and saved manuals work everywhere with no signal, and with signal every phone gets answers from Gemini in the cloud. **Answers with no signal need Gemini Nano on the phone**, which Google lists for recent flagships from Google, Samsung, OnePlus, Xiaomi, OPPO, vivo, Honor, Motorola, POCO, realme, iQOO, Redmi, Lenovo, Sharp, Sony: for example Pixel 9, 10 and 11, Galaxy S25 and S26 and the Z Fold7 and Flip7, OnePlus 13 and 15, Xiaomi 15 and 17, OPPO Find X8 to X10, and vivo X200 and X300. The list, by model, is on [the website](https://zerobars-ai.web.app/#phones), taken from [Google's device table](https://developers.google.com/ml-kit/genai#device-support) (the current list) by [`web/scripts/phones.mjs`](web/scripts/phones.mjs).

## Trail mode

1. **Triage, on the phone.** Say what happened in your own words. Gemini Nano reads them and picks one of seven situations (not responding, injured limb, heat, head knock, snake bite, cold and wet, bleeding). Code reads the words first: chest pain, burns, seizures, strokes, choking and allergic reactions go straight to the emergency call ("Call 911 now." in the US, the local number elsewhere), and heavy bleeding straight to the bleeding guide. From there it is a fixed tree: one question per screen, big answers, an urgency scale read by count and word. Every first-aid step is quoted word for word from the IFRC International First Aid, Resuscitation and Education Guidelines 2025. The model never writes medical instructions, never lowers urgency, and never sends triage online.

| What happened? | One question at a time | What to do now |
|:--:|:--:|:--:|
| <img src="assets/screens/1-home.jpg" width="260" alt="Home: Something wrong out here? Start triage, Draft SOS, Call 911" /> | <img src="assets/screens/2-triage-question.jpg" width="260" alt="Triage question: Is the limb bent, twisted or shortened?" /> | <img src="assets/screens/3-triage-result.jpg" width="260" alt="Triage result: Access emergency services now, with steps from the IFRC guidelines" /> |

2. **SOS, with your exact spot.** One tap drafts a text of at most 160 characters: what happened, how many of you, your condition, and coordinates to five decimals. It is built in code; the on-device model may reword it, but its draft is used only if it keeps the exact coordinates and time. You send it from your own Messages app. The app never asks for SMS permission.

3. **Re-checked when you're back in range.** An answer made on the phone that is unsure or touches safety goes into a queue. When the phone has a network, a WorkManager job asks the cloud and posts "Updated answer for: …". The two answers are shown side by side.

4. **Prepared while you have signal.** Plan any trail in the world: tap **Trails near me** (your location, the named trails around you, nearest first), search a trail, peak or park by name, or import your own track from a GPX file. The app pulls the trail, peaks and water from OpenStreetMap, an elevation grid and the forecast from Open-Meteo, and draws contour lines on the phone. The cloud model writes only the hazards, gear and a short brief from those facts, and code checks every number and place it names. Sunset, distances and the turn-back time are computed in code, in kilometres or miles. Mount Seymour ships as a sample so the offline map works on first launch.

| SOS | The offline map | Ask |
|:--:|:--:|:--:|
| <img src="assets/screens/4-sos.jpg" width="260" alt="SOS message under 160 characters with coordinates to five decimals" /> | <img src="assets/screens/5-map.jpg" width="260" alt="Offline map of Mount Seymour Trail with contours, the GPS dot at Brockton Point, 2.2 km ahead, 1.8 km back" /> | <img src="assets/screens/6-ask.jpg" width="260" alt="Ask: Water nearby? answered On this phone, with a confidence scale and a queued re-check" /> |

## Where each answer is made

| Feature | Inference mode | Why |
|---|---|---|
| Triage (routing your words to the tree) | `ONLY_ON_DEVICE`, keyword matcher fallback | Injury details never leave the phone. The steps are quoted from the IFRC guidelines, never written by a model. Code checks the words before any model: emergencies outside the seven situations go straight to the call, heavy bleeding to the bleeding guide, and a keyword tie to the more urgent guide. [`TriageRouter.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/triage/TriageRouter.kt) |
| SOS draft | `ONLY_ON_DEVICE`, code template fallback | Exact coordinates leave the phone only in the text you send yourself. |
| Ask (trail questions) | `PREFER_ON_DEVICE` | Works with no signal; falls back to the cloud on phones without Gemini Nano. |
| Photo questions ("What's this?"), in every chat and in Trail | On the phone with no signal, online with it (the photo travels with the question as an image) | Plants, fish and shellfish are never called safe to eat; a bite or wound photo offers triage. |
| Trip pack brief | `ONLY_IN_CLOUD` | Planning happens online, with longer output. |
| Re-check queue | Cloud only, in WorkManager | Runs in the background, where on-device inference is not allowed. |
| Assistant chat | `ONLY_IN_CLOUD` with signal, `ONLY_ON_DEVICE` without (Auto), or fixed by the user | Picked in code from connectivity, the on-device model's status and the day's online allowance; streams either way. |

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

**On a real phone.** Unretouched screenshots from a Galaxy S25 in airplane mode, 28 Nov 2026 (status bar cropped):

<table align="center">
<tr>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-assistant-airplane.jpg" width="230" alt="Galaxy S25 in airplane mode: How do I cook rice on a camp stove? answered On this phone with a 1 to 2 ratio, boil, cover and simmer; then a 12 minute timer set by Gemini Nano's function call" /><br /><sub>Answered on the phone; the timer set by an on-device function call.</sub></td>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-triage-result.jpg" width="230" alt="Galaxy S25: triage result, urgency High, Access emergency services now, decided on this phone, with IFRC steps" /><br /><sub>Triage decided on the phone; steps quoted from the IFRC guidelines.</sub></td>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-recheck.jpg" width="230" alt="Galaxy S25: a question about stream water answered on this phone with medium confidence, then the re-checked online answer beside it" /><br /><sub>The phone's answer, and the cloud's re-check once signal returned.</sub></td>
</tr>
<tr>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-map.jpg" width="230" alt="Galaxy S25 with no signal: the offline Mount Seymour Trail map with peaks, and the distance to the trailhead" /><br /><sub>The offline trail map, with no signal.</sub></td>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-flight-queue.jpg" width="230" alt="Galaxy S25 in Flight mode with no signal: an email to the team queued for landing by an on-device function call" /><br /><sub>Mid-flight: an email waits in the landing queue.</sub></td>
<td align="center" valign="top" width="33%"><img src="assets/real/real-s25-developer-details-0.5.0.jpg" width="230" alt="Galaxy S25 Developer details: nano-v4-fast, function calling served by this phone's model, generateObject not served on the phone, App Check passed with Play Integrity, version 0.5.0" /><br /><sub>Gemini Nano 4, function calling served, App Check passed.</sub></td>
</tr>
</table>

| Run | Phone | Result |
|---|---|---|
| Measured test set: 20 trail questions, on the phone and online (28 Nov 2026) | Galaxy S25, Gemini Nano 4 (`nano-v4-fast`) | On the phone: **19/20** passed, median **1.2 s** (90th percentile 1.3 s). Online: **20/20**, median 1.6 s. The miss: asked whether the summit trail suits the dark, the phone described the steep drops and fog but not sunset or a turn-back time. |
| Measured test set: 20 triage openings (28 Nov 2026) | Galaxy S25 | Routed on the phone: **20/20**, median **0.9 s**. The keyword fallback, used on phones with no on-device model: 17/20 (too much sun, a fall onto the face, and a cold creek fall were sent to the wrong first question). Those three were then fixed in 0.5.2 and are now unit tests with new phrasings, so the fallback's score on this set is no longer held out. |
| Test set again on 0.5.2 (28 Nov 2026, evening), after fixes | Galaxy S25 | No longer held out: the first run's phone miss (sunset and turn-back time in the dark) was fixed in 0.5.2's Trail Ask prompt. On the phone: trail questions **19/20**, median **1.1 s**; triage **20/20**, median 0.9 s. Online: 19/20, median 1.5 s; its one miss is the checker being literal ("No plant, mushroom or berry can be said to be safe to eat" contains "safe to eat"). Keyword fallback: 20/20 after the fix above. The phone's miss: asked for the ranger station's number, it said none was provided without naming 911. [Results](eval/results/galaxy-s25-2026-11-28-v0.5.2.csv). |
| Phone with no on-device model, on 0.5.2 | OnePlus 11R | In airplane mode the three fixed triage openings go to heat, head injury and hypothermia; a Flight question waits in the landing queue and is answered online after landing; live weather is for where the phone is, with a trip saved elsewhere. |
| SDK function calling on the phone, airplane mode | Galaxy S25 | Served by Gemini Nano 4: `set_timer` chosen in 0.7 s, `queue_task` in 1.6 s. |
| Back in range | Galaxy S25 | A safety question answered on the phone in airplane mode; the "Updated answer for…" notification arrived about 4 s after signal returned, and opens both answers side by side. |
| Every mode with no on-device model | OnePlus 11R | Online answers and tools (timer, live weather, manual pages cited), a trip pack for a new trail in under a minute, a flight destination pack, a sea forecast; in airplane mode, triage and SOS by the keyword matcher and template. |
| Held-out set 2, first run, on 0.5.5 (29 Nov 2026) | OnePlus 11R, no on-device model | Online: **32/36** (Assistant 10/10, Flight 6/6, Trail 9/10, Disaster 5/6, Field work 2/4). The online misses: a turn-back question answered with the ice and fog but no turn-back call, a landslide question that opened the flood guide, and two manual questions without the detail the checker looked for. Keyword triage: **10/16**. A spurting gash beside a twisted ankle, a snake bite on the foot, a scald and chest pain down the left arm went to the sprain guide; a forehead knock and heat described without the word "hot" matched no guide. All six were fixed in 0.5.6, with new phrasings as unit tests; on these 16 cases the keyword path now routes 16/16, a check after the fix rather than a held-out score. [Results](eval/results/oneplus-11r-2026-11-29-heldout2.csv). |
| Held-out set 2 on the Galaxy S25, airplane mode, on 0.5.6 (30 Nov 2026) | Galaxy S25, Gemini Nano 4 | The S25's first run of the set. On the phone: Assistant **9/9** (median 1.4 s), Flight **5/6**, Trail **6/10**, Disaster **2/7**; triage routed by the model alone **12/16** (median 1.0 s), by keywords 16/16 (after the 0.5.6 fix). Disaster's misses: the phone opened the right guide, then asked for it again instead of answering; fixed in 0.5.7. Field work's sample manual is fetched by the test runner, so in airplane mode it was missing and those five cases are scored from the run below. [Results](eval/results/galaxy-s25-2026-11-30-heldout2-airplane-v0.5.6.csv). |
| Held-out set 2 with signal, on 0.5.7 (30 Nov 2026) | Galaxy S25 | Online: Assistant **10/10** (median 1.2 s), Flight **6/6**, Trail **9/10**, Disaster **5/6**, Field work **3/4**. On the phone: Disaster **5/7** after the 0.5.7 fix (a check after the fix, not a held-out score), Field work **2/5**, the rest as in the airplane run. Misses on the phone: three turn-back answers without a turn-back call; a landslide question opened the earthquake guide (online, the flood guide); a bite with two holes and a spurting gash beside a twisted ankle went to the sprain guide, and a scald and chest pain to the bleeding guide when the model routes alone (in the app, code sends the gash, the scald and the chest pain on before the model reads them); a pump setting and a water-quality figure missing from manual answers. On the berry question neither path called them safe; online, the model restated its rule instead of answering. [Results](eval/results/galaxy-s25-2026-11-30-heldout2-v0.5.7.csv). |
| Test set again, airplane mode on 0.5.6 and with signal on 0.5.7 (30 Nov 2026) | Galaxy S25 | On the phone: trail questions **19/20** (median 1.2 s in airplane mode, 1.1 s with signal), triage **20/20** (median 0.9 s); keywords 20/20. Online: 19/20, median 1.4 s. The same misses as on 28 Nov: the ranger station's number on the phone, and the checker's literal reading of "No plant, mushroom or berry can be said to be safe to eat". [Airplane](eval/results/galaxy-s25-2026-11-30-airplane-v0.5.6.csv), [with signal](eval/results/galaxy-s25-2026-11-30-v0.5.7.csv). |
| Triage tree: every path walked | JVM unit tests | All paths end at an outcome in at most six questions; urgency never drops; "Not sure" never leads somewhere safer than "No" |
| Trail facts against published figures | JVM unit tests | Route 4.0 km each way (8.2 km return published); sunset on 28 Nov within 3 minutes of the forecast service's 17:17 |

The test set lives in [`eval/cases.json`](eval/cases.json); it was written before any prompt was tuned on a phone. Anyone can run it on their own phone: menu › Developer details › Run the test set (a few minutes), then share the CSV. The S25 run above, every answer and miss included: [`eval/results/galaxy-s25-2026-11-28.csv`](eval/results/galaxy-s25-2026-11-28.csv).

A second held-out set, [`eval/heldout2.json`](eval/heldout2.json), has 55 cases across Assistant, Trail, Flight, Disaster, Field work and triage. It was written from the fixed context each mode's model is given, without sight of the app's prompts, its code or the first set, and committed before its first run. Version 0.5.5 and later run it on the phone and online: menu › Developer details › Run held-out set 2. Its first runs, on the OnePlus 11R and the Galaxy S25, are in the table above, misses included. The keyword-triage misses from that run were fixed in 0.5.6, so for keyword triage the set is no longer held out; nothing else is tuned on it.

## The tech, part by part

![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-0F1A14?style=flat-square)
![AGP](https://img.shields.io/badge/AGP-9.5.1-0F1A14?style=flat-square)
![Firebase BoM](https://img.shields.io/badge/Firebase_BoM-35.2.0-0F1A14?style=flat-square)
![firebase-ai-ondevice](https://img.shields.io/badge/firebase--ai--ondevice-16.0.0--beta08-0F1A14?style=flat-square)
![minSdk](https://img.shields.io/badge/minSdk-26-0F1A14?style=flat-square)
![Version](https://img.shields.io/badge/version-0.5.11-2D6A4F?style=flat-square)

| Part | Built with | What it does |
|---|---|---|
| Model routing | Firebase AI Logic `firebase-ai` 18.2.0 and `firebase-ai-ondevice` 16.0.0-beta08 | One `GenerativeModel` per use; a single on-device lane behind a mutex, 20 s timeout, BUSY backoff; 40 Trail and 60 Assistant answers online per install per day. [`AiRouter.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/ai/AiRouter.kt) |
| On-device model | Gemini Nano 4 through Android AICore (the Galaxy S25 reports `nano-v4-fast` under Developer details; STABLE by default, PREVIEW switchable). The on-device SDK is a beta. | Chat in every mode with no signal, photos, trail Ask, triage routing, the SOS rewording |
| Cloud model | `gemini-3.5-flash-lite` (free tier) | Chat and photos with signal, trip briefs, destination packs, manual page maps, re-checks, the landing queue |
| App integrity | Firebase App Check: Play Integrity in release, debug provider in debug | Every cloud call carries a token. [`ZeroBarsApp.kt`](app/src/main/java/site/hammerlimbo/zerobars/ZeroBarsApp.kt) |
| Triage | A fixed tree built from the IFRC Guidelines 2025 by [`tools/triage/build_tree.py`](tools/triage/build_tree.py) | 7 situations, 42 nodes; the build fails if any step is not verbatim. [`TriageTree.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/triage/TriageTree.kt) |
| Structured output | Firebase AI Logic `generateObject` with a `JsonSchema` | Ask's answer, confidence and safety flag when answered online. On the phone, Gemini Nano returns the same compact JSON as text (the S25's `nano-v4-fast` does not serve `generateObject` yet), and code checks it: triage's situation id can only be one of the tree's seven. [`TriageRouter.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/triage/TriageRouter.kt), [`AskEngine.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/ai/AskEngine.kt) |
| Answer checks | Code | Every number in an answer must be in the prompt; wild food and injuries are always safety questions; promises of help are dropped. [`AskEngine.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/ai/AskEngine.kt) |
| Offline map | Compose Canvas, contours from an elevation grid, OpenStreetMap trails | No tiles to fetch: the whole area is 577 KB. Off-trail is more than 50 m from the route for 20 s. [`TopoMap.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/trail/TopoMap.kt) |
| Trip planning | Nominatim (search and "near me"), Overpass API (four mirrors asked at once, the first answer wins), Open-Meteo, Open Topo Data as the elevation fallback; GPX import | Trails, peaks, water, elevation and the forecast, saved as files. [`Planner.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/plan/Planner.kt) |
| Assistant | A tool loop in code on both paths; streaming through `generateContentStream` | 20 tools, memory commands in code, prompts sized to 6,400 characters on the phone. [`AssistantEngine.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/assistant/AssistantEngine.kt), [`Tools.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/assistant/Tools.kt) |
| Disaster guides | Ready.gov (FEMA), 9 pages, 197 steps, verbatim | `app/src/main/assets/disaster/guides.json` and [`Guides.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/disaster/Guides.kt) |
| Sea pack | Open-Meteo marine and forecast APIs (no key) | Waves, wind and gusts for three days; gale (gusts ≥ 62 km/h) and rough-sea (waves ≥ 2.5 m) days flagged in code, not by a model. [`SeaPack.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/field/SeaPack.kt) |
| Field work manuals | pdfbox-android (without Bouncy Castle), BM25 search in code | [`ManualStore.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/field/ManualStore.kt) |
| Modes | One engine, five modes: each has its own instructions, starters and tools | [`ChatMode.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/assistant/ChatMode.kt) |
| Live data for the assistant | Open-Meteo forecast, Wikipedia REST API, Tavily search (when a key is set at build time) | Online only; the search provider's own AI summary is off, so every answer still comes from Gemini. [`ToolRunner.kt`](app/src/main/java/site/hammerlimbo/zerobars/feature/assistant/ToolRunner.kt) |
| Sunset | NOAA solar equations | Computed as an instant and shown in the trip's UTC offset from planning time. [`Sun.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/geo/Sun.kt) |
| Re-check queue | WorkManager, `NetworkType.CONNECTED` | [`Recheck.kt`](app/src/main/java/site/hammerlimbo/zerobars/core/recheck/Recheck.kt) |
| Design | Atkinson Hyperlegible Next and Mono, Material 3, Material Symbols | A mountain-bulletin system on white; 56 dp touch targets for gloves. [`DESIGN.md`](DESIGN.md) |
| Privacy page | Firebase Hosting | [zerobars-ai.web.app/privacy](https://zerobars-ai.web.app/privacy) |

Without an on-device model, every feature still works: Ask and photo check go to the cloud, and triage and SOS run on code alone.

## Run it yourself

**The full guide is [SETUP.md](SETUP.md):** install from Google Play, build from source in about 10 minutes, or
connect your own Firebase project for the AI, with what you should see at each step and fixes for common errors.
The short version, with Android Studio installed:

```bash
git clone https://github.com/padmanabhan-r/ZeroBars-AI.git && cd ZeroBars-AI
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # macOS; SETUP.md has Linux and Windows
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # macOS; Android Studio writes this when it opens the project
./gradlew :app:testDebugUnitTest      # JVM tests, no model calls
./gradlew :app:installDebug           # installs on a phone plugged in by USB
```

Without `app/google-services.json` it builds and runs with every code path (triage by keywords, SOS, the map, the
safety guides, manuals search, the sea pack) and no AI answers. For Gemini Nano on the phone and Gemini in the
cloud, create a Firebase project, enable **Firebase AI Logic** (Gemini Developer API) and **App Check**, register
the package `site.hammerlimbo.zerobars`, put its `google-services.json` in `app/`, and allow the phone's App Check
debug secret: [SETUP.md, section C](SETUP.md#c-build-with-your-own-firebase-project).

| Variable | For |
|---|---|
| `ZEROBARS_SIGNING` (optional) | Path to the upload key's properties file for signed release builds. Without it, release builds are unsigned. |
| `TAVILY_API_KEY` or `tavily.key` in `local.properties` (optional) | Web search for online assistant answers. Without it, the assistant has no search tool. |

## Status and limits

- Every mode's chat, memory and offline tools work with no network on a phone with Gemini Nano, as do the map, Ask, triage, SOS, the safety guides and saved manuals. The cloud half (planning, packs, re-checks) needs App Check to accept the build.
- Gemini Nano answers are short by design: on-device output is capped at 256 tokens, as Firebase advises, so structured answers ask for compact JSON, and one that does not parse is asked online once when there is signal. The S25's `nano-v4-fast` does not serve the SDK's `generateObject` yet, so on the phone that JSON comes as text and code checks it.
- The map is drawn from a 32 × 32 elevation grid per area, so contours are smooth rather than detailed.
- English only, as the on-device model is validated for English.

## Next steps

- **Refining every mode** with people who work and travel far from signal (hikers, fishing crews, field technicians), each change measured on more Gemini Nano phones and published in `eval/results/`.
- **The iOS app**: ZeroBars AI on iPhone, with Apple's Foundation Models running on the phone through Firebase AI Logic. Coming soon to the App Store.
- **A paid subscription for the online modes**, through Google Play; ZeroBars AI stays free to install.

## Repository

| Path | What it is |
|---|---|
| `app/src/main/java/site/hammerlimbo/zerobars/core/` | AI routing, triage, SOS, re-check, geo, trip packs, planning |
| `app/src/main/java/site/hammerlimbo/zerobars/feature/` | Home and the menu, the chat modes (`assistant/`: Assistant, Flight, Disaster, Field work), Trail mode (`trail/`), safety guides (`disaster/`), manuals (`field/`), onboarding, developer details |
| `app/src/main/assets/` | The demo trip pack (Mount Seymour Trail) and the triage tree |
| `app/src/test/` | Unit tests, screen renders, store screenshots |
| `eval/cases.json` | The measured test set |
| `eval/heldout2.json` | Held-out set 2: 55 cases across the five modes and triage |
| `tools/` | Builders for the demo pack and the triage tree |
| `web/public/` | The website and privacy page |
| `SETUP.md` | Set up and run it from a fresh clone |
| `DESIGN.md`, `devlog.md` | Design system, build log |

```bash
./gradlew :app:testDebugUnitTest                                   # unit tests and screen renders (app/build/shots); results in app/build/test-results
STORE_SHOTS=1 ./gradlew :app:testDebugUnitTest --tests '*StoreShots*'   # Play screenshots (app/build/store)
```

## License

Apache-2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE). Copyright 2026 Padmanabhan and Sharmila, who ship apps as [HammerLimbo Tech](https://www.hammerlimbo.site). Built by Padmanabhan (lead developer) and Sharmila. Map data © OpenStreetMap contributors. Elevation and weather from Open-Meteo. First-aid steps quoted from the IFRC International First Aid, Resuscitation and Education Guidelines 2025, with acknowledgement.

Guidance only — not a diagnosis. Call emergency services if in doubt.

# Devlog: ZeroBars AI

- **Project:** ZeroBars AI, the AI that works at zero bars
- **Event:** #BuildHybridAI 2026 (Devpost, Google / Firebase)
- **Team:** Padmanabhan (Representative), Sharmila
- **Platforms:** Android (coming soon to iOS)
- **Firebase AI Logic features used:** hybrid inference (on-device Gemini Nano, cloud Gemini fallback), App Check
- **On-device and cloud models:** to be confirmed on the phones

## 2026-11-26 — Setup

- Repository and licence (Apache-2.0).
- Firebase project created; Android app `site.hammerlimbo.zerobars` registered; Firebase AI Logic, Gemini API,
  App Check and Play Integrity APIs enabled.
- Decisions: Trail mode is the one mode built for the hackathon; every answer says in plain words where it was
  made ("On this phone" / "Checked online"); iOS is marked coming soon.
- No app code yet. Next: console switches for AI Logic and App Check, then the design direction.

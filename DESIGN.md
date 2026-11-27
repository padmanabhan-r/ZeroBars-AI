---
name: ZeroBars AI
description: The only AI you'll need when you have zero bars. Every screen is an issued mountain bulletin.
colors:
  paper: "#FFFFFF"
  paper-band: "#F3F5F2"
  rule: "#D9DED9"
  ink: "#0F1A14"
  ink-2: "#46524B"
  ink-3: "#66716A"
  forest: "#1B4332"
  moss: "#2D6A4F"
  fern: "#52B788"
  green-tint: "#E3F1E8"
  urgency-moderate: "#F4A261"
  urgency-moderate-ink: "#8A4A0B"
  urgency-moderate-tint: "#FDEEDF"
  urgency-high: "#B93A26"
  urgency-high-tint: "#FBE6E1"
  paper-dark: "#0F1512"
  paper-band-dark: "#18201B"
  rule-dark: "#2A332D"
  ink-dark: "#ECF0EC"
  ink-2-dark: "#B9C3BC"
  ink-3-dark: "#8E9A92"
  moss-dark: "#7CCB9E"
  green-tint-dark: "#1E3A2B"
  urgency-moderate-ink-dark: "#F7BD8A"
  urgency-moderate-tint-dark: "#3A2A1C"
  urgency-high-dark: "#F08A73"
  urgency-high-tint-dark: "#3B1F1A"
  map-water: "#DDE9EE"
  map-water-edge: "#A8C2CC"
  map-contour-minor: "#E4E8E3"
  map-contour-index: "#CBD3CC"
  map-hazard-line: "#C9661A"
typography:
  displaySmall:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "36sp"
    fontWeight: 800
    lineHeight: 1.04
    letterSpacing: "-0.025em"
    fontFeature: "tnum, lnum"
  headlineLarge:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "30sp"
    fontWeight: 800
    lineHeight: 1.05
    letterSpacing: "-0.025em"
  headlineMedium:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "28sp"
    fontWeight: 800
    lineHeight: 1.12
    letterSpacing: "-0.02em"
  headlineSmall:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "24sp"
    fontWeight: 800
    lineHeight: 1.15
    letterSpacing: "-0.015em"
  titleLarge:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "22sp"
    fontWeight: 800
    lineHeight: 1.2
    letterSpacing: "-0.015em"
    fontFeature: "tnum, lnum"
  titleMedium:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "20sp"
    fontWeight: 700
    lineHeight: 1.15
    letterSpacing: "-0.01em"
  titleSmall:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "19sp"
    fontWeight: 700
    lineHeight: 1.2
  bodyLarge:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "17sp"
    fontWeight: 400
    lineHeight: 1.45
    fontFeature: "tnum, lnum"
  bodyMedium:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "15sp"
    fontWeight: 400
    lineHeight: 1.4
  bodySmall:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "13sp"
    fontWeight: 400
    lineHeight: 1.35
    fontFeature: "tnum, lnum"
  labelLarge:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "17sp"
    fontWeight: 700
    lineHeight: 1
  labelMedium:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "15sp"
    fontWeight: 700
    lineHeight: 1.2
  labelSmall:
    fontFamily: "Atkinson Hyperlegible Next, sans-serif"
    fontSize: "13sp"
    fontWeight: 700
    lineHeight: 1.3
    fontFeature: "tnum, lnum"
  coordinate:
    fontFamily: "Atkinson Hyperlegible Mono, monospace"
    fontSize: "17sp"
    fontWeight: 600
    lineHeight: 1.35
    letterSpacing: "-0.02em"
    fontFeature: "tnum"
rounded:
  step: "3px"
  tag: "6px"
  chip: "8px"
  note: "10px"
  control: "12px"
  card: "14px"
  fab: "16px"
  sheet: "20px"
spacing:
  hair: "4px"
  xs: "8px"
  sm: "10px"
  md: "12px"
  lg: "16px"
  gutter: "20px"
components:
  button-primary:
    backgroundColor: "{colors.moss}"
    textColor: "{colors.paper}"
    typography: "{typography.labelLarge}"
    rounded: "{rounded.control}"
    height: "56dp"
  button-alarm:
    backgroundColor: "{colors.urgency-high}"
    textColor: "{colors.paper}"
    typography: "{typography.titleSmall}"
    rounded: "{rounded.control}"
    height: "64dp"
  button-outline:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.labelLarge}"
    rounded: "{rounded.control}"
    height: "56dp"
  button-outline-danger:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.urgency-high}"
    typography: "{typography.labelLarge}"
    rounded: "{rounded.control}"
    height: "56dp"
  triage-option:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.titleSmall}"
    rounded: "{rounded.card}"
    padding: "0 14px 0 18px"
    height: "68dp"
  trip-card:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.card}"
    padding: "16px"
  sos-message:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.card}"
    padding: "14px 16px 10px"
  quick-ask-chip:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.labelMedium}"
    rounded: "{rounded.chip}"
    padding: "0 14px"
    height: "56dp"
  condition-tag-selected:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.paper}"
    typography: "{typography.labelMedium}"
    rounded: "{rounded.chip}"
    height: "56dp"
  text-field:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.bodyLarge}"
    rounded: "{rounded.control}"
    padding: "0 16px"
    height: "56dp"
  send-button:
    backgroundColor: "{colors.moss}"
    textColor: "{colors.paper}"
    rounded: "{rounded.fab}"
    size: "56dp"
  sos-fab:
    backgroundColor: "{colors.urgency-high}"
    textColor: "{colors.paper}"
    typography: "{typography.labelLarge}"
    rounded: "{rounded.fab}"
    padding: "0 20px 0 16px"
    height: "56dp"
  map-chip:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.chip}"
    padding: "0 12px 0 8px"
    height: "36dp"
  question-bubble:
    backgroundColor: "{colors.paper-band}"
    textColor: "{colors.ink}"
    typography: "{typography.bodyLarge}"
    padding: "10px 14px"
  escalation-line:
    backgroundColor: "{colors.urgency-high-tint}"
    textColor: "{colors.ink}"
    typography: "{typography.bodyMedium}"
    rounded: "{rounded.control}"
    padding: "12px 14px"
  ready-tag:
    backgroundColor: "{colors.green-tint}"
    textColor: "{colors.forest}"
    typography: "{typography.labelSmall}"
    rounded: "{rounded.tag}"
    height: "28dp"
  signal-chip:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.chip}"
    height: "34dp"
  nav-indicator-active:
    backgroundColor: "{colors.green-tint}"
    textColor: "{colors.forest}"
    rounded: "{rounded.fab}"
    width: "64dp"
    height: "32dp"
---

# Design System: ZeroBars AI

Values below are given in CSS px, which map 1:1 to dp in the Jetpack Compose + Material 3 app, and text px map 1:1 to sp.

## Overview

**Creative direction: "The Issued Bulletin"**

Every screen reads like a mountain hazard bulletin: one plain judgement in big type, a three-step urgency scale you can read by count as well as colour, short imperatives, and a stamp saying where and when the answer was made ("On this phone · 15:10"). It is printed matter on white paper. Green-black ink carries the words. Forest and moss green are the issuing authority: the trail ahead, the trusted action, the "On this phone" stamp. Amber and red are reserved for urgency and hazards and never appear without words and a filled-step count.

Structure comes from rules, not boxes. A 2dp ink rule opens every section (the home band, the urgency block, "Trail mode", "Do this now"), and 1dp hairlines divide fields, facts and list rows. Surfaces are flat. Shadows appear only on things that float over the map. Type is large and heavy for judgements (800 weight), plain at 17sp for reading, and every number uses tabular figures so times and distances line up.

The world rejects the outdoor-app default: a photo hero, rounded green cards and badges. There is no photography or illustration on any screen. Density is "next step, not the whole manual": one question per triage screen, one answer per Ask turn, and controls sized for a gloved thumb.

**Key Characteristics:**
- White paper dominant, light theme default; a dark theme of the same bulletin follows the system setting.
- Green means "issued by us, safe to trust"; amber and red mean urgency and nothing else.
- 2dp ink rules open sections; hairlines divide fields. No shadowed cards.
- Atkinson Hyperlegible Next for words, tabular figures for every number; Atkinson Hyperlegible Mono for coordinates.
- Every touch target is at least 56dp; the alarm action is 64dp.
- Every AI answer carries a plain-words provenance stamp.

## Colors

A white-paper, green-ink bulletin: one green family carries trust and action, and a two-colour urgency pair (amber, red) is held back for danger.

### Primary
- **Moss** (`moss`): the primary role. Filled primary buttons ("Open in Messages"), the send button, the trail-ahead line on the map, the provenance stamp text and dot, step ordinals in "Do this now", and "Low" on the urgency scale. White on Moss is 6.4:1.
- **Forest** (`forest`): the deep authority green. The logo bars, launcher icon background, the GPS position dot, and text on Green Tint (9.5:1). Not a button fill.
- **Green Tint** (`green-tint`): the primary container. The navigation bar's active indicator, the "Offline ready" tag, and the highlight behind coordinates inside the SOS message.
- **Fern** (`fern`): map only. The walked part of the trail, at 55% opacity, so the walked line recedes behind the moss line ahead.

### Tertiary (urgency, the only other colour)
- **Signal Amber** (`urgency-moderate`): moderate urgency fill on the scale, hazard tags on the map. Fails as text on white (2.1:1), so it is only ever a fill; text on it is Ink.
- **Amber Ink** (`urgency-moderate-ink`): amber as text, icon or edge. The border of filled moderate steps, the hazard-tag border, the warning icon on the map sheet (6.9:1 on white).
- **Amber Tint** (`urgency-moderate-tint`): moderate-level container, reserved.
- **Alarm Red** (`urgency-high`): high urgency, "Start triage", "Draft SOS" at the end of triage, "Call 911", the SOS FAB. Maps to Material `error`. White on it is 5.7:1.
- **Red Tint** (`urgency-high-tint`): the escalation line container ("Call 911 now if…"). Maps to `errorContainer`; text on it is Ink, icon is Alarm Red.

### Neutral
- **Paper** (`paper`): every screen background and every card. Cards are paper with an ink outline, never a tinted fill.
- **Paper Band** (`paper-band`): the one tonal step. The user's question bubble in Ask; field wells. Maps to `surfaceContainer`.
- **Rule** (`rule`): 1dp hairlines between fields, facts, rows, and above the bottom navigation. Maps to `outlineVariant`.
- **Ink** (`ink`): text, 2dp section rules, 1.5dp outlines on interactive cards and outline buttons, the selected condition tag fill.
- **Ink 2** (`ink-2`): secondary text, 8.1:1. Maps to `onSurfaceVariant`.
- **Ink 3** (`ink-3`): tertiary text, empty scale steps, outlines of quiet controls (quick-ask chips, the composer field, steppers, unselected tags), 5.0:1. Maps to `outline`.

### Dark theme ("for the tent")
Same roles, inverted paper: `paper-dark`, `paper-band-dark`, `rule-dark`, `ink-dark`, `ink-2-dark`, `ink-3-dark`. Moss lifts to `moss-dark` with Ink (`#0F1A14`) as on-primary; Green Tint becomes `green-tint-dark` with `moss-dark` as its content colour. Amber fill stays `urgency-moderate`; its ink lifts to `urgency-moderate-ink-dark`. Red lifts to `urgency-high-dark` and its container to `urgency-high-tint-dark`. Forest stays for the logo.

**On-error in dark is Ink, not white.** White on `urgency-high-dark` is 2.45:1 and fails; Ink on it is 7.3:1. The dark theme has no filled red button, so this value follows the same rule the design applies to dark on-primary.

### Compose mapping
Use a fixed `lightColorScheme` / `darkColorScheme`. **Dynamic Color is off**: a wallpaper-derived scheme would recolour the stamp and the urgency scale, which carry meaning.

| M3 role | Light | Dark |
|---|---|---|
| primary / onPrimary | moss / paper | moss-dark / ink |
| primaryContainer / onPrimaryContainer | green-tint / forest | green-tint-dark / moss-dark |
| secondary, tertiary (+ containers) | set to the primary values; never leave baseline purple | same |
| error / onError | urgency-high / paper | urgency-high-dark / ink |
| errorContainer / onErrorContainer | urgency-high-tint / ink | urgency-high-tint-dark / ink-dark |
| background, surface, surfaceContainerLowest…Low | paper | paper-dark |
| surfaceContainer…Highest, surfaceVariant | paper-band | paper-band-dark |
| onSurface / onSurfaceVariant | ink / ink-2 | ink-dark / ink-2-dark |
| outline / outlineVariant | ink-3 / rule | ink-3-dark / rule-dark |
| surfaceTint | paper (no green tint on elevation) | paper-dark |

Urgency and stamp colours that M3 has no role for (`urgencyLow`, `urgencyModerate`, `urgencyModerateInk`, `urgencyModerateTint`, `urgencyHigh`, `urgencyHighTint`, `stamp`) go in a small `ExtendedColors` object provided through a `CompositionLocal`, with light and dark instances.

### Named Rules
**The Issuing Green Rule.** Green marks what the app issues and stands behind: the trail ahead, the primary action, "On this phone", offline-ready. It is never decoration, never a card fill, never a hero wash.

**The Urgency Only Rule.** Amber and red mean urgency or a hazard and nothing else. No red for errors of form, no amber for "new". A failed network call is a calm offline state in ink, not red.

**The Count and Words Rule.** Urgency is never colour alone. Every level shows a filled-step count (1, 2 or 3 of 3) and the word (Low, Moderate, High), and the active label is bold Ink (or Alarm Red at High).

## Typography

**Display Font:** Atkinson Hyperlegible Next (variable, 200–800), fallback system sans
**Body Font:** Atkinson Hyperlegible Next
**Label/Mono Font:** Atkinson Hyperlegible Mono, for coordinates

**Character:** Both faces come from the Braille Institute and are built for low vision, glare and stress. Heavy weights (800) with tight tracking give the bulletin its stamped judgement; the same face at 400 reads plainly at arm's length.

### Hierarchy
All sizes in sp; never fixed. The scale must survive the S25's large font scale.
- **Display Small** (800, 36sp, 1.04, -0.025em): the Home question "Something wrong out here?", and the big measures on the map sheet ("2.2 km", at -0.03em, line-height 1, unit at 18sp).
- **Headline Large** (800, 30sp, 1.05): the triage verdict ("Get help to get Ana down.").
- **Headline Medium** (800, 28sp, 1.12): the one triage question per screen. Balanced wrap.
- **Headline Small** (800, 24sp): the urgency level word beside "Urgency" (15sp/700 Ink 2).
- **Title Large** (800, 22sp, -0.015em): trip name on the trip card; the trip fact numerals (8.0 km, 1,449 m, 17:17).
- **Title Medium** (700, 20sp, 1.15): top app bar title; section headers ("Trail mode") take it at 800.
- **Title Small** (700, 19sp, 1.2): triage answer options and the 64dp alarm button label.
- **Body Large** (400, 17sp, 1.45): Ask answers (max about 36ch), "Do this now" steps (1.35), hero supporting line. The SOS message text sits at 18sp/500.
- **Body Medium** (400, 15sp, 1.4): secondary prose: trip location, "You said", escalation line, SOS intro. The triage disclaimer is 14sp.
- **Body Small** (400, 13sp, 1.35): meta lines, fact captions, scale labels (500), the safety-loop descriptions.
- **Label Large** (700, 17sp): button labels.
- **Label Medium** (700, 15sp): quick-ask chips, condition tags.
- **Label Small** (700, 13sp): provenance stamps, the offline-ready tag. Navigation bar labels are 12sp/500, active 12sp/700.
- **Coordinate** (Mono 600, 17sp, -0.02em, tabular): latitude/longitude, always five decimals. The build also sets the "Do this now" step ordinals in Mono 600 Moss.

In Compose, apply `fontFeatureSettings = "tnum, lnum"` to the styles that carry figures (display, title large, body, labels); it only changes digits.

### Named Rules
**The Tabular Figures Rule.** Every time, distance, elevation, count and percentage uses tabular lining figures. Columns of numbers line up; a ticking sunset countdown never jitters.

**The Words Not Case Rule.** No uppercase styling by font feature or `textTransform`; if a label is ever uppercase, the string is uppercase so screen readers read words. The design uses sentence case throughout.

## Layout

One column on a 412dp-wide phone, 20dp side gutters (`gutter`) on every screen. Vertical order follows the bulletin: top app bar (60dp) with the signal chip at its end, a 2dp ink rule, the judgement block, then fields and actions. Bottom navigation is 80dp with five destinations (Trips, Map, Ask, Triage, Log) on Map and Ask; triage and SOS are full-screen tasks with a back arrow instead.

Spacing rhythm is small and even: 4dp inside compound marks, 8dp between chips, 10dp between stacked buttons and triage options, 12dp and 16dp inside blocks, 20dp gutters. Fields are rows of at least 60dp divided by hairlines with an 88dp label column (SOS "Where / People / Condition / To"). Facts sit in equal thirds divided by vertical hairlines (trip facts, the safety loop) or halves (distance ahead / back on the map sheet).

Actions sit low and stack: the dominant action full width, then a pair of equal-width outline buttons (Draft SOS / Call 911, Copy / Call 911). The triage disclaimer and source live in a footer pinned to the bottom above a hairline.

## Elevation & Depth

Flat paper. Depth on content screens is conveyed by rules and outlines, never by shadow or tonal lift. Shadows exist only where a layer floats over the live map: map chips, the SOS FAB, the bottom sheet and the GPS dot. In Compose, set `tonalElevation = 0` on surfaces and `surfaceTint` to paper so Material never tints elevated surfaces green; use `shadowElevation` for the map layer only.

### Shadow Vocabulary
- **Map chip** (`0 1px 2px rgba(15,26,20,.14), 0 4px 10px -4px rgba(15,26,20,.18)`): about 2dp shadow elevation.
- **SOS FAB** (`0 2px 4px rgba(15,26,20,.25), 0 10px 20px -8px rgba(15,26,20,.35)`): about 6dp, the standard FAB level.
- **Map sheet** (`0 -2px 12px rgba(15,26,20,.14)`): about 3dp, upward.

### Named Rules
**The Rules Not Boxes Rule.** A section opens with a 2dp Ink rule; fields, facts and rows are divided by 1dp Rule hairlines. Content cards are paper with a 1.5dp Ink outline (2dp for the SOS message), never a shadow.

## Shapes

Gently rounded rectangles, tighter for small marks and rounder for things you hold. Corners: 3dp urgency steps, 6dp tags (offline-ready, hazard tag), 8dp chips (signal, map, quick-ask, condition), 10dp notes (re-check note, coming-soon tiles), 12dp controls (buttons, text field, steppers, escalation line), 14dp cards (trip card, triage options, SOS message), 16dp FAB and send button, 20dp bottom-sheet top corners. The question bubble is 16dp with a 4dp tail corner bottom-end.

Compose `Shapes`: extraSmall 6dp, small 8dp, medium 12dp, large 16dp, extraLarge 20dp; card 14dp as a named `RoundedCornerShape(14.dp)`.

Borders carry meaning by weight: 2dp Ink opens a section or frames the SOS message; 1.5dp Ink outlines what you tap; 1.5dp Ink 3 outlines quiet inputs; 1.5dp dashed Ink 3 marks pending (the re-check note); 1dp dashed Ink 3 marks not-yet (coming-soon modes); 1dp Rule divides.

## Components

### Buttons
Big, plain, filled or ink-outlined; the label always pairs with a Material Symbols Rounded icon at 22dp.
- **Shape:** 12dp corners.
- **Primary:** Moss fill, white label (Label Large), 56dp tall, full width. Promoted to 64dp/19sp for the one action that ends a flow ("Open in Messages").
- **Alarm:** Alarm Red fill, white label, 64dp, 19sp. One per screen: "Start triage" on Home, "Draft SOS" at the end of triage.
- **Outline:** Paper with a 1.5dp Ink border and Ink label, 56dp. **Outline Danger** uses Alarm Red for border and label ("Call 911").
- **Text (app bar):** "Draft SOS" in Alarm Red with an icon at the end of the triage top bar. It must keep a 56dp touch target.
- **Pressed / Focus:** not specified in the design; use Material ripple in the content colour and a 2dp Ink focus outline offset 2dp.

### Chips
- **Signal chip:** 34dp, 8dp corners, 1.5dp Ink border, signal icon in Ink 3 and "No signal" in 14sp/700. Lives at the end of every top app bar. It is a status, not a button.
- **Quick-ask chips:** 56dp, 8dp corners, 1.5dp Ink 3 border, icon plus Label Medium ("Water nearby?").
- **Condition tags (filter):** 56dp; unselected Ink 3 border and Ink 2 label; selected Ink fill, Paper label, leading check.
- **Map chips:** 36dp, paper, Rule border, shadow, informational ("Sunset in 1 h 10 min", "On the trail").

### Cards / Containers
- **Corner Style:** 14dp.
- **Background:** Paper.
- **Shadow Strategy:** none (see Elevation).
- **Border:** 1.5dp Ink on the trip card and triage options; 2dp Ink on the SOS message.
- **Internal Padding:** 16dp; facts rows divided by hairlines inside the card.

### Inputs / Fields
- **Style:** 56dp, 12dp corners, 1.5dp Ink 3 outline, Body Large placeholder in Ink 3. Steppers are 56dp square outlined buttons either side of a 20sp tabular value.
- **Focus:** not drawn; use an Ink 2dp outline (Material outlined text field, focused colour Ink, not green).
- **Error / Disabled:** not drawn. An over-length SOS draft is caught in code before it reaches the field.

### Navigation
Material 3 navigation bar, 80dp, Paper with a 1dp Rule top hairline. Inactive: outline icon, 12sp/500 Ink 2. Active: filled icon in Forest (Moss in dark) on a 64x32dp Green Tint pill, 12sp/700 Ink. Top app bar: 60dp, back arrow at start with a 56dp touch target, Title Medium, signal chip at end.

### Urgency Scale (signature)
Three equal steps, 12dp tall, 4dp apart, 3dp corners. Empty steps are a 1.5dp Ink 3 outline. Low fills step 1 in Moss; Moderate fills steps 1–2 in Signal Amber with Amber Ink edges; High fills all three in Alarm Red. Labels Low / Moderate / High sit beneath in 13sp; the active one is 800 Ink (Alarm Red at High). Above it: "Urgency" 15sp/700 Ink 2 then the level word in Headline Small, and the step or "Result" at the end. The block is framed by a 2dp Ink rule above and a hairline below, and stays on every triage screen. Urgency is decided in code, never by the model.

**Confidence mark (mini scale):** the same three steps at 10dp, filled in Ink not colour, followed by the word (low / medium / high). Confidence is not urgency, so it never borrows amber or red.

### Provenance Stamp (signature)
An 8dp Moss dot (or a filled check at 18dp for status) followed by Label Small Moss text: where, then " · " and the time in tabular figures. Wording is plain and fixed: "On this phone", "Read on this phone", "Decided on this phone", "Drafted on this phone", "Checked online", "Re-checked online"; status forms "AI ready on this phone" and "Offline ready · saved 08:10". It sits under every AI answer, verdict and draft, after a hairline. No model names, no emoji, no latency in the user UI.

**Re-check note:** when an answer is unsure, a 1.5dp dashed Ink 3 box (10dp corners) with a history icon: "**Will re-check online** when you have signal."

### Escalation Line
Red Tint container, 12dp corners, filled `emergency` icon in Alarm Red, bold lead ("Call 911 now", "Get help now.") then the condition in Body Medium Ink. Present on every triage screen and never removed. The disclaimer footer ("Guidance only — not a diagnosis. Call emergency services if in doubt.", bold first sentence) and the named source sit beneath it. The emergency number comes from the trip pack.

### Triage Option
68dp minimum, 14dp corners, 1.5dp Ink outline, Title Small label, trailing chevron in Ink 2, 10dp apart. One question per screen, three answers.

### SOS Message
2dp Ink frame, 14dp corners; message text 18sp/500 with coordinates in Mono on a Green Tint highlight; a hairline then the stamp at start and the "131 / 160" count with a Moss check at end. Coordinates show five decimals.

### Map
Paper base, contours in `map-contour-minor` (0.8) and `map-contour-index` (1.3), water in `map-water` with `map-water-edge`. The route has a 10dp white casing; ahead is Moss 5.5dp; walked is Fern 5dp at 55%; a hazard stretch is `map-hazard-line` dashed 7/5 (3.9:1 on white, where Signal Amber would be 2.1:1). Other trails are Ink 3-grey dashed. Peaks are a small Ink triangle with a 12sp/700 name and 11sp elevation, haloed white. Hazard tag: Signal Amber fill, Amber Ink border, Ink text, filled warning icon. GPS: Forest dot with a 4dp white ring, translucent Moss heading cone and accuracy ring. Scale bar and "© OpenStreetMap contributors" text at bottom start; no MapLibre logo. No animation on the map screen.

### Logo and Splash
The mark is four signal bars at zero: outlined rounded bars, rising left to right. Launcher icon: white 3.2-unit outlines on Forest, adaptive 108dp grid, bars inside the 66dp safe zone. Wordmark: "ZeroBars AI" in 800, -0.02em, Ink with "AI" in Moss; the name is always the full "ZeroBars AI". Splash on Paper: four filled Forest bars fall away right to left, 120ms apart (drop easing `cubic-bezier(.55,0,.75,.2)`, 26dp down with fade), leaving the outlines at zero by 480ms; the name wipes in from the start with `cubic-bezier(.16,1,.3,1)`, complete by 900ms. Under one second total, played once. With Remove animations on, show the final frame (outlines plus name) at once. No third-party logos anywhere.

### Motion
Gentle and rare. The design specifies only the splash; everything else uses Material defaults (fade-through between destinations, standard easing) and cuts instantly under Remove animations.

## Do's and Don'ts

### Do:
- **Do** open every section with a 2dp Ink rule and divide fields with 1dp Rule hairlines.
- **Do** show urgency with all three: filled-step count, the word, and the colour.
- **Do** stamp every AI answer, verdict and draft with where it was made and the time ("On this phone · 15:04").
- **Do** keep every touch target at least 56dp, and the alarm action at 64dp.
- **Do** set every number in tabular figures, and coordinates in Atkinson Hyperlegible Mono to five decimals.
- **Do** keep the escalation line, the disclaimer and the named source on every triage screen.
- **Do** use Ink, not white, on filled red and green in the dark theme.
- **Do** use Material Symbols Rounded for icons, filled for the active or status state.

### Don't:
- **Don't** use a photo hero, rounded green cards, gradient washes or badges.
- **Don't** use amber or red for anything but urgency and hazards, and never as the only signal.
- **Don't** fill cards with green or give content cards shadows.
- **Don't** show model names, emoji badges or latency in the user UI.
- **Don't** enable Dynamic Color.
- **Don't** show third-party logos or trademarks; map attribution is text only.
- **Don't** animate the map screen, or loop the splash.

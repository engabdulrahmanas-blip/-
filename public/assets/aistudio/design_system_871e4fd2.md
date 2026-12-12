---
name: "ميزانيتي الذكية — Design System"
description: "Luxury fintech minimalism in strict RTL Arabic with Material 3 Expressive warmth, crisp tabular numerals, and multi-currency clarity."
---

## Overview

**ميزانيتي الذكية** (Smart Multi-Currency Finance Tracker) embodies **calm financial confidence**. Designed for daily 5-second expense logging across USD, TRY, and SYP, the interface pairs generous warm-ivory whitespace with crisp white cards, hairline borders, and soft squircle iconography. The aesthetic is luxury fintech minimalism—tactile, breathable, and unhurried—avoiding visual noise or heavy shadows in favor of clear typographic hierarchy and intentional color accents.

- **Layout Direction:** Strict Right-to-Left (`dir="rtl"` `lang="ar"`) across all navigation, cards, and flows, while isolating currency figures, exchange amounts, and percentages in `dir="ltr"` with `tabular-nums`.
- **Theme Polarity:** Light mode default, anchored on warm soft ivory (`#F7F8F5`) and pure white (`#FFFFFF`) card surfaces.

## Colors

The palette pairs a grounding **Deep Emerald Teal** (`#0E7C5B`) primary with a restrained **Warm Refined Gold** (`#D99B26`) secondary accent. Text relies on **Deep Charcoal Ink** (`#12201B`) and **Muted Slate** (`#64746E`) to maintain calm legibility without harsh pure-black contrast. Semantic tones (`safe`, `warning`, `danger`) are reserved strictly for budget health and status indicators.

```yaml
colors:
  primary: "#0E7C5B"
  on-primary: "#FFFFFF"
  primary-deep: "#00513A"
  primary-container: "#E3F5ED"
  on-primary-container: "#003827"
  secondary: "#D99B26"
  on-secondary: "#281900"
  secondary-container: "#FFEEDA"
  on-secondary-container: "#432C00"
  surface: "#F7F8F5"
  surface-card: "#FFFFFF"
  surface-container: "#EFF3F0"
  on-surface: "#12201B"
  on-surface-muted: "#64746E"
  outline-subtle: "#E6EBE8"
  safe: "#00885D"
  on-safe: "#060606"
  safe-container: "#E3F5ED"
  on-safe-container: "#003824"
  warning: "#CA8100"
  on-warning: "#2A2A2A"
  warning-container: "#FFEEDE"
  on-warning-container: "#472A00"
  danger: "#DD3739"
  on-danger: "#060606"
  danger-container: "#FFEDEB"
  on-danger-container: "#68000A"
```

## Typography

Arabic headings use **Cairo** for geometric poise and modern clarity, while body copy and labels use **IBM Plex Sans Arabic** for effortless mobile scannability. All currency figures, percentages, and metrics use **Plus Jakarta Sans** with `tabular-nums` so multi-currency columns align cleanly.

Icons: Material Symbols Rounded

```yaml
typography:
  display-lg:
    fontFamily: "Cairo"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 44px
  display-lg-mobile:
    fontFamily: "Cairo"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 38px
  headline-lg:
    fontFamily: "Cairo"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 36px
  headline-lg-mobile:
    fontFamily: "Cairo"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 30px
  title-lg:
    fontFamily: "Cairo"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 26px
  title-md:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 22px
  body-md:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 22px
  body-sm:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 18px
  label-lg:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
  label-md:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
  label-sm:
    fontFamily: "IBM Plex Sans Arabic"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
  numeric-xl:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 42px
    fontFeature: '"tnum" 1'
  numeric-xl-mobile:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 38px
    fontFeature: '"tnum" 1'
  numeric-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 26px
    fontFeature: '"tnum" 1'
  numeric-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 20px
    fontFeature: '"tnum" 1'
  numeric-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    fontFeature: '"tnum" 1'
```

## Layout & Spacing

A single-column mobile fluid grid (`max-w-md` centered, `16px` horizontal page padding) with an `8px` base rhythm (`4px` micro-step). Generous `16px`–`20px` internal card padding and `14px`–`16px` vertical gaps between cards keep the dashboard breathable.

```yaml
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 20px
  2xl: 24px
  3xl: 32px
```

## Elevation & Depth

Hierarchy relies on **tonal surface separation** and **hairline borders** (`1px solid #E6EBE8`) rather than drop shadows. Cards sit cleanly on the warm ivory `#F7F8F5` canvas. Only the floating action button and bottom navigation bar use a whisper-soft, ultra-diffused ambient shadow (`0 8px 24px rgba(18, 32, 27, 0.06)`) to float above scrolling content. The Hero Wealth Card uses a serene directional gradient from `#0E7C5B` to `#00513A` with a subtle warm gold radial accent (`rgba(217, 155, 38, 0.16)`).

## Shapes

Material 3 Expressive soft geometry: primary cards use `24px` (`24dp`) corners, nested tiles and squircle icon badges use `14px`–`16px` corners, and pills/toggles/FAB use full pill radii.

```yaml
rounded:
  sm: 8px
  md: 14px
  lg: 20px
  xl: 24px
  2xl: 26px
  full: 9999px
```

## Motion & Micro-interaction

Interactions feel calm, immediate, and tactile. Tab switches, chip selections, and quick-entry confirmations respond within `150ms` using `cubic-bezier(0.2, 0, 0, 1)`. Nothing loops or pulses; all transitions respect `prefers-reduced-motion`.

```yaml
motion:
  state-change:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

- **Tone:** Warm, reassuring, clear, and concise Arabic—never robotic or alarmist.
- **Terminology:** Consistent domain terms: "سيولة متاحة" (Available Cash/Liquidity), "المخبأ والادخار" (Stash & Savings), "آمن يومياً" (Daily Safe Spend), "مصروف الشهر" (Monthly Spend).
- **Numbers & Currencies:** Always display amounts with `tabular-nums` in LTR (`$2,480.50`, `₺14,250`, `425,000 ل.س`) so digits and symbols never reorder awkwardly inside RTL sentences.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`

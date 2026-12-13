---
name: "CivicX Design System"
description: "Tactile civic-tech design system pairing Olive Slate, Burnt Sienna, and warm limestone surfaces for verified civic action and moderation."
---

## Overview

CivicX is a gamified civic-engagement platform that rewards verified recycling, cleanup missions, and environmental stewardship with CivicCoins, reputation, and CivicCards. The visual language balances municipal trustworthiness with modern consumer warmth: warm mineral surfaces (`#F9F9F7`), grounded Olive Slate primary actions (`#163328` / `#2D4A3E`), and energetic Burnt Sienna highlights (`#AC3400`) reserved for rewards, streaks, and primary calls to action.

Designed for both on-the-go citizens using a mobile-first interface and municipal moderators operating a desktop console, the system prioritizes effortless scannability, clear verification feedback, and zero visual clutter.

## Colors

The palette pairs a deep Olive Slate primary with a Burnt Sienna secondary accent over warm limestone-tinted neutral surfaces. Status colors (`success`, `warning`, `error`) are strictly reserved for verification outcomes, cooldown/daily-cap alerts, and fraud/error states—never decorative use.

```yaml
colors:
  success: "#146C43"
  on-success: "#FFFFFF"
  success-container: "#D1F2E1"
  on-success-container: "#0A3622"
  warning: "#B45309"
  on-warning: "#FFFFFF"
  warning-container: "#FEF3C7"
  on-warning-container: "#78350F"
  tier-silver: "#64748B"
  tier-gold: "#B45309"
  tier-diamond: "#0F766E"
  light:
    primary: "#163328"
    on-primary: "#FFFFFF"
    primary-container: "#2D4A3E"
    on-primary-container: "#D7F8E7"
    secondary: "#AC3400"
    on-secondary: "#FFFFFF"
    secondary-container: "#FFDBD0"
    on-secondary-container: "#5D1800"
    tertiary: "#452524"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#FFDAD7"
    on-tertiary-container: "#2F1312"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F9F9F7"
    on-background: "#1A1C1B"
    surface: "#F9F9F7"
    surface-dim: "#DADAD8"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F4F4F2"
    surface-container: "#EEEEEC"
    surface-container-high: "#E8E8E6"
    surface-container-highest: "#E2E3E1"
    on-surface: "#1A1C1B"
    surface-variant: "#DDE4DF"
    on-surface-variant: "#424844"
    outline: "#6E7470"
    outline-variant: "#C1C8C3"
    inverse-surface: "#2F3130"
    inverse-on-surface: "#F1F1EF"
    inverse-primary: "#ADCEBE"
  dark:
    primary: "#ADCEBE"
    on-primary: "#19362B"
    primary-container: "#2D4A3E"
    on-primary-container: "#D7F8E7"
    secondary: "#FFB59D"
    on-secondary: "#5D1800"
    secondary-container: "#832600"
    on-secondary-container: "#FFDBD0"
    tertiary: "#ECBBB7"
    on-tertiary: "#472826"
    tertiary-container: "#5E3B39"
    on-tertiary-container: "#FFDAD7"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#121413"
    on-background: "#E2E3E1"
    surface: "#121413"
    surface-dim: "#121413"
    surface-bright: "#383A38"
    surface-container-lowest: "#0D0F0E"
    surface-container-low: "#1A1C1B"
    surface-container: "#1E201F"
    surface-container-high: "#282A29"
    surface-container-highest: "#333534"
    on-surface: "#E2E3E1"
    surface-variant: "#424844"
    on-surface-variant: "#C1C8C3"
    outline: "#8B928E"
    outline-variant: "#424844"
    inverse-surface: "#E2E3E1"
    inverse-on-surface: "#2F3130"
    inverse-primary: "#476558"
```

## Typography

CivicX uses **Space Grotesk** for display and headline levels, **DM Sans** for body copy and UI labels, and **IBM Plex Mono** for CivicIDs, timestamps, bin codes, and tabular coin balances. All numeric metrics, coin values, and ranks use `tabular-nums`.

```yaml
typography:
  display-lg:
    fontFamily: "Space Grotesk"
    fontSize: 40px
    fontWeight: 700
    lineHeight: 48px
    letterSpacing: -0.75px
  display-lg-mobile:
    fontFamily: "Space Grotesk"
    fontSize: 30px
    fontWeight: 700
    lineHeight: 36px
    letterSpacing: -0.5px
  headline-lg:
    fontFamily: "Space Grotesk"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.4px
  headline-md:
    fontFamily: "Space Grotesk"
    fontSize: 22px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.25px
  headline-sm:
    fontFamily: "Space Grotesk"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "DM Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
  body-lg:
    fontFamily: "DM Sans"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
  body-md:
    fontFamily: "DM Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
  body-sm:
    fontFamily: "DM Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
  label-lg:
    fontFamily: "DM Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
  label-md:
    fontFamily: "DM Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
  label-sm:
    fontFamily: "DM Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-md:
    fontFamily: "IBM Plex Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
  mono-sm:
    fontFamily: "IBM Plex Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
```

## Layout & Spacing

Mobile screens use a single-column fluid layout (`390px` target width) with `16px` horizontal page gutters and a persistent bottom navigation bar (`68px` height + safe padding). The desktop Admin Console uses a fixed left sidebar (`240px`) paired with a fluid `12-column` main workspace (`max-width: 1280px`) and `24px` gutters. Spacing follows a strict `4px` / `8px` grid.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 40px
  page-margin: 16px
```

## Elevation & Depth

Hierarchy relies on **tonal surface layering** (`surface` -> `surface-container-low` -> `surface-container-lowest`) paired with subtle `1px` `outline-variant` hairlines rather than heavy drop shadows. Floating navigation docks and modal sheets use a soft ambient shadow (`0 8px 24px rgba(26, 28, 27, 0.08)`).

## Shapes

Tactile, approachable geometry: `16px` (`lg`) for primary cards and CivicCards, `12px` (`md`) for buttons and form inputs, `8px` (`DEFAULT`) for compact list rows and badges, and `9999px` (`full`) for filter chips, pills, and avatars.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp and purposeful. Button presses and filter chip toggles respond in `120ms`, while bottom sheets, verification confirmations, and CivicCard flips decelerate smoothly over `240ms`. Decorative looping animations are avoided.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 160ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Encouraging, clear, and civic-minded—never preachy or robotic. Confirm actions with concrete impact ("+15 CivicCoins credited for Plastic bottle deposit at Oak Park Bin #14").
- **Capitalisation:** Sentence case for headings, buttons, and navigation labels; Title Case only for proper product nouns (`CivicX`, `CivicCoins`, `CivicScore`, `CivicCard`, `CivicBin`, `CivicID`).
- **Button labels:** Action-oriented verb phrases (`Scan Waste Item`, `Verify Bin Deposit`, `Redeem 250 Coins`, `Approve Report`).
- **Numbers & dates:** Comma-separated integers (`1,450 CivicCoins`), 24h/short relative timestamps (`2m ago`, `Today, 09:42`), and metric distances (`120 m`, `0.4 km`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`

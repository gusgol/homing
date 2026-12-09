---
name: "Homing — Design System"
description: "Warm, editorial, and calm design system for Homing, a collaborative real-estate discovery mobile app in Brazilian Portuguese."
---

## Overview

Homing is a shared real-estate discovery and apartment-hunting companion for couples, families, and housemates searching for their next home. The visual identity blends the warmth of a contemporary lifestyle publication with the clarity of a well-crafted personal workspace.

- **Brand Personality:** Warm, welcoming, calm, organized, trustworthy, and quietly smart—never a generic dashboard, an aggressive real-estate portal, or a chatbot.
- **Target Audience:** Couples, families, and co-buyers in Brazil (starting in Porto Alegre, RS) collecting listings from fragmented channels and evaluating them together.
- **Design Style:** Contemporary editorial minimalism—warm off-white surfaces, deep forest-green ink and accents, generous breathing room, crisp numeric hierarchy for prices, and photography-first property cards.

## Colors

The palette pairs a deep forest-green primary (`#023727` / `#1F4E3D`) with warm off-white surfaces (`#F9FAF6`) and subtle warm terracotta-umber tertiary accents (`#4D2320`). Dark mode uses deep forest-charcoal surfaces (`#111412`) with soft sage-mint primary accents (`#A0D1BB`).

- **Primary:** Deep forest green for primary actions, active navigation states, and selected map pins.
- **Secondary:** Muted sage-slate for secondary actions, filter chips, and calm metadata containers.
- **Tertiary:** Warm earth/terracotta for personal ratings, subtle highlights, and collaborative warmth.
- **Surfaces:** Warm off-white (`#F9FAF6`) ground with pure white (`#FFFFFF`) elevated cards and tonal surface containers (`#F3F4F1` to `#E2E3E0`).

```yaml
colors:
  accent-warm: "#B86B43"
  success: "#1F6F4A"
  warning: "#9A5B13"
  light:
    primary: "#023727"
    on-primary: "#FFFFFF"
    primary-container: "#1F4E3D"
    on-primary-container: "#D8F3E5"
    secondary: "#50625A"
    on-secondary: "#FFFFFF"
    secondary-container: "#D0E4D9"
    on-secondary-container: "#23342C"
    tertiary: "#4D2320"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#683935"
    on-tertiary-container: "#FFDAD6"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F9FAF6"
    on-background: "#1A1C1B"
    surface: "#F9FAF6"
    surface-dim: "#D9DAD7"
    surface-bright: "#F9FAF6"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F3F4F1"
    surface-container: "#EDEEEB"
    surface-container-high: "#E7E8E5"
    surface-container-highest: "#E2E3E0"
    on-surface: "#1A1C1B"
    surface-variant: "#DCE5DE"
    on-surface-variant: "#414944"
    outline: "#717974"
    outline-variant: "#C0C8C3"
    inverse-surface: "#2E312F"
    inverse-on-surface: "#F0F1EE"
    inverse-primary: "#A0D1BB"
  dark:
    primary: "#A0D1BB"
    on-primary: "#033828"
    primary-container: "#1F4E3D"
    on-primary-container: "#D8F3E5"
    secondary: "#B7CBC0"
    on-secondary: "#23342C"
    secondary-container: "#394B42"
    on-secondary-container: "#D3E7DC"
    tertiary: "#F9B6B0"
    on-tertiary: "#4E2421"
    tertiary-container: "#683935"
    on-tertiary-container: "#FFDAD6"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#111412"
    on-background: "#E2E3E0"
    surface: "#111412"
    surface-dim: "#111412"
    surface-bright: "#373A38"
    surface-container-lowest: "#0C0F0D"
    surface-container-low: "#1A1C1B"
    surface-container: "#1E201F"
    surface-container-high: "#282B29"
    surface-container-highest: "#333533"
    on-surface: "#E2E3E0"
    surface-variant: "#414944"
    on-surface-variant: "#C0C8C3"
    outline: "#8A938D"
    outline-variant: "#414944"
    inverse-surface: "#E2E3E0"
    inverse-on-surface: "#2E312F"
    inverse-primary: "#396755"
```

## Typography

Homing uses a clean, modern sans-serif pairing: **Rubik** for expressive, approachable headlines and prominent property prices, paired with **Plus Jakarta Sans** for crisp, legible UI copy and metadata, and **Spline Sans Mono** for URLs and technical reference strings. Currency figures (`R$ 1.250.000`) and property metrics (`112 m²`) always use `tabular-nums` for effortless scanning.

```yaml
typography:
  display-lg:
    fontFamily: "Rubik"
    fontSize: 40px
    fontWeight: 600
    lineHeight: 46px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Rubik"
    fontSize: 30px
    fontWeight: 600
    lineHeight: 36px
    letterSpacing: -0.4px
  headline-lg:
    fontFamily: "Rubik"
    fontSize: 34px
    fontWeight: 600
    lineHeight: 40px
    letterSpacing: -0.3px
  headline-lg-mobile:
    fontFamily: "Rubik"
    fontSize: 26px
    fontWeight: 600
    lineHeight: 32px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Rubik"
    fontSize: 22px
    fontWeight: 500
    lineHeight: 28px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Rubik"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.1px
  title-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Plus Jakarta Sans"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.2px
  mono-sm:
    fontFamily: "Spline Sans Mono"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Homing is designed mobile-first (`390px` viewport width) for Compose Multiplatform on Android and iOS, respecting top safe areas and bottom navigation bars. Content uses a 4-column fluid grid with `20px` horizontal page margins and an `8px` base rhythm (`4px` half-step for micro-spacing).

- **Mobile (`< 600px`):** Single-column editorial feed, `20px` page margins, `16px` card gaps, `80px` bottom clearance above the persistent 3-tab bottom navigation (`Buscas`, `Mapa`, `Perfil`).
- **Tablet / Desktop (`>= 600px`):** Centered `max-w-2xl` or 2-column property grid with `24px` gutters.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 40px
  page-margin: 20px
```

## Elevation & Depth

Homing uses **tonal layering** paired with **restrained ambient shadows** and subtle `1px` `outline-variant` borders only where cards sit on matching off-white grounds.

- Primary property cards sit on `surface-container-lowest` (`#FFFFFF`) over `surface` (`#F9FAF6`) with a soft ambient shadow (`0 2px 12px rgba(2, 55, 39, 0.05)`) and hairline border (`outline-variant` at 50% opacity).
- Avoid heavy drop shadows, glassmorphism blurs, or decorative accent stripes.

## Shapes

Rounded corners communicate warmth and approachability while staying structured. Nested elements step down their radius (`outer - padding`).

```yaml
rounded:
  sm: 6px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is calm, tactile, and purposeful—never flashy or bouncy.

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

All user-facing copy is in natural, warm **Brazilian Portuguese (pt-BR)**.

- **Tone of voice:** Calm, helpful, human, and clear ("Salve aqui e deixe o Homing organizar as informações para você"). Never robotic, pushy, or overly formal.
- **Capitalisation:** Sentence case for all headings, buttons, chips, and navigation labels (`Nosso próximo apartamento`, `Salvar imóvel`, `Quero visitar`).
- **Terminology:** Always use *Busca* (workspace), *Imóvel* (property), *Participante* (collaborator), *Condomínio*, *IPTU*, *Dormitórios*, *Suítes*, *Vagas*, *Área privativa*.
- **Numbers & Units:** Currency as `R$ 1.250.000`, monthly fees as `R$ 850/mês`, area as `112 m²`, relative time in pt-BR (`Atualizada há 2 horas`).

## Components

> **Not in the repository yet:** the HTML sticker sheets below were not supplied with this spec. Until they
> are added under `docs/design/components/`, build components from Material 3 with this document's tokens and
> ask before inventing new visual patterns.

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`

## Implementation (Compose Multiplatform)

This document is the source of truth. The code in `:core:designsystem` (`com.gusgol.homing.core.designsystem.theme`) implements it; change this document first, then the code and `ThemeTest`.

| Spec | Code |
|---|---|
| Colors `light` / `dark` | `MaterialTheme.colorScheme` (all Material 3 roles, incl. surface containers) |
| `accent-warm`, `success`, `warning` | `HomingTheme.extendedColors` (same value in both modes for now) |
| Typography roles | `MaterialTheme.typography`: display-lg → `displayLarge`, headline-lg → `headlineLarge`, headline-md → `headlineMedium`, title-lg → `titleLarge`, title-md → `titleMedium`, body-lg → `bodyLarge`, body-md → `bodyMedium`, label-lg/md/sm → `labelLarge/Medium/Small`. Phones (< 600dp) get the `-mobile` sizes automatically |
| `mono-sm` | `HomingTheme.extendedTypography.monoSmall` |
| `tabular-nums` | `TextStyle.tabularNumbers()` |
| Spacing | `HomingTheme.spacing` (`gutterXs…gutterXl`, `section`, `pageMargin`, `cardGap`, `bottomBarClearance`) |
| Rounded | `MaterialTheme.shapes`: sm → `extraSmall`, DEFAULT → `small`, md → `medium`, lg → `large`, xl → `extraLarge`; full → `CircleShape` |
| Elevation | `Modifier.homingCardShadow(shape)` + `outlineVariant` hairline at 50% alpha |
| Motion | `HomingTheme.motion.stateChange() / surfaceEnter() / surfaceExit()` |
| Breakpoint 600px | `HomingBreakpoints.Expanded` |
| Brand mark | `HomingWordmark` renders the Figma house mark at 20dp in the theme primary color |
| Form controls | `HomingFormField` pairs a label-medium caption with body-medium input and a medium outline. `PrimaryActionButton` and `SecondaryActionButton` use a 52dp minimum height and pill shape. |
| Search and listing cards | `MediaCard` clips the full-width media region to the outer corners. It uses a 1.9:1 cover up to 200dp tall and a tonal surface when no image is available. |
| Status | `HomingBadge` uses label-medium type on a pill. Every listing status carries a text label. |
| Fonts | Bundled TTFs (SIL OFL, licenses in `core/designsystem/licenses/`): Rubik 500/600, Plus Jakarta Sans 400/500/600, Spline Sans Mono 400 |

Spec px values map 1:1 to dp (layout) and sp (text).

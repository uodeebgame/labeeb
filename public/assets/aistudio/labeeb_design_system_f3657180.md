---
name: "Labeeb — Arabic Riddles"
description: "Lantern-lit Arab Diwan 2.5D Game World design system for Labeeb: Arabic Riddles."
colors:
  surface: '#0e2226'
  surface-dim: '#09171a'
  surface-bright: '#163238'
  surface-container-lowest: '#0b1b1e'
  surface-container-low: '#142c31'
  surface-container: '#1b3a40'
  surface-container-high: '#23474f'
  surface-container-highest: '#2c5660'
  on-surface: '#f0f7f4'
  on-surface-variant: '#b8d0cb'
  inverse-surface: '#fdf6e3'
  inverse-on-surface: '#2a1d0d'
  board: '#fdf6e3'
  on-board: '#2a1d0d'
  board-dim: '#f3e5c3'
  on-board-dim: '#4a3216'
  board-border: '#8c5e2a'
  on-board-border: '#ffffff'
  outline: '#5b827d'
  outline-variant: '#2f5358'
  primary: '#007a6e'
  on-primary: '#ffffff'
  primary-container: '#00a896'
  on-primary-container: '#042420'
  inverse-primary: '#6bd8cb'
  secondary: '#b45309'
  on-secondary: '#ffffff'
  secondary-container: '#fbbf24'
  on-secondary-container: '#3b2100'
  tertiary: '#dc2626'
  on-tertiary: '#ffffff'
  tertiary-container: '#fca5a5'
  on-tertiary-container: '#450a0a'
  success: '#16a34a'
  on-success: '#272727'
  error: '#f87171'
  on-error: '#450a0a'
  error-container: '#7f1d1d'
  on-error-container: '#fee2e2'
typography:
  headline-xl:
    fontFamily: "Noto Kufi Arabic"
    fontSize: 32px
    fontWeight: 800
    lineHeight: 42px
  headline-lg:
    fontFamily: "Noto Kufi Arabic"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 34px
  headline-lg-mobile:
    fontFamily: "Noto Kufi Arabic"
    fontSize: 20px
    fontWeight: 700
    lineHeight: 28px
  body-lg:
    fontFamily: "Noto Kufi Arabic"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
  label-lg:
    fontFamily: "Noto Kufi Arabic"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
  label-sm:
    fontFamily: "Roboto"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 16px
dark:
  surface: '#14181f'
  surface-dim: '#2a3038'
  surface-bright: '#14181f'
  surface-container-lowest: '#10141a'
  surface-container-low: '#1a2029'
  surface-container: '#1f2731'
  surface-container-high: '#28323d'
  surface-container-highest: '#323d49'
  on-surface: '#e8edf3'
  on-surface-variant: '#b8c2cd'
  inverse-surface: '#e8edf3'
  inverse-on-surface: '#1a2029'
  outline: '#5a6673'
  outline-variant: '#3d4750'
  primary: '#4db8b0'
  on-primary: '#0b1a17'
  primary-container: '#3aa79f'
  on-primary-container: '#eafffc'
  inverse-primary: '#6bd8cb'
  secondary: '#e6b34a'
  on-secondary: '#241703'
  secondary-container: '#d99a35'
  on-secondary-container: '#2a1700'
  tertiary: '#e05a5a'
  on-tertiary: '#1c0505'
  tertiary-container: '#c94a4a'
  on-tertiary-container: '#2b0d0d'
  success: '#22c55e'
  on-success: '#052e16'
  error: '#f28b82'
  on-error: '#1c0505'
  error-container: '#5c1f1f'
  on-error-container: '#ffd7d2'
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  xs: 4px
  sm: 8px
  md: 16px
  lg: 24px
  xl: 32px
motion:
  state-change:
    duration: 150ms
    timingFunction: ease-out
  celebration:
    duration: 400ms
    timingFunction: cubic-bezier(0.23,1,0.32,1)
---

# DESIGN.md — Design System (v2.0 Labeeb Mascot System)

> Authoritative design source for **لبيب: ألغاز وأمثال (`Labeeb: Arabic Riddles`)**, package `com.mohammadallam.algzfmthl`.

## 1. Brand, Mascot & Style

- **Product & Mascot:** **لبيب (Labeeb)** is a bespectacled deep-teal cartoon owl mascot who guides players through 180 Arabic proverb, synonym, opposite, and choice riddles.
- **Aesthetic Direction:** **Tactile 2.5D Cartoon** — chunky buttons with 4dp bottom bevels, solid ink outlines, layered shadows instead of hairlines, press feedback (`translateY(4dp)` + `scale(0.97)`).
- **Language & Directionality:** Arabic-first (`dir="rtl"`), with `en-US` secondary listing.

## 2. Labeeb Character State Matrix (5 Animated States)

1. **`labeeb_idle`:** Slow breathing (2s loop) + occasional blink beside the question card.
2. **`labeeb_hint`:** Taps glasses with a gold sparkle (`300ms`) when **"اسأل لبيب"** is triggered.
3. **`labeeb_win`:** Wing flap + jump + confetti burst (`300–500ms`) on `WellDone` and correct answers.
4. **`labeeb_retry`:** Gentle head tilt + `200ms` horizontal shake on wrong answers with warm dialect micro-copy.
5. **`labeeb_streak`:** Subtle gold halo (`#FEA619`) around Labeeb after 3 consecutive correct answers (+5 bonus coins/level).

## 3. Voice & Dialect Matrix

- **MSA (UI Controls & Headers):** `الألغاز` · `المتجر` · `اسأل لبيب` · `الإعدادات` · `المستوى التالي`
- **Warm Dialect (Labeeb Feedback Bubble):** `"عاش! إجابة صح"` · `"شاطر يا بطل!"` · `"قرّبت، جرّب تاني"` · `"لبيب مجهّزلك تلميح!"`

## 4. Typography & Color Tokens

- **Font stack:** `"Noto Kufi Arabic", Roboto, sans-serif` (Roboto for `tabular-nums` coins/level counters).
- **Do's & Don'ts:**
  - Do set `dir="rtl"` on `<html>` for all Arabic screens.
  - Do use `tabular-nums` for all coin, streak, and level numbers.
  - Do not use `backdrop-blur` or glassmorphism; use solid tactile surfaces with 2.5D bevels.
  - Do not use arbitrary hex colors or generic Tailwind classes in screens.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`

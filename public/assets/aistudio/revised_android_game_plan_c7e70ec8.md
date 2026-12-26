# Revised & Improved Android Game Plan — "لغز في مثل" (Loghz Fi Mathal)

**Package:** `com.mohammadallam.algzfmthl` · **Studio:** Egyphs Entertainment · **Platform:** Android (Kotlin + Jetpack Compose, `minSdk 21` / `targetSdk 36`)

This plan audits the current **Product Strategy Document (`PSD.md`)** and **Design System (`DESIGN.md`)**, resolves their technical/design contradictions, and lays out an improved, Play-ready roadmap for v1.0 and v1.1.

---

## 1. Critical Audit: Gaps & Contradictions Found

| Area | Current State in `PSD.md` / `DESIGN.md` | Impact / Risk | Recommended Fix |
|---|---|---|---|
| **Missing Distractors (29 Levels)** | `ما المرادف` (19) and `ما المقابل` (10) have no distractor options in `config.json`. | **16% of levels are unplayable** out of the box. | Author 3 plausible Arabic distractors per level + add a build-time JSON validator. Fallback: letter-tile input if distractors are absent. |
| **4 Identical Image Slots** | Every level's `images[4]` points to the **same** 512×512 image ID. | Rendering 4 identical tiles wastes space and misleads players expecting 4 distinct clues. | Render **1 hero illustration card** when all 4 slots match; reserve the 2×2 grid only for levels with distinct multi-image clues. |
| **Ad Policy Contradiction** | `config.json` lists `adsLevels: [2, 5, 7]` and `bannerScreens`, while `PSD.md §4` forbids banners/interstitials. | Risk of accidental interstitials/banners hurting retention & Play Store ratings. | Remove `bannerScreens` and automatic `adsLevels` triggers. Keep **opt-in rewarded ads only** (`+1 Hint`, `Double Coins`, `Free Coins`). |
| **Shop vs. IAP Mismatch** | `shop.offers` `[100, 250, 750, 200, 500]` is unsorted and doesn't match Billing SKUs `[350, 750, 2000, 4500]`. | Confusing storefront pricing and dead buttons (`survey` / `shareSocial`). | Unify Shop around the **4 real Play Billing SKUs** (`2258798_coins1..4`) + `2258798_noads` + 1 Rewarded Video card. |
| **Multi-Word & Arabic Normalization** | 7 answers are multi-word/repeated (`على على`, `في في`); Arabic hamza/taa marbuta variants (`أ/ا`, `ى/ي`, `ة/ه`) aren't specified. | False negatives frustrate players on valid Arabic spellings. | Add Arabic orthographic normalization on submit + clear word-gap spacers in the answer slot row. |
| **Duplicate Answers (29/180)** | 151 unique answers across 180 levels. | Players see repeated answers too close together. | Re-sequence `levels[]` so duplicate answers are spaced **25+ levels apart**. |
| **Asset & Font Bloat** | 180 × 512×512 JPEGs + legacy fonts (`Gill Sans`, `Arimo`, `letters_*`). | Inflated AAB download size and inconsistent Arabic rendering. | Convert 180 level images to **WebP (q=82)** (~40% smaller); bundle only `Noto Kufi Arabic`, `Noto Sans Arabic`, and `Roboto`. |

---

## 2. Improved Gameplay & UX Architecture

### 2.1 Clear Question-Type Framing (5 Modes)
Instead of a generic header, each level displays a **color-coded mode pill** + concise Arabic prompt:
1. **أكمل المثل الشعبي** (136 levels) — Primary Teal pill (`#00685F`). Hero image + proverb text with blank slot + tactile Arabic letter tray.
2. **ما المرادف؟** (19 levels) — Warm Gold pill (`#855300` / `#FEA619`). Word card + 4 tactile option chips (1 correct + 3 authored distractors).
3. **ما المقابل؟** (10 levels) — Crimson/Terracotta pill (`#B3261E`). Word card + 4 tactile option chips.
4. **اختر من أ - ب - ج** (14 levels) — 3 chunky option chips (`أ`, `ب`, `ج`).
5. **اختر من أ - ب - ج - د** (1 level) — 4 chunky option chips (`أ`, `ب`, `ج`, `د`).

### 2.2 Frictionless First-Time Experience (FTUE)
- **Skip heavy tutorial modals:** Launch straight into **Level 1** with a lightweight 3-step inline coachmark:
  1. Tap a letter tile (or option chip).
  2. Use a **free starter hint** on Level 1 to demonstrate `كشف حرف` (Expose a Letter).
  3. Celebrate with **+15 coins** + haptic + sound feedback.
- **Quick Mute Toggle:** Place a sound on/off icon directly in the gameplay top bar (in addition to Settings), since casual players often play in public.

### 2.3 Balanced Economy & Progression Loop
- **Starting Balance:** `45` coins (`initialCoins`).
- **Level Reward:** `+15` coins (`rewardCoins`), with an optional **opt-in Rewarded Ad ("ضاعف المكافأة ×2")** on the `WellDone` screen to earn `+30` coins.
- **Milestone Chests:** Every **10 levels** (10, 20, 30…), award a **+50 coin Milestone Bonus** to prevent mid-game coin starvation.
- **Hints Pricing:**
  - `كشف حرف` (Expose a Letter): **15 coins**
  - `حذف حروف` (Remove Wrong Letters): **15 coins**
  - `حل اللغز` (Solve Question): **30 coins**
  - *Safety valve:* If coins < 15, the Hint button offers `"إعلان قصير = تلميح مجاني"` (Watch Ad for 1 Free Hint, 60s cooldown, max 5/session).

---

## 3. Engagement & Retention Hooks (v1.0 → v1.1)

1. **Offline Daily Proverb ("مثل اليوم") — v1.0/v1.1:**
   - Deterministic date-seeded daily puzzle (no server required).
   - Tracks a local **Daily Streak** (`🔥 3 أيام متتالية`) with escalating coin rewards (+20, +30, +50).
2. **Authentic Arabic Voice & Dialect Polish:**
   - **UI Controls (MSA):** Clear, crisp Modern Standard Arabic (`الألغاز`, `المتجر`, `تلميح`, `الإعدادات`).
   - **Feedback Micro-Copy (Warm Dialect):** Playful, encouraging toast/celebration lines (`"عاش! إجابة صح"`, `"قرّبت، جرّب تاني"`, `"شاطر يا بطل!"`).
3. **One-Tap Arabic Share Card:**
   - On `WellDone`, a secondary `"شارك إنجازك"` button shares a clean Arabic snippet with level number & streak to WhatsApp/X/Telegram.
4. **Proverb Cultural Note (Optional Post-Solve):**
   - After solving a proverb level, show a 1-line meaning/origin note on the `WellDone` card—turning the game into a rewarding cultural experience players love sharing with family.

---

## 4. Technical & Play Store Execution Plan

### Phase 1 — Data & Design Foundation (Week 1)
- [ ] Run a Python/Kotlin build script to:
  - Decode all 180 base64 answers, audit duplicates, and re-order level progression.
  - Author & validate 3 distractors for all 29 synonym/opposite levels.
  - Convert 180 JPEGs → WebP (`res/drawable-nodpi/`).
- [ ] Generate `tailwind.config.js` + Compose `Theme.kt` tokens directly from `DESIGN.md` (Light + Dark mode, 4.5:1 contrast verified).

### Phase 2 — Core Gameplay & 2.5D UI (Weeks 2–3)
- [ ] Implement S1–S8 in Jetpack Compose with RTL-first layout (`LocalLayoutDirection provides LayoutDirection.Rtl`).
- [ ] Build the 2.5D Tactile Cartoon component library: 4dp bevel buttons (`translateY(4dp)` on press), inset ground plane, staggered tile entrance (60–100ms), wrong-answer shake (200ms), and `prefers-reduced-motion` support.
- [ ] Wire `res/raw/*.mp3` sound effects + `HapticFeedbackType` to letter taps, wrong answers, and level wins.
- [ ] Implement Room/DataStore persistence (level progress, coin balance, streak, sound state).

### Phase 3 — Monetization, Telemetry & Release (Week 4)
- [ ] Integrate **Google Play Billing 7.x** (`2258798_coins1..4`, `2258798_noads`) with server/local acknowledgement.
- [ ] Integrate **AdMob Rewarded Ads** (opt-in only, 60s cooldown, `AD_ID` manifest declaration).
- [ ] Wire **Firebase Analytics** (`level_start`, `riddle_answer_submitted`, `hint_requested`, `coins_earned/spent`, `ad_reward_earned`, `purchase_completed`, `level_complete`).
- [ ] Android 16 (`targetSdk 36`) checks: edge-to-edge insets, predictive back, small-screen (360dp) RTL audit.
- [ ] Bump `versionCode` strictly above existing Play Console release → `internal` test track → `production`.

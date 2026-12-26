# uxui.md — UX/UI Blueprint & Asset Generation Plan

**App:** لبيب: ألغاز وأمثال (`com.mohammadallam.algzfmthl`) · **Direction:** `dir="rtl"` · **Base Width:** `360dp` (portrait 9:16)

## 1. Screen Map & Back-Stack

```text
[S1 Splash] ──(250–400ms)──► [S2 Home / Diwan]
                                ├──► [S3 Chapter Map (180 levels, tilesInRow=5)]
                                │       └──► [S4 Play: Proverb] / [S4b Play: Choice/Syn/Opp]
                                │               ├──► [S7 Hints Sheet (اسأل لبيب)]  (Modal; Back closes)
                                │               └──► [S5 WellDone + حكمة لبيب] ──► Next Level / Home
                                ├──► [S6 Shop (المتجر)]
                                └──► [S8 Settings (الإعدادات)]
```

## 2. Screen-by-Screen Spec (S1–S8 + S4b)

| Screen | Core Components & Layout | Key States |
|---|---|---|
| **S1 Splash** | Centered Labeeb mark, wordmark, subtle parchment vignette. No blocking modals. | Loading → Home or Level 1 FTUE |
| **S2 Home** | Top bar (coins `tabular-nums`, streak badge, Settings). Hero Labeeb perched on brass lantern rail. Primary `العب` CTA, Daily Proverb seal, secondary Shop & Chapters buttons. | First-run, Streak active, Offline |
| **S3 Chapter Map** | Winding illustrated trail grouped into 4 themed Diwan chapters (`tilesInRow=5`). Completed checkmarks, current pulse, locked grayscale + lock icon. | Empty (`"لا توجد مستويات جديدة"`), Locked, Active |
| **S4 Play (Proverb)** | Top bar (Back, Level #, Coins). Single hero illustration frame (when all 4 slots match). Carved answer slots (with echo-pair connector for the 7 repeated levels). Arabic alphabet tray in thumb zone. 3-tier hint dock. | Idle, Active input, Hint applied, Shake error, Solve cascade |
| **S4b Play (Choice/Syn/Opp)** | Mode pill (`ما المرادف؟` gold / `ما المقابل؟` crimson / `اختر` teal). Word prompt card. 3–4 chunky option chips (≥ 48dp). Labeeb inline reaction bubble. | Selected, Wrong (`200ms` shake), Correct |
| **S5 WellDone** | Labeeb celebrating (`labeeb_win`), `+15` coins (`+30` opt-in `×2` ad button), Majlis Note scroll (`حكمة لبيب`), Share Card action, `المستوى التالي` & `الرئيسية`. | Standard, Streak bonus (`+5`), Chest milestone (`+50`) |
| **S6 Shop** | Labeeb guarding brass coin chests. 4 Billing SKUs (`2258798_coins1..4`), Remove Ads card (`2258798_noads`), 1 opt-in Rewarded Video card (`+30` coins). | Purchasing, Owned (`noads`), Offline ad disabled |
| **S7 Hints Sheet** | Bottom sheet (`24dp` top radius). 3 wax-seal hint cards (`همسة لبيب 15`, `مسح الخطأ 15`, `حل لبيب 30`). Low-coin safety-valve ad option when `coins < 15`. | Sufficient coins, Low coins, Ad unavailable |
| **S8 Settings** | Labeeb perched on lantern rail. SFX/Music toggle, Light Parchment / Dark Diwan switcher, Privacy Policy link, package/version footer. | Light, Dark, Reduced Motion |

## 3. Shared Style Anchor (Paste Above Every Stitch/Flow Prompt)

```text
Tactile 2.5D Arab Diwan puzzle game aesthetic, RTL Arabic-first (dir="rtl").
Palette: primary teal #00685F / #008378, brass gold #FEA619 / #855300, crimson #B3261E / #E02928, correct #16A34A, light parchment #F7F9FF, dark night Diwan #14181F, ink #161C23.
Typography: Noto Kufi Arabic (700/800 headings, 600 labels), Noto Sans Arabic body, Roboto tabular-nums counters.
Craft: 4dp extruded bottom bevels on chunky buttons/tiles (translate down on press), carved inset answer slots, layered soft shadows, zero glassmorphism, zero SaaS cards.
Mascot: Labeeb, an expressive bespectacled teal-and-gold owl scholar integrated into gameplay.
```

## 4. Recommended Free Toolchain

- **Stitch:** Initial layout exploration & component specs.
- **Figma / Penpot:** Lock RTL tokens, `360dp` bounds, and component variants.
- **Rive / LottieFiles:** Build the 5 reactive Labeeb states + confetti/coin-arc/wax-seal animations.
- **Google AI Studio / Jetpack Compose:** Test interactive board, echo-pair slots, and capture real in-app Play Store screenshots.

## 5. QA & Release Verification Checklist

- [ ] Zero Arabic clipping or bidi inversion at `360dp` width and large font scales.
- [ ] All touch targets `≥ 44×44dp` (buttons `≥ 48dp`), visible focus rings, `prefers-reduced-motion` honored.
- [ ] All 29 synonym/opposite levels have 3 valid distractors; 7 echo-pair levels render paired slots.
- [ ] Duplicate answers spaced `25+` levels apart; images converted to WebP (`q=82`).
- [ ] `compileSdk = targetSdk = 36`, `AD_ID` declared in manifest & Play Console, `internal` track verified before `production`.

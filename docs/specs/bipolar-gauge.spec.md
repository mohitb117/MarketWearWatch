# Bipolar Gauge Formal Engineering Specification

This engineering specification is the single source of truth for the bipolar portfolio gauge math across **Web (TypeScript + LemmaScript/Lean 4)** and **Android / Wear OS / Desktop (Kotlin Multiplatform)**.

`scripts/sync_english_spec.mjs` deterministically compiles the English rules and examples below into:
- `//@ contract` and `//@ ensures` clauses in `src/utils/bipolarGaugeMath.ts`
- `pdd_spot` / `pdd_refute` Lean proof tests in `src/utils/bipolarGaugeMath.test.ts` and `src/utils/bipolarGaugeMath.test.proof.lean`
- Cross-language Kotlin unit tests in `android-wear-app/shared/src/commonTest/kotlin/com/marketwear/shared/ui/BipolarGaugeMathTest.kt`

---

## Function: `clampProgressUnits(deltaUnits: number): number`

- **Contract**: Clamps a signed delta in tenths of a percent around a 500 midpoint into [0, 1000], saturating at 1000 for deltaUnits >= 500 and at 0 for deltaUnits <= -500.
- **Guarantee**: result is between 0 and 1000
- **Guarantee**: when deltaUnits >= 500 then result is 1000
- **Guarantee**: when deltaUnits <= -500 then result is 0
- **Guarantee**: when deltaUnits > -500 and deltaUnits < 500 then result is 500 + deltaUnits
- **Proof Example** (`spotClampNeutral`): `clampProgressUnits(0)` must equal `500` — "neutral delta centers progress at 500."
- **Refute Counterexample** (`refuteClampNeutral`): `clampProgressUnits(0)` must not equal `0` — "clamp_neutral_is_zero"
- **Proof Example** (`spotClampUpperBound`): `clampProgressUnits(900)` must equal `1000` — "extreme positive delta clamps to 1000."
- **Refute Counterexample** (`refuteClampUpperBound`): `clampProgressUnits(900)` must not equal `1400` — "clamp_upper_is_unclamped"

---

## Function: `classifySentimentCode(deltaBps: number): number`

- **Contract**: Classifies a basis-points change into 1 (bullish) when > 5 bps, -1 (bearish) when < -5 bps, and 0 (neutral) within [-5, 5] bps.
- **Guarantee**: result is one of -1, 0, or 1
- **Guarantee**: when deltaBps > 5 then result is 1
- **Guarantee**: when deltaBps < -5 then result is -1
- **Guarantee**: when deltaBps >= -5 and deltaBps <= 5 then result is 0
- **Proof Example** (`spotSentimentBullish`): `classifySentimentCode(25)` must equal `1` — "+25 bps classifies as bullish (+1)."
- **Refute Counterexample** (`refuteSentimentBullish`): `classifySentimentCode(25)` must not equal `0` — "sentiment_bullish_is_neutral"

# RFC 0001: Proof-Driven Development (PDD Kit) & English-to-Lean Formal Verification

- **Status**: Accepted (Enforced in CI)
- **Date**: 2026-12-25
- **Scope**: Web (`src/utils/bipolarGaugeMath.ts`) and Kotlin Multiplatform (`android-wear-app/shared/.../BipolarGaugeMath.kt`)

---

## 1. Summary

This RFC establishes **formal verification** in CI using **PDD Kit** (`githubnext/pdd-kit`) with the **LemmaScript + Lean 4** backend, paired with a deterministic **English-to-Lean specification compiler** (`scripts/sync_english_spec.mjs`) and a mirrored **Kotlin Multiplatform** module (`BipolarGaugeMath.kt`).

Whenever business logic changes in the verified domain, both the formal Lean 4 proofs and this RFC's **Live Business Logic Specification** section must be updated and verified in CI.

---

## 2. Motivation

Unit tests check only sampled inputs and can drift from engineering intent. By anchoring business logic to an English specification (`docs/specs/bipolar-gauge.spec.md`) that compiles into:
1. TypeScript `//@ contract` and `//@ ensures` clauses (`src/utils/bipolarGaugeMath.ts`)
2. Mathematical proofs across *all* integer inputs in Lean 4 (`src/utils/bipolarGaugeMath.proof.lean`)
3. Positive (`pdd_spot`) and negative (`pdd_refute`) proof tests (`src/utils/bipolarGaugeMath.test.ts` + `.test.proof.lean`)
4. Mirrored Kotlin Multiplatform unit tests (`BipolarGaugeMathTest.kt`)
5. Auto-synced RFC documentation (this file)

any change to business logic that violates an invariant or leaves the RFC/proofs stale is blocked automatically by CI (`.github/workflows/formal-verification.yml`).

---

## 3. Architecture & Update Lifecycle

```mermaid
flowchart LR
    spec["English Spec (bipolar-gauge.spec.md)"] --> sync["sync_english_spec.mjs"]
    sync --> ts["TypeScript + //@ ensures (bipolarGaugeMath.ts)"]
    sync --> rfc["RFC 0001 Auto-Synced Section"]
    ts --> lsc["LemmaScript (lsc) + Lean 4 Proofs"]
    lsc --> gate["Trust Gate & Axiom Audit"]
    lsc --> oracle["Lean 4 Oracle (bipolar-gauge.oracle.json)"]
    oracle --> tsTest["TypeScript Oracle Test"]
    oracle --> ktTest["Kotlin KMP Oracle Test (BipolarGaugeMath.kt)"]
    gate --> pr["GitHub PR Artifacts"]
    tsTest --> pr
    ktTest --> pr
```

When modifying verified business logic:
1. Update the English specification in `docs/specs/bipolar-gauge.spec.md`.
2. Update the TypeScript implementation (`src/utils/bipolarGaugeMath.ts`) and Kotlin KMP implementation (`android-wear-app/shared/src/commonMain/kotlin/com/marketwear/shared/ui/BipolarGaugeMath.kt`).
3. Run `node scripts/sync_english_spec.mjs --generate` to regenerate SPOT/Refute Lean proof tests and refresh the **Live Business Logic Specification** below.
4. Run `pdd-kit tool lemmascript trust src/utils/bipolarGaugeMath.ts src/utils/bipolarGaugeMath.test.ts` and `./gradlew :shared:desktopTest`.

CI enforces this lifecycle via:
- `node scripts/sync_english_spec.mjs --check` (fails if business logic, English spec, Lean proof tests, Kotlin tests, or this RFC are out of sync)
- `lsc claimcheck src/utils/bipolarGaugeMath.ts --claims-only` (ensures zero unbacked English contracts)
- `node .github/pdd-kit/trust-gate.mjs lemmascript --audit .github/pdd-kit/PddKitAudit.lean ...` (Lean 4 proof build, SPOT/Refute verification, and axiom audit)

---

## 4. Live Business Logic Specification (Auto-Synced)

> This section is automatically maintained by `scripts/sync_english_spec.mjs`. Do not edit manually.

<!-- BEGIN AUTO-GENERATED BUSINESS LOGIC SPEC -->

### `clampProgressUnits`

- **English Contract**: Clamps a signed delta in tenths of a percent around a 500 midpoint into [0, 1000], saturating at 1000 for deltaUnits >= 500 and at 0 for deltaUnits <= -500.
- **Proven Invariants (Lean 4)**:
  - result is between 0 and 1000 (`//@ ensures \result >= 0 && \result <= 1000`)
  - when deltaUnits >= 500 then result is 1000 (`//@ ensures deltaUnits >= 500 ==> \result === 1000`)
  - when deltaUnits <= -500 then result is 0 (`//@ ensures deltaUnits <= -500 ==> \result === 0`)
  - when deltaUnits > -500 and deltaUnits < 500 then result is 500 + deltaUnits (`//@ ensures deltaUnits > -500 && deltaUnits < 500 ==> \result === 500 + deltaUnits`)
- **Proof Examples (SPOT) & Refuted Counterexamples**:
  | Kind | Name | Input | Expected / Refuted |
  | :--- | :--- | :--- | :--- |
  | SPOT (`pdd_spot`) | `spotClampNeutral` | `0` | `=== 500` |
  | SPOT (`pdd_spot`) | `spotClampUpperBound` | `900` | `=== 1000` |
  | Refute (`pdd_refute`) | `refuteClampNeutral` | `0` | `!== 0` |
  | Refute (`pdd_refute`) | `refuteClampUpperBound` | `900` | `!== 1400` |

### `classifySentimentCode`

- **English Contract**: Classifies a basis-points change into 1 (bullish) when > 5 bps, -1 (bearish) when < -5 bps, and 0 (neutral) within [-5, 5] bps.
- **Proven Invariants (Lean 4)**:
  - result is one of -1, 0, or 1 (`//@ ensures \result === -1 || \result === 0 || \result === 1`)
  - when deltaBps > 5 then result is 1 (`//@ ensures deltaBps > 5 ==> \result === 1`)
  - when deltaBps < -5 then result is -1 (`//@ ensures deltaBps < -5 ==> \result === -1`)
  - when deltaBps >= -5 and deltaBps <= 5 then result is 0 (`//@ ensures deltaBps >= -5 && deltaBps <= 5 ==> \result === 0`)
- **Proof Examples (SPOT) & Refuted Counterexamples**:
  | Kind | Name | Input | Expected / Refuted |
  | :--- | :--- | :--- | :--- |
  | SPOT (`pdd_spot`) | `spotSentimentBullish` | `25` | `=== 1` |
  | Refute (`pdd_refute`) | `refuteSentimentBullish` | `25` | `!== 0` |

<!-- END AUTO-GENERATED BUSINESS LOGIC SPEC -->

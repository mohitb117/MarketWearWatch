import { test } from "node:test";
import assert from "node:assert/strict";
import { clampProgressUnits, classifySentimentCode } from "./bipolarGaugeMath.ts";

// pdd_spot: neutral delta centers progress at 500.
//@ ensures \result === 500
export function spotClampNeutral(): number {
  return clampProgressUnits(0);
}
test("spotClampNeutral", () => assert.equal(spotClampNeutral(), 500));

// pdd_refute: clamp_neutral_is_zero
//@ skip
//@ ensures \result === 0
export function refuteClampNeutral(): number {
  return clampProgressUnits(0);
}

// pdd_spot: extreme positive delta clamps to 1000.
//@ ensures \result === 1000
export function spotClampUpperBound(): number {
  return clampProgressUnits(900);
}
test("spotClampUpperBound", () => assert.equal(spotClampUpperBound(), 1000));

// pdd_refute: clamp_upper_is_unclamped
//@ skip
//@ ensures \result === 1400
export function refuteClampUpperBound(): number {
  return clampProgressUnits(900);
}

// pdd_spot: +25 bps classifies as bullish (+1).
//@ ensures \result === 1
export function spotSentimentBullish(): number {
  return classifySentimentCode(25);
}
test("spotSentimentBullish", () => assert.equal(spotSentimentBullish(), 1));

// pdd_refute: sentiment_bullish_is_neutral
//@ skip
//@ ensures \result === 0
export function refuteSentimentBullish(): number {
  return classifySentimentCode(25);
}

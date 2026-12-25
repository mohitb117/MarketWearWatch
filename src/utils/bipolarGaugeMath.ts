//@ pure
//@ contract Clamps a signed delta in tenths of a percent around a 500 midpoint into [0, 1000], saturating at 1000 for deltaUnits >= 500 and at 0 for deltaUnits <= -500.
//@ ensures \result >= 0 && \result <= 1000
//@ ensures deltaUnits >= 500 ==> \result === 1000
//@ ensures deltaUnits <= -500 ==> \result === 0
//@ ensures deltaUnits > -500 && deltaUnits < 500 ==> \result === 500 + deltaUnits
export function clampProgressUnits(deltaUnits: number): number {
  const raw = 500 + deltaUnits;
  if (raw < 0) {
    return 0;
  }
  if (raw > 1000) {
    return 1000;
  }
  return raw;
}

//@ pure
//@ contract Classifies a basis-points change into 1 (bullish) when > 5 bps, -1 (bearish) when < -5 bps, and 0 (neutral) within [-5, 5] bps.
//@ ensures \result === -1 || \result === 0 || \result === 1
//@ ensures deltaBps > 5 ==> \result === 1
//@ ensures deltaBps < -5 ==> \result === -1
//@ ensures deltaBps >= -5 && deltaBps <= 5 ==> \result === 0
export function classifySentimentCode(deltaBps: number): number {
  if (deltaBps > 5) {
    return 1;
  }
  if (deltaBps < -5) {
    return -1;
  }
  return 0;
}

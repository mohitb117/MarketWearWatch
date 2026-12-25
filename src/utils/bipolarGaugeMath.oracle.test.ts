import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { clampProgressUnits, classifySentimentCode } from "./bipolarGaugeMath.ts";

interface OraclePair {
  input: number;
  expected: number;
}

interface OracleData {
  source: string;
  clampProgressUnits: OraclePair[];
  classifySentimentCode: OraclePair[];
}

const oraclePath = resolve(import.meta.dirname, "../../docs/specs/bipolar-gauge.oracle.json");
const oracle: OracleData = JSON.parse(readFileSync(oraclePath, "utf8"));

test("TypeScript clampProgressUnits matches Lean 4 oracle", () => {
  assert.ok(oracle.clampProgressUnits.length > 0);
  for (const { input, expected } of oracle.clampProgressUnits) {
    assert.equal(
      clampProgressUnits(input),
      expected,
      `TS clampProgressUnits(${input}) diverged from Lean 4 oracle`
    );
  }
});

test("TypeScript classifySentimentCode matches Lean 4 oracle", () => {
  assert.ok(oracle.classifySentimentCode.length > 0);
  for (const { input, expected } of oracle.classifySentimentCode) {
    assert.equal(
      classifySentimentCode(input),
      expected,
      `TS classifySentimentCode(${input}) diverged from Lean 4 oracle`
    );
  }
});

#!/usr/bin/env node
/**
 * English-to-Lean Spec Compiler & Drift Verifier
 *
 * Parses structured English engineering specifications from docs/specs/bipolar-gauge.spec.md,
 * compiles controlled-English Guarantee rules into LemmaScript //@ ensures clauses,
 * compiles Proof Examples / Refute Counterexamples into SPOT/Refute Lean proof tests,
 * and verifies that TypeScript, Lean 4 proofs, and Kotlin KMP tests are in 100% sync.
 */

import { readFileSync, writeFileSync } from "node:fs";
import { resolve } from "node:path";

const ROOT = resolve(import.meta.dirname, "..");
const SPEC_PATH = resolve(ROOT, "docs/specs/bipolar-gauge.spec.md");
const RFC_PATH = resolve(ROOT, "docs/rfc/0001-formal-verification-and-english-specs.md");
const TS_PATH = resolve(ROOT, "src/utils/bipolarGaugeMath.ts");
const TEST_TS_PATH = resolve(ROOT, "src/utils/bipolarGaugeMath.test.ts");
const TEST_PROOF_PATH = resolve(ROOT, "src/utils/bipolarGaugeMath.test.proof.lean");
const KOTLIN_IMPL_PATH = resolve(
  ROOT,
  "android-wear-app/shared/src/commonMain/kotlin/com/marketwear/shared/ui/BipolarGaugeMath.kt"
);
const KOTLIN_TEST_PATH = resolve(
  ROOT,
  "android-wear-app/shared/src/commonTest/kotlin/com/marketwear/shared/ui/BipolarGaugeMathTest.kt"
);

const RFC_BEGIN_MARKER = "<!-- BEGIN AUTO-GENERATED BUSINESS LOGIC SPEC -->";
const RFC_END_MARKER = "<!-- END AUTO-GENERATED BUSINESS LOGIC SPEC -->";

/**
 * Compiles a controlled-English guarantee sentence into a LemmaScript //@ ensures expression.
 */
function compileEnglishGuarantee(english) {
  const s = english.trim();

  // Pattern 1: "result is between A and B"
  let m = s.match(/^result is between (-?\d+) and (-?\d+)$/i);
  if (m) {
    return `\\result >= ${m[1]} && \\result <= ${m[2]}`;
  }

  // Pattern 2: "result is one of A, B, or C"
  m = s.match(/^result is one of (-?\d+),\s*(-?\d+),\s*or (-?\d+)$/i);
  if (m) {
    return `\\result === ${m[1]} || \\result === ${m[2]} || \\result === ${m[3]}`;
  }

  // Pattern 3: "when <cond> then result is <expr>"
  m = s.match(/^when (.+?) then result is (.+)$/i);
  if (m) {
    const cond = m[1].replace(/\band\b/g, "&&").replace(/\bor\b/g, "||").trim();
    const expr = m[2].trim();
    return `${cond} ==> \\result === ${expr}`;
  }

  throw new Error(`Unsupported English guarantee syntax: "${s}"`);
}

function parseSpecMarkdown(markdown) {
  const sections = markdown.split(/^## Function:\s+/m).slice(1);
  const functions = [];

  for (const sec of sections) {
    const lines = sec.split(/\r?\n/);
    const header = lines[0].match(/^`(\w+)\((\w+):\s*\w+\):\s*\w+`/);
    if (!header) continue;
    const fnName = header[1];

    let contract = "";
    const guarantees = [];
    const spots = [];
    const refutes = [];

    for (const line of lines.slice(1)) {
      let m = line.match(/^- \*\*Contract\*\*:\s*(.+)$/);
      if (m) {
        contract = m[1].trim();
        continue;
      }
      m = line.match(/^- \*\*Guarantee\*\*:\s*(.+)$/);
      if (m) {
        const english = m[1].trim();
        guarantees.push({ english, clause: compileEnglishGuarantee(english) });
        continue;
      }
      m = line.match(
        /^- \*\*Proof Example\*\* \(`(\w+)`\):\s*`(\w+)\((-?\d+)\)` must equal `(-?\d+)`\s*—\s*"(.+)"$/
      );
      if (m) {
        spots.push({ name: m[1], callee: m[2], arg: Number(m[3]), expected: Number(m[4]), desc: m[5] });
        continue;
      }
      m = line.match(
        /^- \*\*Refute Counterexample\*\* \(`(\w+)`\):\s*`(\w+)\((-?\d+)\)` must not equal `(-?\d+)`\s*—\s*"(.+)"$/
      );
      if (m) {
        refutes.push({ name: m[1], callee: m[2], arg: Number(m[3]), wrong: Number(m[4]), label: m[5] });
      }
    }

    functions.push({ fnName, contract, guarantees, spots, refutes });
  }

  return functions;
}

function generateTestTs(functions) {
  const callees = functions.map((f) => f.fnName).join(", ");
  const chunks = [
    `import { test } from "node:test";`,
    `import assert from "node:assert/strict";`,
    `import { ${callees} } from "./bipolarGaugeMath.ts";`,
    ``,
  ];

  for (const fn of functions) {
    for (let i = 0; i < fn.spots.length; i++) {
      const spot = fn.spots[i];
      chunks.push(`// pdd_spot: ${spot.desc}`);
      chunks.push(`//@ ensures \\result === ${spot.expected}`);
      chunks.push(`export function ${spot.name}(): number {`);
      chunks.push(`  return ${spot.callee}(${spot.arg});`);
      chunks.push(`}`);
      chunks.push(`test("${spot.name}", () => assert.equal(${spot.name}(), ${spot.expected}));`);
      chunks.push(``);

      const refute = fn.refutes[i];
      if (refute) {
        chunks.push(`// pdd_refute: ${refute.label}`);
        chunks.push(`//@ skip`);
        chunks.push(`//@ ensures \\result === ${refute.wrong}`);
        chunks.push(`export function ${refute.name}(): number {`);
        chunks.push(`  return ${refute.callee}(${refute.arg});`);
        chunks.push(`}`);
        chunks.push(``);
      }
    }
  }

  return chunks.join("\n");
}

function generateTestProofLean(functions) {
  const chunks = [`import «bipolarGaugeMath.test.def»`, ``];
  for (const fn of functions) {
    for (const spot of fn.spots) {
      chunks.push(`prove_correct ${spot.name} by`);
      chunks.push(
        `  velvet_vcgen [${spot.name}]`
      );
      chunks.push(
        `  all_goals (dsimp [Pure.${spot.name}]; have := ${spot.callee}_spec ${spot.arg}; omega)`
      );
      chunks.push(``);
    }
  }
  return chunks.join("\n");
}

function generateRfcSection(functions) {
  const lines = [RFC_BEGIN_MARKER];
  for (const fn of functions) {
    lines.push(``);
    lines.push(`### \`${fn.fnName}\``);
    lines.push(``);
    lines.push(`- **English Contract**: ${fn.contract}`);
    lines.push(`- **Proven Invariants (Lean 4)**:`);
    for (const g of fn.guarantees) {
      lines.push(`  - ${g.english} (\`//@ ensures ${g.clause}\`)`);
    }
    lines.push(`- **Proof Examples (SPOT) & Refuted Counterexamples**:`);
    lines.push(`  | Kind | Name | Input | Expected / Refuted |`);
    lines.push(`  | :--- | :--- | :--- | :--- |`);
    for (const s of fn.spots) {
      lines.push(`  | SPOT (\`pdd_spot\`) | \`${s.name}\` | \`${s.arg}\` | \`=== ${s.expected}\` |`);
    }
    for (const r of fn.refutes) {
      lines.push(`  | Refute (\`pdd_refute\`) | \`${r.name}\` | \`${r.arg}\` | \`!== ${r.wrong}\` |`);
    }
  }
  lines.push(``);
  lines.push(RFC_END_MARKER);
  return lines.join("\n");
}

function replaceRfcSection(rfcContent, newSection) {
  const startIdx = rfcContent.indexOf(RFC_BEGIN_MARKER);
  const endIdx = rfcContent.indexOf(RFC_END_MARKER);
  if (startIdx === -1 || endIdx === -1 || endIdx < startIdx) {
    throw new Error(`Missing RFC auto-generated markers in ${RFC_PATH}`);
  }
  return (
    rfcContent.slice(0, startIdx) +
    newSection +
    rfcContent.slice(endIdx + RFC_END_MARKER.length)
  );
}

function main() {
  const mode = process.argv.includes("--generate") ? "generate" : "check";
  const specMd = readFileSync(SPEC_PATH, "utf8");
  const functions = parseSpecMarkdown(specMd);

  if (functions.length === 0) {
    console.error("No functions parsed from English spec:", SPEC_PATH);
    process.exit(1);
  }

  const expectedTestTs = generateTestTs(functions);
  const expectedTestProof = generateTestProofLean(functions);
  const rfcSource = readFileSync(RFC_PATH, "utf8");
  const expectedRfc = replaceRfcSection(rfcSource, generateRfcSection(functions));

  if (mode === "generate") {
    writeFileSync(TEST_TS_PATH, expectedTestTs, "utf8");
    writeFileSync(TEST_PROOF_PATH, expectedTestProof, "utf8");
    writeFileSync(RFC_PATH, expectedRfc, "utf8");
    console.log("Generated TypeScript SPOT tests, Lean 4 proof tests, and synced RFC from English spec.");
    return;
  }

  const tsSource = readFileSync(TS_PATH, "utf8");
  const testTsSource = readFileSync(TEST_TS_PATH, "utf8");
  const testProofSource = readFileSync(TEST_PROOF_PATH, "utf8");
  const ktImplSource = readFileSync(KOTLIN_IMPL_PATH, "utf8");
  const ktTestSource = readFileSync(KOTLIN_TEST_PATH, "utf8");

  const errors = [];

  for (const fn of functions) {
    if (!tsSource.includes(`//@ contract ${fn.contract}`)) {
      errors.push(`Missing //@ contract in ${TS_PATH} for ${fn.fnName}: "${fn.contract}"`);
    }
    if (!ktImplSource.includes(`fun ${fn.fnName}(`)) {
      errors.push(`Missing Kotlin implementation fun ${fn.fnName}(...) in ${KOTLIN_IMPL_PATH}`);
    }
    for (const g of fn.guarantees) {
      if (!tsSource.includes(`//@ ensures ${g.clause}`)) {
        errors.push(`Missing //@ ensures ${g.clause} (from English: "${g.english}") in ${TS_PATH}`);
      }
    }
    for (const spot of fn.spots) {
      if (!ktTestSource.includes(`fun ${spot.name}()`)) {
        errors.push(`Missing Kotlin SPOT test fun ${spot.name}() in ${KOTLIN_TEST_PATH}`);
      }
    }
  }

  if (testTsSource.trim() !== expectedTestTs.trim()) {
    errors.push(`${TEST_TS_PATH} is out of sync with ${SPEC_PATH}. Run: node scripts/sync_english_spec.mjs --generate`);
  }
  if (testProofSource.trim() !== expectedTestProof.trim()) {
    errors.push(`${TEST_PROOF_PATH} is out of sync with ${SPEC_PATH}. Run: node scripts/sync_english_spec.mjs --generate`);
  }
  if (rfcSource.trim() !== expectedRfc.trim()) {
    errors.push(`${RFC_PATH} is out of sync with business logic/spec. Run: node scripts/sync_english_spec.mjs --generate`);
  }

  if (errors.length > 0) {
    console.error("English-to-Lean spec verification failed:\n- " + errors.join("\n- "));
    process.exit(1);
  }

  console.log(
    `English-to-Lean spec & RFC verified: ${functions.length} functions, ` +
      `${functions.reduce((a, f) => a + f.guarantees.length, 0)} compiled guarantees, ` +
      `${functions.reduce((a, f) => a + f.spots.length, 0)} SPOT proof tests, ` +
      `${functions.reduce((a, f) => a + f.refutes.length, 0)} Refute counterexamples.`
  );
}

main();

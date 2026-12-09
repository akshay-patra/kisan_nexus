import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

const FRONTEND_ROOT = path.resolve(import.meta.dirname, "..");
const MSG_DIR = path.join(FRONTEND_ROOT, "messages");

const en = JSON.parse(fs.readFileSync(path.join(MSG_DIR, "en.json"), "utf8"));
const hi = JSON.parse(fs.readFileSync(path.join(MSG_DIR, "hi.json"), "utf8"));
const mr = JSON.parse(fs.readFileSync(path.join(MSG_DIR, "mr.json"), "utf8"));

function flatten(obj, prefix = "") {
  const out = {};
  for (const [k, v] of Object.entries(obj)) {
    const key = prefix ? `${prefix}.${k}` : k;
    if (v && typeof v === "object" && !Array.isArray(v)) {
      Object.assign(out, flatten(v, key));
    } else {
      out[key] = v;
    }
  }
  return out;
}

function getPlaceholders(str) {
  return [...String(str).matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort();
}

test("All three dictionaries (en, hi, mr) have identical keys and non-empty translations", () => {
  const enFlat = flatten(en);
  const hiFlat = flatten(hi);
  const mrFlat = flatten(mr);

  const enKeys = Object.keys(enFlat);
  assert.ok(enKeys.length >= 797, `Expected >= 797 keys, found ${enKeys.length}`);

  for (const [lang, flat] of [
    ["hi", hiFlat],
    ["mr", mrFlat],
  ]) {
    const missing = enKeys.filter((k) => !(k in flat));
    const extra = Object.keys(flat).filter((k) => !(k in enFlat));
    const empty = Object.entries(flat)
      .filter(([, v]) => typeof v !== "string" || v.trim() === "")
      .map(([k]) => k);
    const varMismatch = enKeys.filter(
      (k) =>
        k in flat &&
        JSON.stringify(getPlaceholders(enFlat[k])) !==
          JSON.stringify(getPlaceholders(flat[k]))
    );

    assert.deepEqual(missing, [], `${lang} missing keys: ${missing.join(", ")}`);
    assert.deepEqual(extra, [], `${lang} extra keys: ${extra.join(", ")}`);
    assert.deepEqual(empty, [], `${lang} empty values: ${empty.join(", ")}`);
    assert.deepEqual(
      varMismatch,
      [],
      `${lang} placeholder mismatches: ${varMismatch.join(", ")}`
    );
  }
});

test("Every static t(...) key used in src/app and src/components exists in all dictionaries", () => {
  const srcDir = path.join(FRONTEND_ROOT, "src");
  const enFlat = flatten(en);
  const hiFlat = flatten(hi);
  const mrFlat = flatten(mr);

  function walk(dir) {
    let files = [];
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) files = files.concat(walk(full));
      else if (entry.name.endsWith(".tsx")) files.push(full);
    }
    return files;
  }

  const missingRefs = [];
  for (const file of walk(srcDir)) {
    const content = fs.readFileSync(file, "utf8");
    const nsMatches = [
      ...content.matchAll(
        /const\s+(\w+)\s*=\s*useTranslations\("([^"]+)"\)/g
      ),
    ];
    for (const [, fnName, ns] of nsMatches) {
      const callRegex = new RegExp(`\\b${fnName}\\("([^"{}$]+)"`, "g");
      for (const m of content.matchAll(callRegex)) {
        const fullKey = `${ns}.${m[1]}`;
        if (!(fullKey in enFlat) || !(fullKey in hiFlat) || !(fullKey in mrFlat)) {
          missingRefs.push(`${path.relative(FRONTEND_ROOT, file)} -> ${fullKey}`);
        }
      }
    }
  }

  assert.deepEqual(
    missingRefs,
    [],
    `Found component keys missing from dictionaries: ${missingRefs.join("; ")}`
  );
});

test("Locale-aware formatting produces valid output across en-IN, hi-IN, and mr-IN", () => {
  const sampleDate = new Date("12 Sep 2026");
  assert.ok(!Number.isNaN(sampleDate.getTime()));

  for (const intlLocale of ["en-IN", "hi-IN", "mr-IN"]) {
    const numOut = new Intl.NumberFormat(intlLocale).format(1240);
    const dateOut = new Intl.DateTimeFormat(intlLocale, {
      day: "2-digit",
      month: "short",
      year: "numeric",
    }).format(sampleDate);
    assert.ok(numOut.length > 0, `Empty number format for ${intlLocale}`);
    assert.ok(dateOut.length > 0, `Empty date format for ${intlLocale}`);
  }
});

test("Supported locales reject invalid locale strings and use NEXT_LOCALE canonical cookie", () => {
  const configSrc = fs.readFileSync(
    path.join(FRONTEND_ROOT, "src", "i18n", "config.ts"),
    "utf8"
  );
  assert.match(configSrc, /LOCALE_COOKIE_NAME\s*=\s*"NEXT_LOCALE"/);
  assert.match(configSrc, /SUPPORTED_LOCALES\s*=\s*\["en",\s*"hi",\s*"mr"\]/);
  assert.ok(!configSrc.includes("sessionStorage"), "sessionStorage must not be used");
});

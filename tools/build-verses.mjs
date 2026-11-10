#!/usr/bin/env node
// Builds src/main/resources/verses.json, the plugin's verse-of-the-day data. Not shipped.
//
//   node tools/build-verses.mjs --from-addon <path to the addon's Verses.lua>
//       Converts the addon's already-generated, YouVersion-approved data. Needs no key, and
//       keeps the addon and the plugin on the same calendar. This is the normal way to build.
//
//   YVP_APP_KEY=... node tools/build-verses.mjs --youversion <path to the addon folder>
//       Fetches a fresh calendar by running the addon's own tools/build-verses.js --youversion
//       into a temporary file (so the API code lives in one place), then converts that file.
//       The key is read from the environment by the addon's script and never written anywhere.
//
// Server admins can also drop a verses.json into plugins/DivineDailies/ to override the
// bundled copy without a rebuild (see /dailies reload).
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUTPUT = process.env.VERSES_OUT
  || path.join(HERE, '..', 'src', 'main', 'resources', 'verses.json');

// Reads one Lua double-quoted string starting at text[start] === '"'. The addon's generator
// only emits \\, \", \n and || (WoW's escape for a literal |), so that's all we accept.
export function readLuaString(text, start) {
  if (text[start] !== '"') throw new Error(`Expected a string at ${start}`);
  let out = '';
  for (let i = start + 1; i < text.length; i++) {
    const c = text[i];
    if (c === '"') return { value: out, end: i + 1 };
    if (c === '\\') {
      const next = text[++i];
      if (next === '\\' || next === '"') out += next;
      else if (next === 'n') out += '\n';
      else throw new Error(`Unsupported escape \\${next} at ${i}`);
    } else {
      out += c;
    }
  }
  throw new Error('Unterminated string');
}

// WoW shows "||" as "|". Replace exact "||" pairs only; touch nothing else (Emery C4).
export const unescapeBars = (text) => text.replace(/\|\|/g, '|');

export function convert(lua) {
  const field = (name) => {
    const match = lua.match(new RegExp(`^DD\\.${name}\\s*=\\s*`, 'm'));
    if (!match) return null;
    return unescapeBars(readLuaString(lua, match.index + match[0].length).value);
  };
  const days = {};
  const entry = /^\s*\[(\d+)\]\s*=\s*\{\s*/gm;
  let match;
  while ((match = entry.exec(lua))) {
    const day = Number(match[1]);
    const reference = readLuaString(lua, match.index + match[0].length);
    const comma = lua.indexOf('"', reference.end);
    const text = readLuaString(lua, comma);
    days[String(day)] = [unescapeBars(reference.value), unescapeBars(text.value)];
  }
  const count = Object.keys(days).length;
  if (count === 0) throw new Error('No verses found. Is this the addon\'s Verses.lua?');
  for (const day of Object.keys(days)) {
    if (Number(day) < 1 || Number(day) > 366) throw new Error(`Day out of range: ${day}`);
  }
  return {
    source: field('VERSES_SOURCE') ?? '',
    link: field('VERSES_LINK') ?? 'https://www.bible.com',
    linkLabel: field('VERSES_LINK_LABEL') ?? 'www.bible.com',
    days,
  };
}

function write(data, from) {
  fs.mkdirSync(path.dirname(OUTPUT), { recursive: true });
  const json = { generatedFrom: from, ...data };
  fs.writeFileSync(OUTPUT, JSON.stringify(json, null, 1) + '\n');
  console.log(`Wrote ${Object.keys(data.days).length} days to ${OUTPUT}`);
}

function main() {
  const [mode, target] = process.argv.slice(2);
  if (mode === '--from-addon' && target) {
    write(convert(fs.readFileSync(target, 'utf8')), 'addon Verses.lua');
  } else if (mode === '--youversion' && target) {
    if (!process.env.YVP_APP_KEY) throw new Error('Set YVP_APP_KEY in the environment.');
    const temp = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'dd-verses-')), 'Verses.lua');
    execFileSync(process.execPath, [path.join(target, 'tools', 'build-verses.js'), '--youversion'],
      { stdio: 'inherit', env: { ...process.env, VERSES_OUT: temp } });
    write(convert(fs.readFileSync(temp, 'utf8')), 'YouVersion via addon tools/build-verses.js');
  } else {
    console.error('Usage: node tools/build-verses.mjs --from-addon <Verses.lua>');
    console.error('       YVP_APP_KEY=... node tools/build-verses.mjs --youversion <addon folder>');
    process.exit(2);
  }
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) main();

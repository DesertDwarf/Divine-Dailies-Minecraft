// node --test tools/build-verses.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { convert, unescapeBars } from './build-verses.mjs';

test('un-escapes exact || pairs only', () => {
  assert.equal(unescapeBars('a  ||  b  ||'), 'a  |  b  |');
  assert.equal(unescapeBars('one | bar'), 'one | bar');
  assert.equal(unescapeBars('no bars'), 'no bars');
});

test('converts the addon format, including escapes inside verse text', () => {
  const lua = [
    'DD.VERSES_SOURCE = "Verse of the Day: YouVersion  ||  Text: King James Version  ||"',
    'DD.VERSES_LINK = "https://www.bible.com"',
    'DD.VERSES_LINK_LABEL = "www.bible.com"',
    'DD.VERSES = {',
    '    [1] = { "Isaiah 43:18-19", "Remember ye not the former things." },',
    '    [2] = { "Test 1:1", "He said, \\"Peace\\" and a \\\\ and a || bar" },',
    '}',
  ].join('\n');
  const data = convert(lua);
  assert.equal(data.source, 'Verse of the Day: YouVersion  |  Text: King James Version  |');
  assert.equal(data.link, 'https://www.bible.com');
  assert.deepEqual(data.days['1'], ['Isaiah 43:18-19', 'Remember ye not the former things.']);
  assert.deepEqual(data.days['2'], ['Test 1:1', 'He said, "Peace" and a \\ and a | bar']);
});

test('rejects a file with no verses', () => {
  assert.throws(() => convert('local x = 1'), /No verses found/);
});

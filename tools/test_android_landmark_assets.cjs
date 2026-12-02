const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');

test('each landmark offered by the node directory has a bundled WebP print', () => {
  const main = path.resolve(__dirname, '../android/app/src/main');
  const source = fs.readFileSync(path.join(main,
    'java/io/nekohasekai/sfa/compose/screen/dashboard/NodeLandmarks.kt'), 'utf8');
  const ids = [...source.matchAll(/NodeLandmark\("([a-z0-9-]+)",/g)].map(match => match[1]);
  assert.ok(ids.length > 0);
  assert.equal(new Set(ids).size, ids.length, 'IDs must identify distinct buildings');
  const directory = path.join(main, 'assets/wallpaper/landmarks');
  const prints = fs.readdirSync(directory).filter(name => name.endsWith('.webp'));
  assert.deepEqual(prints.sort(), ids.map(id => id + '.webp').sort());
  for (const id of ids) {
    const file = fs.readFileSync(path.join(directory, id + '.webp'));
    assert.equal(file.toString('ascii', 0, 4), 'RIFF', id);
    assert.equal(file.toString('ascii', 8, 12), 'WEBP', id);
    assert.equal(file.readUInt32LE(4) + 8, file.length, id + ' truncated');
  }
});

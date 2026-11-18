import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { get } from 'node:https';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { normalize, quotaServer } from './quota-bridge.mjs';

test('selects standard bucket by window duration and converts used percentage', () => {
  const result = normalize({ rateLimitsByLimitId: {
    codex: {
      primary: { usedPercent: 32, windowDurationMins: 10080, resetsAt: null },
      secondary: { usedPercent: 58, windowDurationMins: 300, resetsAt: 2310000000 },
    },
    other: { primary: { usedPercent: 0, windowDurationMins: 300 } },
  } }, 1000);
  assert.deepEqual(result, {
    version: 1, source: 'codex', sampledAt: 1000,
    weekly: { remaining: 68, resetsAt: null },
    fiveHours: { remaining: 42, resetsAt: 2310000000 },
  });
});

test('keeps missing windows unknown and rejects unrelated or invalid payloads', () => {
  const primary = { usedPercent: 100, windowDurationMins: 300 };
  const rateLimits = { limitId: 'codex', primary, secondary: null };
  assert.equal(normalize({ rateLimits }).weekly, null);
  assert.equal(normalize({ rateLimits }).fiveHours.remaining, 0);
  assert.throws(() => normalize({ rateLimits: { ...rateLimits, limitId: 'other' } }));
  assert.throws(() => normalize({ rateLimits: { ...rateLimits, secondary: primary } }));
  assert.throws(() => normalize({ rateLimits: { ...rateLimits, primary: { ...primary, usedPercent: -1 } } }));
});

test('HTTPS requires a trusted certificate and bearer code; failures yield an empty 503', async t => {
  const directory = mkdtempSync(join(tmpdir(), 'pixel-quota-test-'));
  t.after(() => rmSync(directory, { recursive: true, force: true }));
  const generated = spawnSync('openssl', [
    'req', '-x509', '-newkey', 'rsa:2048', '-sha256', '-nodes', '-days', '1',
    '-subj', '/CN=Test', '-addext', 'subjectAltName=IP:127.0.0.1',
    '-keyout', 'key.pem', '-out', 'cert.pem',
  ], { cwd: directory, stdio: 'ignore' });
  assert.equal(generated.status, 0);
  const cert = readFileSync(join(directory, 'cert.pem'));
  const token = 'f'.repeat(64);
  const payload = { source: 'codex' };
  let fail = true;
  let reads = 0;
  const server = quotaServer({ key: readFileSync(join(directory, 'key.pem')), cert, token }, () => {
    reads++;
    if (fail) throw new Error('source unavailable');
    return payload;
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise(resolve => server.close(resolve)));

  const request = (given, trusted = true) => new Promise((resolve, reject) => {
    get(new URL('https://127.0.0.1:' + server.address().port + '/quota'), {
      ca: trusted ? cert : undefined,
      headers: { Authorization: 'Bearer ' + given },
    }, response => {
      let body = '';
      response.setEncoding('utf8');
      response.on('data', chunk => { body += chunk; });
      response.on('end', () => resolve([response.statusCode, body]));
    }).on('error', reject);
  });
  await assert.rejects(request(token, false));
  assert.deepEqual(await request('0'.repeat(64)), [401, '']);
  assert.equal(reads, 0);
  assert.deepEqual(await request(token), [503, '']);
  fail = false;
  const pair = [200, JSON.stringify(payload)];
  assert.deepEqual(await Promise.all([request(token), request(token)]), [pair, pair]);
  assert.equal(reads, 2);
});

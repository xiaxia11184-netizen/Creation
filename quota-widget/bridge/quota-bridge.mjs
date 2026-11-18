import { spawn, spawnSync } from 'node:child_process';
import { randomBytes, timingSafeEqual, X509Certificate } from 'node:crypto';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:https';
import { isIP } from 'node:net';
import { homedir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';

const root = resolve(import.meta.dirname, '..');

export function normalize(result, sampledAt = Math.floor(Date.now() / 1000)) {
  const bucket = result.rateLimitsByLimitId?.codex ??
    (result.rateLimits?.limitId === 'codex' ? result.rateLimits : null);
  if (!bucket) throw new Error('Codex did not return the standard quota bucket.');
  const windows = [bucket.primary, bucket.secondary];
  function select(minutes) {
    const matches = windows.filter(window => window?.windowDurationMins === minutes);
    if (matches.length !== 1) return null;
    const { usedPercent, resetsAt } = matches[0];
    if (!Number.isInteger(usedPercent) || usedPercent < 0 || usedPercent > 100) return null;
    return {
      remaining: 100 - usedPercent,
      resetsAt: Number.isSafeInteger(resetsAt) && resetsAt > 0 && resetsAt <= 253402300799
        ? resetsAt : null,
    };
  }
  const weekly = select(7 * 24 * 60);
  const fiveHours = select(5 * 60);
  if (!weekly && !fiveHours) throw new Error('The signed-in account returned neither expected window.');
  return { version: 1, source: 'codex', sampledAt, weekly, fiveHours };
}

function cli(explicit) {
  if (explicit) return [explicit];
  if (process.platform !== 'win32') return ['codex'];
  const lookUp = name => (spawnSync('where.exe', [name], { encoding: 'utf8', windowsHide: true })
    .stdout ?? '').trim().split(/\r?\n/).filter(Boolean);
  for (const launcher of lookUp('codex.cmd')) {
    const js = join(dirname(launcher), 'node_modules', '@openai', 'codex', 'bin', 'codex.js');
    if (existsSync(js)) return [process.execPath, js];
  }
  const native = lookUp('codex.exe')[0];
  if (native) return [native];
  throw new Error('Codex CLI is missing. Install it or supply --codex with the executable path.');
}

export function readQuota(explicit) {
  const [program, ...args] = cli(explicit);
  return new Promise((done, reject) => {
    const child = spawn(program, [...args, 'app-server', '--listen', 'stdio://'], {
      cwd: root, stdio: ['pipe', 'pipe', 'ignore'], windowsHide: true,
    });
    const lines = createInterface({ input: child.stdout });
    const deadline = setTimeout(() => finish(new Error('App Server did not respond within 14 seconds.')), 14_000);
    let finished = false;

    function finish(error, body) {
      if (finished) return;
      finished = true;
      clearTimeout(deadline);
      lines.close();
      child.stdin.end();
      // Closing stdio lets the npm wrapper and the server exit naturally.
      const kill = setTimeout(() => child.kill(), 1000);
      kill.unref();
      if (error) reject(error);
      else done(body);
    }

    function send(method, id, params) {
      child.stdin.write(JSON.stringify({ method, id, params }) + '\n');
    }

    child.on('error', () => finish(new Error('Unable to start Codex App Server.')));
    child.on('close', () => finish(new Error('Codex App Server exited before returning quota.')));
    child.stdin.on('error', () => finish(new Error('Unable to write to Codex App Server.')));
    lines.on('line', line => {
      try {
        const message = JSON.parse(line);
        if (![1, 2, 3].includes(message.id) || !('result' in message || 'error' in message)) return;
        if (message.error) {
          throw new Error('App Server rejected the quota request. Check the CLI login and account.');
        }
        if (message.id === 1) {
          send('initialized');
          send('account/read', 2, { refreshToken: false });
        } else if (message.id === 2) {
          if (!['chatgpt', 'chatgptAuthTokens'].includes(message.result?.account?.type)) {
            throw new Error('Sign in to Codex CLI with a ChatGPT account first.');
          }
          send('account/rateLimits/read', 3);
        } else {
          finish(null, normalize(message.result));
        }
      } catch (error) {
        finish(error);
      }
    });
    send('initialize', 1, { clientInfo: { name: 'pixel_quota', title: 'Pixel Quota', version: '1.0.0' } });
  });
}

function localAddress(address) {
  if (isIP(address) !== 4) return false;
  const [a, b] = address.split('.').map(Number);
  return a === 10 || a === 127 || (a === 192 && b === 168) ||
    (a === 172 && b >= 16 && b <= 31) || (a === 100 && b >= 64 && b <= 127);
}

function credentials(address, openssl) {
  const state = join(process.env.LOCALAPPDATA ?? homedir(), 'PixelQuotaBridge');
  mkdirSync(state, { recursive: true, mode: 0o700 });
  const directory = join(state, address);
  if (!existsSync(directory)) {
    const temporary = mkdtempSync(join(state, 'new-'));
    try {
      const created = spawnSync(openssl, [
        'req', '-x509', '-newkey', 'rsa:2048', '-sha256', '-nodes', '-days', '730',
        '-subj', '/CN=Pixel Quota Bridge', '-addext', 'subjectAltName=IP:' + address,
        '-keyout', 'key.pem', '-out', 'cert.pem',
      ], { cwd: temporary, windowsHide: true, stdio: 'ignore' });
      if (created.status !== 0) throw new Error('Certificate generation failed. Supply an OpenSSL 3 executable.');
      writeFileSync(join(temporary, 'token.txt'), randomBytes(32).toString('hex'), { mode: 0o600 });
      renameSync(temporary, directory);
    } finally {
      rmSync(temporary, { recursive: true, force: true });
    }
  }
  const key = readFileSync(join(directory, 'key.pem'));
  const cert = readFileSync(join(directory, 'cert.pem'));
  const token = readFileSync(join(directory, 'token.txt'), 'utf8');
  if (!/^[a-f0-9]{64}$/.test(token)) throw new Error('Invalid local bridge token.');
  const certificate = new X509Certificate(cert);
  if (Date.parse(certificate.validTo) <= Date.now()) {
    throw new Error('The bridge certificate has expired. Rename its local state directory and pair again.');
  }
  return { key, cert, token, pin: certificate.fingerprint256.replaceAll(':', '').toLowerCase() };
}

export function quotaServer({ key, cert, token }, read) {
  let cached;
  let inFlight;
  async function sample() {
    if (cached && Date.now() - cached.at < 60_000) return cached.payload;
    if (!inFlight) {
      inFlight = Promise.resolve().then(read).then(payload => {
        cached = { payload, at: Date.now() };
        return payload;
      }).finally(() => { inFlight = undefined; });
    }
    return inFlight;
  }

  const expected = Buffer.from('Bearer ' + token);
  const server = createServer({ key, cert, minVersion: 'TLSv1.2' }, async (request, response) => {
    response.setHeader('Cache-Control', 'no-store');
    if (request.method !== 'GET' || request.url !== '/quota') {
      response.writeHead(404).end();
      return;
    }
    const presented = Buffer.from(request.headers.authorization ?? '');
    if (presented.length !== expected.length || !timingSafeEqual(expected, presented)) {
      response.writeHead(401).end();
      return;
    }
    try {
      const quota = await sample();
      response.writeHead(200, { 'Content-Type': 'application/json' }).end(JSON.stringify(quota));
    } catch {
      response.writeHead(503).end();
    }
  });
  server.headersTimeout = 5000;
  server.requestTimeout = 10_000;
  return server;
}

async function main() {
  const { values } = parseArgs({ options: {
    bind: { type: 'string' }, port: { type: 'string', default: '8843' },
    codex: { type: 'string' }, openssl: { type: 'string', default: 'openssl' },
    once: { type: 'boolean' },
  } });
  if (values.once) {
    console.log(JSON.stringify(await readQuota(values.codex), null, 2));
    return;
  }
  const address = values.bind;
  const port = Number(values.port);
  if (!address || !localAddress(address) || !Number.isInteger(port) || port < 1024 || port > 65535) {
    throw new Error('Use --bind with your private IPv4 address and optionally --port (1024–65535).');
  }
  const identity = credentials(address, values.openssl);
  const server = quotaServer(identity, () => readQuota(values.codex));
  server.on('error', error => {
    console.error(error.message);
    process.exitCode = 1;
  });
  server.listen(port, address, () => {
    console.log('Paste this pairing code into the Android app. Keep it private:');
    console.log('https://' + address + ':' + port + '/quota|' + identity.pin + '|' + identity.token);
  });
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch(error => {
    console.error(error.message);
    process.exitCode = 1;
  });
}

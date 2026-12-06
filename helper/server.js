/* ===== Ketabjoo local helper (zero dependencies, Node >= 16) =====
 *
 * Serves the static app from ../app and proxies /api/proxy/* requests to
 * https://www.samanpl.ir with a persistent cookie jar (ASP.NET_SessionId).
 * Everything runs on this machine only — nothing is hosted anywhere.
 *
 * Run:  node server.js [--open]     (or use START-KETABJOO.bat)
 * Then: the address printed in the console (http://127.0.0.1:8486, or the next free port)
 */
'use strict';

const http = require('http');
const https = require('https');
const fs = require('fs');
const path = require('path');
const { exec } = require('child_process');

const APP_DIR = path.join(__dirname, '..', 'app');
const UPSTREAM_HOST = 'www.samanpl.ir';
const START_PORT = 8486;
const MAX_TRIES = 10;
const OPEN_BROWSER = process.argv.includes('--open');

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.ico': 'image/x-icon',
  '.txt': 'text/plain; charset=utf-8',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.map': 'application/json',
};

/* ---------- tiny cookie jar (single user, single machine) ---------- */
const jar = Object.create(null);

function cookieHeader() {
  return Object.entries(jar).map(([k, v]) => k + '=' + v).join('; ');
}

function rememberCookies(res) {
  const setCookies = res.headers['set-cookie'] || [];
  for (const c of setCookies) {
    const [pair] = c.split(';');
    const idx = pair.indexOf('=');
    if (idx > 0) jar[pair.slice(0, idx).trim()] = pair.slice(idx + 1).trim();
  }
}

/* ---------- upstream proxy ---------- */

/** cb(err, { status, contentType, buffer }); returns the request so the caller can cut it off */
function proxyUpstream(upstreamPath, method, body, cb) {
  const headers = {
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36',
    'Accept': 'application/json, text/javascript, */*; q=0.01',
    'Accept-Language': 'fa-IR,fa;q=0.9',
    'Referer': 'https://www.samanpl.ir/search/professionalsearch/Index',
    'Origin': 'https://www.samanpl.ir',
  };
  if (method === 'POST') headers['Content-Type'] = 'application/x-www-form-urlencoded; charset=UTF-8';
  if (body && body.length) headers['Content-Length'] = Buffer.byteLength(body);
  const cookie = cookieHeader();
  if (cookie) headers['Cookie'] = cookie;

  const req = https.request({
    host: UPSTREAM_HOST,
    path: upstreamPath,
    method,
    headers,
    timeout: 45000,
  }, (res) => {
    rememberCookies(res);
    const chunks = [];
    res.on('data', (c) => chunks.push(c));
    res.on('end', () => {
      console.log('[ketabjoo]', method, upstreamPath.slice(0, 90), '→', res.statusCode,
        '| sent cookie:', cookie ? cookie.slice(0, 40) : 'none',
        '| set-cookie:', JSON.stringify((res.headers['set-cookie'] || []).map(c => c.split(';')[0])),
        '| jar now:', Object.keys(jar).map(k => k + '=' + jar[k].slice(0, 8)).join(' ') || 'empty');
      cb(null, { status: res.statusCode, contentType: res.headers['content-type'], buffer: Buffer.concat(chunks) });
    });
  });
  req.on('timeout', () => req.destroy(new Error('upstream timeout')));
  req.on('error', (e) => cb(e));
  if (body && body.length) req.write(body);
  req.end();
  return req;
}

function sendJson(res, status, obj) {
  const buf = Buffer.from(JSON.stringify(obj), 'utf8');
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(buf);
}

/** cb(err, body) — err is set when the body never arrived completely (client gone, body too large) */
function readBody(req, cb) {
  const chunks = [];
  let size = 0;
  let done = false;
  const finish = (err, body) => { if (done) return; done = true; cb(err, body); };
  req.on('data', (c) => {
    if (done) return;
    size += c.length;
    if (size > 1024 * 1024) { req.destroy(); finish(new Error('body too large')); return; }
    chunks.push(c);
  });
  req.on('end', () => finish(null, Buffer.concat(chunks)));
  req.on('error', (e) => finish(e));
}

/* ---------- static files ---------- */
function serveStatic(res, urlPath) {
  let rel;
  try { rel = decodeURIComponent(urlPath.split('?')[0]); }   // ignore the query string
  catch (_) { res.writeHead(400); res.end('bad request'); return; }
  if (rel.includes('\0')) { res.writeHead(400); res.end('bad request'); return; }
  rel = rel === '/' ? 'index.html' : rel.replace(/^\/+/, '');
  const filePath = path.normalize(path.join(APP_DIR, rel));
  /* normalize() has already folded every ".."; the trailing separator keeps out sibling
     folders whose name merely starts with "app" */
  if (filePath !== APP_DIR && !filePath.startsWith(APP_DIR + path.sep)) {
    res.writeHead(403); res.end('forbidden'); return;
  }
  fs.readFile(filePath, (err, data) => {
    if (err) { res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }); res.end('404 — not found'); return; }
    const type = MIME[path.extname(filePath).toLowerCase()] || 'application/octet-stream';
    res.writeHead(200, { 'Content-Type': type, 'Cache-Control': 'no-cache' });
    res.end(data);
  });
}

/* ---------- opening the browser (--open) ---------- */
function openBrowser(url) {
  const quote = (s) => `"${s}"`;
  const cmd = process.platform === 'win32' ? `start "" ${quote(url)}`
    : process.platform === 'darwin' ? `open ${quote(url)}`
    : `xdg-open ${quote(url)}`;
  const failed = () => console.log('[ketabjoo] could not open the browser — open this address yourself: ' + url);
  /* best effort: a browser that will not start must never take the helper down.
     spawn() throws for some invalid shells and reports other failures through the callback */
  try {
    exec(cmd, (err) => { if (err) failed(); });
  } catch (_) {
    failed();
  }
}

/* ---------- server ---------- */
const server = http.createServer((req, res) => {
  const u = req.url;

  if (u === '/api/health') {
    sendJson(res, 200, { helper: true, upstream: 'https://' + UPSTREAM_HOST });
    return;
  }

  const PROXY_PREFIX = '/api/proxy/';
  if (u.startsWith(PROXY_PREFIX)) {
    readBody(req, (bodyErr, body) => {
      /* A request the browser no longer waits for (a superseded search) must never reach the
         catalog: forwarded without its body it would blank the session's search criteria. */
      if (bodyErr) { res.destroy(); return; }
      const upstreamPath = '/' + u.slice(PROXY_PREFIX.length); // keeps query string, restores leading slash
      const upstream = proxyUpstream(upstreamPath, req.method, body, (err, out) => {
        if (res.writableEnded || res.destroyed) return;   // client went away meanwhile
        if (err || !out || out.status >= 400) {
          const detail = err ? err.message : ('HTTP ' + (out ? out.status : '?'));
          console.error('[ketabjoo] upstream fail:', req.method, upstreamPath, '→', detail,
            out ? String(out.buffer.slice(0, 600)) : '');
          sendJson(res, 502, { error: 'upstream_error', detail });
          return;
        }
        res.writeHead(out.status, { 'Content-Type': out.contentType || 'text/plain; charset=utf-8', 'Cache-Control': 'no-store' });
        res.end(out.buffer);
      });
      res.on('close', () => { if (!res.writableEnded) upstream.destroy(); });
    });
    return;
  }

  if (req.method === 'GET') { serveStatic(res, u); return; }
  sendJson(res, 405, { error: 'method_not_allowed' });
});

let port = START_PORT;
server.on('error', (e) => {
  if (e.code === 'EADDRINUSE' && port < START_PORT + MAX_TRIES) {
    port += 1;
    console.log('[ketabjoo] port busy, trying ' + port + ' …');
    server.listen({ host: '127.0.0.1', port });
  } else {
    console.error('[ketabjoo] fatal:', e.message);
    process.exit(1);
  }
});

server.listen({ host: '127.0.0.1', port: START_PORT }, () => {
  const address = 'http://127.0.0.1:' + port + '/';
  console.log('======================================================');
  console.log('  کتاب‌جو (Ketabjoo) — local helper');
  console.log('  ' + address);
  console.log('  (فقط روی همین کامپیوتر اجرا می‌شود؛ برای بستن Ctrl+C)');
  console.log('======================================================');
  if (OPEN_BROWSER) openBrowser(address);
});

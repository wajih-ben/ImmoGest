// ImmoGest — mini serveur local pour la console de test E1 <-> E3 (test only).
// Sert index.html et relaie /proxy/<service>/* vers les services réels pour éviter CORS.
// Aucune dépendance npm : Node 18+ suffit.
//
// Usage :
//   node test-e1-e3/server.mjs
// Variables d'environnement optionnelles :
//   PORT (défaut 5500), E1_URL, GATEWAY_URL, MAINTENANCE_URL, INCIDENT_URL,
//   RENT_URL, NOTIFICATION_URL, SOAP_URL, PROXY_TIMEOUT_MS.

import http from 'node:http';
import https from 'node:https';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORT = Number(process.env.PORT || 5500);
const TIMEOUT_MS = Number(process.env.PROXY_TIMEOUT_MS || 15000);

// Le Gateway Spring écoute sur 8080 par défaut, comme WildFly : on vise 8091 ici
// (démarre le gateway avec SERVER_PORT=8091 ou passe GATEWAY_URL).
const TARGETS = {
  e1: process.env.E1_URL || 'http://localhost:8080/immogest',
  gateway: process.env.GATEWAY_URL || 'http://localhost:8091',
  maintenance: process.env.MAINTENANCE_URL || 'http://localhost:8081',
  incident: process.env.INCIDENT_URL || 'http://localhost:8082',
  rent: process.env.RENT_URL || 'http://localhost:8083',
  notification: process.env.NOTIFICATION_URL || 'http://localhost:8084',
  soap: process.env.SOAP_URL || 'http://localhost:8085'
};

function sendJson(res, status, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store'
  });
  res.end(body);
}

function proxy(req, res, url) {
  const parts = url.pathname.split('/').filter(Boolean); // ['proxy', service, ...reste]
  const svc = parts[1];
  const targetBase = TARGETS[svc];
  if (!targetBase) {
    return sendJson(res, 404, { error: 'unknown_proxy_target', service: svc });
  }

  let target;
  try {
    target = new URL(targetBase);
  } catch {
    return sendJson(res, 500, { error: 'invalid_proxy_target', service: svc, target: targetBase });
  }

  const restPath = '/' + parts.slice(2).join('/');
  const basePath = target.pathname.replace(/\/+$/, '');
  target.pathname = basePath + restPath;
  target.search = url.search;

  const headers = {};
  for (const name of ['authorization', 'content-type', 'accept', 'x-correlation-id']) {
    if (req.headers[name]) headers[name] = req.headers[name];
  }
  headers.host = target.host;

  console.log(`${new Date().toISOString()}  ${req.method} /proxy/${svc}${restPath}${url.search} -> ${target.origin}${target.pathname}${url.search}`);

  const client = target.protocol === 'https:' ? https : http;
  let timedOut = false;

  const upstream = client.request(target, { method: req.method, headers, timeout: TIMEOUT_MS }, (upRes) => {
    const outHeaders = {};
    for (const name of ['content-type', 'content-length', 'location', 'x-correlation-id', 'www-authenticate']) {
      if (upRes.headers[name]) outHeaders[name] = upRes.headers[name];
    }
    outHeaders['cache-control'] = 'no-store';
    res.writeHead(upRes.statusCode || 502, outHeaders);
    upRes.pipe(res);
  });

  upstream.on('timeout', () => {
    timedOut = true;
    upstream.destroy(new Error('upstream_timeout'));
  });

  upstream.on('error', (err) => {
    if (res.headersSent) {
      res.destroy();
      return;
    }
    const isTimeout = timedOut || /timeout/i.test(err.message || '');
    sendJson(res, isTimeout ? 504 : 502, {
      error: isTimeout ? 'upstream_timeout' : 'upstream_unreachable',
      service: svc,
      target: target.origin + basePath,
      detail: isTimeout
        ? `Aucune réponse en ${TIMEOUT_MS} ms`
        : (err.code === 'ECONNREFUSED' ? 'Connexion refusée — le service est-il démarré ?' : err.message)
    });
  });

  if (req.method === 'GET' || req.method === 'HEAD') upstream.end();
  else req.pipe(upstream);
}

const server = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);

    if (url.pathname.startsWith('/proxy/')) {
      proxy(req, res, url);
      return;
    }

    if (url.pathname === '/__proxy_info') {
      sendJson(res, 200, { proxy: true, port: PORT, targets: TARGETS });
      return;
    }

    if (req.method !== 'GET' && req.method !== 'HEAD') {
      sendJson(res, 405, { error: 'method_not_allowed' });
      return;
    }

    if (url.pathname === '/' || url.pathname === '/index.html') {
      const html = await readFile(path.join(__dirname, 'index.html'));
      res.writeHead(200, {
        'Content-Type': 'text/html; charset=utf-8',
        'Cache-Control': 'no-store'
      });
      res.end(html);
      return;
    }

    if (url.pathname === '/favicon.ico') {
      res.writeHead(204);
      res.end();
      return;
    }

    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Not found');
  } catch (err) {
    console.error('Erreur serveur locale :', err);
    if (!res.headersSent) sendJson(res, 500, { error: 'local_server_error', detail: String(err.message || err) });
    else res.destroy();
  }
});

server.listen(PORT, '127.0.0.1', () => {
  console.log('============================================================');
  console.log('  ImmoGest - Console de test E1 <-> E3 (test only)');
  console.log(`  Ouvrir : http://localhost:${PORT}`);
  console.log('  Cibles proxy :');
  for (const [svc, target] of Object.entries(TARGETS)) {
    console.log(`    /proxy/${svc.padEnd(12)} -> ${target}`);
  }
  console.log('  Ctrl+C pour arrêter.');
  console.log('============================================================');
});

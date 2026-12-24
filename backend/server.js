const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { URL } = require('node:url');
const { COLLECTIONS, COLLECTION_LABELS, ShopDatabaseManager, sanitizeShopId, isValidCollection } = require('./db');

// Load .env if present (zero dependency parser)
function loadDotEnv() {
  const envPath = path.join(__dirname, '.env');
  if (!fs.existsSync(envPath)) return;
  const lines = fs.readFileSync(envPath, 'utf8').split(/\r?\n/);
  for (const line of lines) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#')) continue;
    const eq = trimmed.indexOf('=');
    if (eq <= 0) continue;
    const key = trimmed.slice(0, eq).trim();
    const val = trimmed.slice(eq + 1).trim().replace(/^['"]|['"]$/g, '');
    if (!(key in process.env)) process.env[key] = val;
  }
}

loadDotEnv();

const PORT = Number(process.env.PORT || 4000);
const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, 'data');
const CORS_ORIGIN = process.env.CORS_ORIGIN || '*';
const ADMIN_API_KEY = (process.env.ADMIN_API_KEY || '').trim() || crypto.randomBytes(24).toString('hex');
const SYNC_SECRET = (process.env.SYNC_SECRET || '').trim() || crypto.randomBytes(32).toString('hex');

if (!process.env.ADMIN_API_KEY) {
  console.warn('[SECURITY] ADMIN_API_KEY not set in environment. Generated temporary key for this session:');
  console.warn(`           ADMIN_API_KEY=${ADMIN_API_KEY}`);
}
if (!process.env.SYNC_SECRET) {
  console.warn('[SECURITY] SYNC_SECRET not set in environment. Using temporary session secret (set SYNC_SECRET in .env for persistent shop tokens).');
}

const dbManager = new ShopDatabaseManager(DATA_DIR);
const publicIndexPath = path.join(__dirname, 'public', 'index.html');

function safeEqual(a, b) {
  const ab = Buffer.from(String(a || ''));
  const bb = Buffer.from(String(b || ''));
  if (ab.length !== bb.length || ab.length === 0) return false;
  return crypto.timingSafeEqual(ab, bb);
}

// HMAC-SHA256 stateless shop token (no external JWT library required)
function signShopToken(shopId, ttlDays = 365) {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const nowSec = Math.floor(Date.now() / 1000);
  const payload = Buffer.from(JSON.stringify({
    shopId: sanitizeShopId(shopId),
    role: 'shop',
    iat: nowSec,
    exp: nowSec + ttlDays * 86400
  })).toString('base64url');
  const sig = crypto.createHmac('sha256', SYNC_SECRET).update(`${header}.${payload}`).digest('base64url');
  return `${header}.${payload}.${sig}`;
}

function verifyShopToken(token) {
  const parts = String(token || '').split('.');
  if (parts.length !== 3) return null;
  const [header, payload, sig] = parts;
  const expected = crypto.createHmac('sha256', SYNC_SECRET).update(`${header}.${payload}`).digest('base64url');
  if (!safeEqual(sig, expected)) return null;
  try {
    const claims = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8'));
    if (claims.exp && claims.exp < Math.floor(Date.now() / 1000)) return null;
    if (!claims.shopId) return null;
    return claims;
  } catch {
    return null;
  }
}

function getBearerToken(req) {
  const auth = String(req.headers.authorization || '');
  if (auth.toLowerCase().startsWith('bearer ')) return auth.slice(7).trim();
  const keyHeader = String(req.headers['x-admin-key'] || '').trim();
  return keyHeader;
}

function authorizeAdmin(req) {
  const token = getBearerToken(req);
  return safeEqual(token, ADMIN_API_KEY);
}

function authorizeSync(req, requestedShopId) {
  const token = getBearerToken(req);
  if (safeEqual(token, ADMIN_API_KEY)) {
    return { ok: true, role: 'admin', shopId: sanitizeShopId(requestedShopId) };
  }
  const claims = verifyShopToken(token);
  if (claims) {
    const targetId = requestedShopId ? sanitizeShopId(requestedShopId) : claims.shopId;
    if (targetId !== claims.shopId) {
      return { ok: false, status: 403, error: 'Token is scoped to a different shop database.' };
    }
    return { ok: true, role: 'shop', shopId: claims.shopId };
  }
  return { ok: false, status: 401, error: 'Unauthorized. Provide valid Shop Sync Token or Admin API Key.' };
}

function setCors(res) {
  res.setHeader('Access-Control-Allow-Origin', CORS_ORIGIN);
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization, X-Admin-Key');
}

function sendJson(res, status, data) {
  setCors(res);
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify(data));
}

function readJsonBody(req, maxBytes = 15 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > maxBytes) {
        reject(new Error('Payload too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8').trim();
      if (!raw) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new Error('Invalid JSON body'));
      }
    });
    req.on('error', reject);
  });
}

function createServer() {
  return http.createServer(async (req, res) => {
    setCors(res);
    if (req.method === 'OPTIONS') {
      res.writeHead(204);
      res.end();
      return;
    }

    const urlObj = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
    const pathname = urlObj.pathname;

    try {
      // Serve built-in Admin Web Dashboard
      if (req.method === 'GET' && (pathname === '/' || pathname === '/admin' || pathname === '/admin/')) {
        if (fs.existsSync(publicIndexPath)) {
          res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
          res.end(fs.readFileSync(publicIndexPath));
        } else {
          sendJson(res, 200, { ok: true, message: 'ElectroPOS Node Sync Server is running.' });
        }
        return;
      }

      // Public health check
      if (req.method === 'GET' && pathname === '/api/health') {
        sendJson(res, 200, {
          ok: true,
          mode: 'node-sqlite-per-shop',
          googleRequired: false,
          collections: COLLECTIONS,
          serverTime: Date.now()
        });
        return;
      }

      // Optional Shop Email + Password login to issue a shop-scoped token (no Google!)
      if (req.method === 'POST' && pathname === '/api/auth/shop-token') {
        const body = await readJsonBody(req);
        const shop = dbManager.findShopByEmailAndPassword(body.email, body.password);
        if (!shop) {
          sendJson(res, 401, { ok: false, error: 'Invalid shop email or password.' });
          return;
        }
        const token = signShopToken(shop.shopId);
        sendJson(res, 200, { ok: true, token, shop });
        return;
      }

      // Direct Android Auto-Sync Batch Endpoint (NO Google login required)
      if (req.method === 'POST' && pathname === '/api/sync/batch') {
        const body = await readJsonBody(req);
        const auth = authorizeSync(req, body.shopId);
        if (!auth.ok) {
          sendJson(res, auth.status, { ok: false, error: auth.error });
          return;
        }
        const result = dbManager.syncBatch({
          shopId: auth.shopId,
          shopName: body.shopName || auth.shopId,
          batchUuid: body.batchUuid,
          payload: body
        });
        sendJson(res, 200, { ok: true, ...result });
        return;
      }

      // Direct Android Full Restore / Pull Endpoint
      if (req.method === 'GET' && pathname === '/api/sync/pull') {
        const reqShopId = urlObj.searchParams.get('shopId') || '';
        const auth = authorizeSync(req, reqShopId);
        if (!auth.ok) {
          sendJson(res, auth.status, { ok: false, error: auth.error });
          return;
        }
        const data = dbManager.pullShopData(auth.shopId);
        sendJson(res, 200, { ok: true, ...data });
        return;
      }

      // --- ADMIN API (Master Key Required) ---
      if (pathname.startsWith('/api/admin/')) {
        if (!authorizeAdmin(req)) {
          sendJson(res, 401, { ok: false, error: 'Invalid Admin API Key.' });
          return;
        }

        // GET /api/admin/shops
        if (req.method === 'GET' && pathname === '/api/admin/shops') {
          sendJson(res, 200, {
            ok: true,
            collections: COLLECTIONS.map((key) => ({ key, label: COLLECTION_LABELS[key] })),
            shops: dbManager.listShops()
          });
          return;
        }

        // POST /api/admin/shops (create/update shop + optionally set password & return sync token)
        if (req.method === 'POST' && pathname === '/api/admin/shops') {
          const body = await readJsonBody(req);
          if (!body.shopName && !body.shopId) {
            sendJson(res, 400, { ok: false, error: 'shopName or shopId is required.' });
            return;
          }
          const rawId = body.shopId || body.shopName.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '') || `shop_${Date.now()}`;
          const shop = dbManager.ensureShopRegistered({
            shopId: rawId,
            shopName: body.shopName,
            ownerName: body.ownerName,
            loginEmail: body.loginEmail,
            currencySymbol: body.currencySymbol,
            password: body.password
          });
          const syncToken = signShopToken(shop.shopId);
          sendJson(res, 200, { ok: true, shop, syncToken });
          return;
        }

        // POST /api/admin/shops/:shopId/token
        const tokenMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)\/token$/);
        if (req.method === 'POST' && tokenMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(tokenMatch[1]));
          const shop = dbManager.getShopRow(shopId);
          if (!shop) {
            sendJson(res, 404, { ok: false, error: 'Shop not found.' });
            return;
          }
          sendJson(res, 200, { ok: true, shopId, token: signShopToken(shopId) });
          return;
        }

        // POST /api/admin/shops/:shopId/password
        const pwMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)\/password$/);
        if (req.method === 'POST' && pwMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(pwMatch[1]));
          const body = await readJsonBody(req);
          if (!body.newPassword || String(body.newPassword).length < 4) {
            sendJson(res, 400, { ok: false, error: 'Password must be at least 4 characters.' });
            return;
          }
          const updated = dbManager.resetShopPassword(shopId, String(body.newPassword));
          if (!updated) {
            sendJson(res, 404, { ok: false, error: 'Shop not found.' });
            return;
          }
          sendJson(res, 200, { ok: true, shopId });
          return;
        }

        // GET /api/admin/shops/:shopId/download-db
        const dlMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)\/download-db$/);
        if (req.method === 'GET' && dlMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(dlMatch[1]));
          const { fullPath, fileName } = dbManager.getShopDbPath(shopId);
          if (!fs.existsSync(fullPath)) {
            sendJson(res, 404, { ok: false, error: 'Database file not found.' });
            return;
          }
          setCors(res);
          res.writeHead(200, {
            'Content-Type': 'application/octet-stream',
            'Content-Disposition': `attachment; filename="${fileName}"`
          });
          fs.createReadStream(fullPath).pipe(res);
          return;
        }

        // DELETE /api/admin/shops/:shopId/:collection/:uuid
        const delRecMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)\/([^/]+)\/([^/]+)$/);
        if (req.method === 'DELETE' && delRecMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(delRecMatch[1]));
          const collection = decodeURIComponent(delRecMatch[2]);
          const uuid = decodeURIComponent(delRecMatch[3]);
          if (!isValidCollection(collection)) {
            sendJson(res, 400, { ok: false, error: 'Invalid collection.' });
            return;
          }
          const deleted = dbManager.deleteRecord(shopId, collection, uuid);
          sendJson(res, 200, { ok: true, deleted });
          return;
        }

        // GET /api/admin/shops/:shopId/:collection OR DELETE clear collection
        const colMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)\/([^/]+)$/);
        if (colMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(colMatch[1]));
          const collection = decodeURIComponent(colMatch[2]);
          if (!isValidCollection(collection)) {
            sendJson(res, 400, { ok: false, error: 'Invalid collection.' });
            return;
          }
          if (req.method === 'GET') {
            const q = urlObj.searchParams.get('q') || '';
            const records = dbManager.listCollectionRecords(shopId, collection, q);
            sendJson(res, 200, { ok: true, shopId, collection, records });
            return;
          }
          if (req.method === 'DELETE') {
            const deleted = dbManager.clearCollection(shopId, collection);
            sendJson(res, 200, { ok: true, shopId, collection, deleted });
            return;
          }
        }

        // DELETE /api/admin/shops/:shopId
        const shopMatch = pathname.match(/^\/api\/admin\/shops\/([^/]+)$/);
        if (req.method === 'DELETE' && shopMatch) {
          const shopId = sanitizeShopId(decodeURIComponent(shopMatch[1]));
          const removed = dbManager.deleteShop(shopId, true);
          sendJson(res, 200, { ok: removed, shopId });
          return;
        }
      }

      sendJson(res, 404, { ok: false, error: 'Route not found.' });
    } catch (err) {
      console.error('[SERVER ERROR]', err);
      sendJson(res, 500, { ok: false, error: err.message || 'Internal server error' });
    }
  });
}

if (require.main === module) {
  const server = createServer();
  server.listen(PORT, '0.0.0.0', () => {
    console.log(`ElectroPOS Node.js Sync Server running on http://0.0.0.0:${PORT}`);
    console.log(`Data directory: ${path.resolve(DATA_DIR)} (per-shop SQLite DBs in /shops)`);
    console.log(`Admin Console:  http://localhost:${PORT}/`);
  });
  process.on('SIGTERM', () => {
    dbManager.closeAll();
    server.close(() => process.exit(0));
  });
}

module.exports = { createServer, dbManager, signShopToken, ADMIN_API_KEY, SYNC_SECRET };

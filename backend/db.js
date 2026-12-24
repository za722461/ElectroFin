const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');

const COLLECTIONS = [
  'products',
  'customers',
  'suppliers',
  'purchases',
  'supplier_payments',
  'sales',
  'installment_contracts',
  'installment_payments',
  'expenses',
  'cashbook_entries',
  'returns_warranty'
];

const COLLECTION_LABELS = {
  products: 'Products',
  customers: 'Customers',
  suppliers: 'Suppliers',
  purchases: 'Purchases',
  supplier_payments: 'Supplier Payments',
  sales: 'Sales',
  installment_contracts: 'Installment Contracts',
  installment_payments: 'Installment Payments',
  expenses: 'Expenses',
  cashbook_entries: 'Cashbook Entries',
  returns_warranty: 'Returns & Warranty'
};

function sanitizeShopId(raw) {
  const cleaned = String(raw || '').trim().replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 128);
  return cleaned || 'default_shop';
}

function sanitizeUuid(raw) {
  const cleaned = String(raw || '').trim().replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 128);
  return cleaned || crypto.randomUUID();
}

function isValidCollection(col) {
  return COLLECTIONS.includes(col);
}

function hashPasswordScrypt(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const hash = crypto.scryptSync(String(password), salt, 64).toString('hex');
  return { salt, hash };
}

function verifyPasswordScrypt(password, salt, expectedHash) {
  if (!salt || !expectedHash) return false;
  try {
    const derived = crypto.scryptSync(String(password), String(salt), 64);
    const expected = Buffer.from(String(expectedHash), 'hex');
    if (derived.length !== expected.length) return false;
    return crypto.timingSafeEqual(derived, expected);
  } catch {
    return false;
  }
}

function extractSummaryFields(col, rec) {
  switch (col) {
    case 'products':
      return {
        title: String(rec.name || rec.uuid || ''),
        subtitle: [rec.brand, rec.modelNumber, rec.category].filter(Boolean).join(' • '),
        amount: Number(rec.retailPrice ?? 0) || 0,
        recordDate: Number(rec.updatedAt ?? rec.purchaseDate ?? Date.now()) || Date.now()
      };
    case 'customers':
      return {
        title: String(rec.name || rec.uuid || ''),
        subtitle: [rec.mobile, rec.cnic, rec.city].filter(Boolean).join(' • '),
        amount: 0,
        recordDate: Number(rec.updatedAt ?? Date.now()) || Date.now()
      };
    case 'suppliers':
      return {
        title: String(rec.name || rec.uuid || ''),
        subtitle: [rec.phone, rec.contactPerson].filter(Boolean).join(' • '),
        amount: Number((rec.totalPurchased ?? 0) - (rec.totalPaid ?? 0)) || 0,
        recordDate: Number(rec.updatedAt ?? Date.now()) || Date.now()
      };
    case 'purchases':
      return {
        title: String(rec.invoiceNumber || rec.uuid || ''),
        subtitle: String(rec.supplierName || ''),
        amount: Number(rec.totalAmount ?? 0) || 0,
        recordDate: Number(rec.purchaseDate ?? Date.now()) || Date.now()
      };
    case 'supplier_payments':
      return {
        title: String(rec.supplierName || rec.uuid || ''),
        subtitle: [rec.paymentMethod, rec.reference].filter(Boolean).join(' • '),
        amount: Number(rec.amount ?? 0) || 0,
        recordDate: Number(rec.paymentDate ?? Date.now()) || Date.now()
      };
    case 'sales':
      return {
        title: String(rec.invoiceNumber || rec.uuid || ''),
        subtitle: [rec.saleType, rec.customerName, rec.paymentMethod].filter(Boolean).join(' • '),
        amount: Number(rec.grandTotal ?? 0) || 0,
        recordDate: Number(rec.saleDate ?? Date.now()) || Date.now()
      };
    case 'installment_contracts':
      return {
        title: String(rec.customerName || rec.invoiceNumber || rec.uuid || ''),
        subtitle: [rec.productName, rec.status, rec.customerPhone].filter(Boolean).join(' • '),
        amount: Number(rec.remainingAmount ?? 0) || 0,
        recordDate: Number(rec.agreementDate ?? rec.startDate ?? Date.now()) || Date.now()
      };
    case 'installment_payments':
      return {
        title: String(rec.customerName || rec.receiptNumber || rec.uuid || ''),
        subtitle: [rec.invoiceNumber, rec.paymentMethod].filter(Boolean).join(' • '),
        amount: Number((rec.amountPaid ?? 0) + (rec.lateFeePaid ?? 0)) || 0,
        recordDate: Number(rec.paymentDate ?? Date.now()) || Date.now()
      };
    case 'expenses':
      return {
        title: String(rec.category || rec.uuid || ''),
        subtitle: [rec.description, rec.paymentMethod].filter(Boolean).join(' • '),
        amount: Number(rec.amount ?? 0) || 0,
        recordDate: Number(rec.expenseDate ?? Date.now()) || Date.now()
      };
    case 'cashbook_entries':
      return {
        title: `${rec.type || 'ENTRY'} • ${rec.category || ''}`,
        subtitle: [rec.description, rec.paymentMethod].filter(Boolean).join(' • '),
        amount: Number(rec.amount ?? 0) || 0,
        recordDate: Number(rec.entryDate ?? Date.now()) || Date.now()
      };
    case 'returns_warranty':
      return {
        title: String(rec.productName || rec.uuid || ''),
        subtitle: [rec.claimType, rec.status, rec.customerName].filter(Boolean).join(' • '),
        amount: Number(rec.refundAmount ?? 0) || 0,
        recordDate: Number(rec.createdAt ?? Date.now()) || Date.now()
      };
    default:
      return { title: String(rec.uuid || ''), subtitle: '', amount: 0, recordDate: Date.now() };
  }
}

class ShopDatabaseManager {
  constructor(dataDir) {
    this.dataDir = path.resolve(dataDir);
    this.shopsDir = path.join(this.dataDir, 'shops');
    fs.mkdirSync(this.shopsDir, { recursive: true });

    this.masterPath = path.join(this.dataDir, 'master.db');
    this.master = new DatabaseSync(this.masterPath);
    this.master.exec('PRAGMA journal_mode = WAL;');
    this.master.exec(`
      CREATE TABLE IF NOT EXISTS shops (
        shop_id TEXT PRIMARY KEY,
        shop_name TEXT NOT NULL,
        owner_name TEXT NOT NULL DEFAULT 'Shop Owner',
        login_email TEXT NOT NULL DEFAULT '',
        password_salt TEXT NOT NULL DEFAULT '',
        password_hash TEXT NOT NULL DEFAULT '',
        currency_symbol TEXT NOT NULL DEFAULT 'Rs.',
        active INTEGER NOT NULL DEFAULT 1,
        db_file TEXT NOT NULL,
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL,
        last_sync_at INTEGER NOT NULL DEFAULT 0
      );

      CREATE TABLE IF NOT EXISTS sync_logs (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        shop_id TEXT NOT NULL,
        batch_uuid TEXT NOT NULL,
        items_synced INTEGER NOT NULL,
        synced_at INTEGER NOT NULL
      );
    `);

    this.shopConnections = new Map();
  }

  getShopDbPath(shopId) {
    const safeId = sanitizeShopId(shopId);
    const fullPath = path.resolve(this.shopsDir, `${safeId}.db`);
    if (!fullPath.startsWith(this.shopsDir + path.sep)) {
      throw new Error('Invalid shop ID path');
    }
    return { safeId, fullPath, fileName: `${safeId}.db` };
  }

  getShopDb(shopId) {
    const { safeId, fullPath } = this.getShopDbPath(shopId);
    if (this.shopConnections.has(safeId)) {
      return this.shopConnections.get(safeId);
    }
    const db = new DatabaseSync(fullPath);
    db.exec('PRAGMA journal_mode = WAL;');
    db.exec(`
      CREATE TABLE IF NOT EXISTS records (
        collection_name TEXT NOT NULL,
        uuid TEXT NOT NULL,
        title TEXT NOT NULL DEFAULT '',
        subtitle TEXT NOT NULL DEFAULT '',
        amount REAL NOT NULL DEFAULT 0,
        record_date INTEGER NOT NULL DEFAULT 0,
        payload_json TEXT NOT NULL,
        synced_at INTEGER NOT NULL,
        PRIMARY KEY (collection_name, uuid)
      );
      CREATE INDEX IF NOT EXISTS idx_records_col_date ON records(collection_name, record_date DESC);
    `);
    this.shopConnections.set(safeId, db);
    return db;
  }

  ensureShopRegistered({ shopId, shopName, ownerName, loginEmail, currencySymbol, password }) {
    const { safeId, fileName } = this.getShopDbPath(shopId);
    const now = Date.now();
    const existing = this.master.prepare('SELECT * FROM shops WHERE shop_id = ?').get(safeId);
    if (!existing) {
      const pw = password ? hashPasswordScrypt(password) : { salt: '', hash: '' };
      this.master.prepare(`
        INSERT INTO shops (shop_id, shop_name, owner_name, login_email, password_salt, password_hash, currency_symbol, active, db_file, created_at, updated_at, last_sync_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, 0)
      `).run(
        safeId,
        String(shopName || safeId).slice(0, 200),
        String(ownerName || 'Shop Owner').slice(0, 200),
        String(loginEmail || '').trim().toLowerCase().slice(0, 200),
        pw.salt,
        pw.hash,
        String(currencySymbol || 'Rs.').slice(0, 16),
        fileName,
        now,
        now
      );
    } else if (shopName || ownerName || loginEmail || currencySymbol || password) {
      const nextName = shopName ? String(shopName).slice(0, 200) : existing.shop_name;
      const nextOwner = ownerName ? String(ownerName).slice(0, 200) : existing.owner_name;
      const nextEmail = loginEmail ? String(loginEmail).trim().toLowerCase().slice(0, 200) : existing.login_email;
      const nextCurr = currencySymbol ? String(currencySymbol).slice(0, 16) : existing.currency_symbol;
      let salt = existing.password_salt;
      let hash = existing.password_hash;
      if (password) {
        const pw = hashPasswordScrypt(password);
        salt = pw.salt;
        hash = pw.hash;
      }
      this.master.prepare(`
        UPDATE shops
        SET shop_name = ?, owner_name = ?, login_email = ?, password_salt = ?, password_hash = ?, currency_symbol = ?, updated_at = ?
        WHERE shop_id = ?
      `).run(nextName, nextOwner, nextEmail, salt, hash, nextCurr, now, safeId);
    }
    // Guarantee the isolated per-shop SQLite file exists on disk immediately
    this.getShopDb(safeId);
    return this.getShopRow(safeId);
  }

  getShopRow(shopId) {
    const { safeId } = this.getShopDbPath(shopId);
    const row = this.master.prepare('SELECT * FROM shops WHERE shop_id = ?').get(safeId);
    if (!row) return null;
    return {
      shopId: row.shop_id,
      shopName: row.shop_name,
      ownerName: row.owner_name,
      loginEmail: row.login_email,
      currencySymbol: row.currency_symbol,
      active: Boolean(row.active),
      dbFile: row.db_file,
      createdAt: row.created_at,
      updatedAt: row.updated_at,
      lastSyncAt: row.last_sync_at
    };
  }

  findShopByEmailAndPassword(email, password) {
    const cleanEmail = String(email || '').trim().toLowerCase();
    if (!cleanEmail || !password) return null;
    const row = this.master.prepare('SELECT * FROM shops WHERE LOWER(login_email) = ? LIMIT 1').get(cleanEmail);
    if (!row || !row.active) return null;
    if (!verifyPasswordScrypt(password, row.password_salt, row.password_hash)) return null;
    return this.getShopRow(row.shop_id);
  }

  resetShopPassword(shopId, newPassword) {
    const { safeId } = this.getShopDbPath(shopId);
    const existing = this.master.prepare('SELECT shop_id FROM shops WHERE shop_id = ?').get(safeId);
    if (!existing) return false;
    const { salt, hash } = hashPasswordScrypt(newPassword);
    this.master.prepare('UPDATE shops SET password_salt = ?, password_hash = ?, updated_at = ? WHERE shop_id = ?')
      .run(salt, hash, Date.now(), safeId);
    return true;
  }

  getCollectionCounts(shopId) {
    const db = this.getShopDb(shopId);
    const rows = db.prepare('SELECT collection_name, COUNT(*) AS cnt FROM records GROUP BY collection_name').all();
    const counts = {};
    for (const c of COLLECTIONS) counts[c] = 0;
    let total = 0;
    for (const r of rows) {
      if (isValidCollection(r.collection_name)) {
        counts[r.collection_name] = Number(r.cnt) || 0;
        total += Number(r.cnt) || 0;
      }
    }
    return { counts, total };
  }

  listShops() {
    const rows = this.master.prepare('SELECT * FROM shops ORDER BY last_sync_at DESC, updated_at DESC').all();
    return rows.map((row) => {
      const { counts, total } = this.getCollectionCounts(row.shop_id);
      return {
        shopId: row.shop_id,
        shopName: row.shop_name,
        ownerName: row.owner_name,
        loginEmail: row.login_email,
        currencySymbol: row.currency_symbol,
        active: Boolean(row.active),
        dbFile: row.db_file,
        createdAt: row.created_at,
        updatedAt: row.updated_at,
        lastSyncAt: row.last_sync_at,
        totalRecords: total,
        counts
      };
    });
  }

  syncBatch({ shopId, shopName, batchUuid, payload }) {
    const { safeId, fileName } = this.getShopDbPath(shopId);
    this.ensureShopRegistered({ shopId: safeId, shopName });
    const db = this.getShopDb(safeId);
    const now = Date.now();
    const upsert = db.prepare(`
      INSERT INTO records (collection_name, uuid, title, subtitle, amount, record_date, payload_json, synced_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(collection_name, uuid) DO UPDATE SET
        title = excluded.title,
        subtitle = excluded.subtitle,
        amount = excluded.amount,
        record_date = excluded.record_date,
        payload_json = excluded.payload_json,
        synced_at = excluded.synced_at
    `);

    let syncedCount = 0;
    db.exec('BEGIN');
    try {
      for (const col of COLLECTIONS) {
        const items = Array.isArray(payload[col]) ? payload[col] : [];
        for (const rawItem of items) {
          if (!rawItem || typeof rawItem !== 'object') continue;
          const uuid = sanitizeUuid(rawItem.uuid);
          const item = { ...rawItem, uuid };
          const summary = extractSummaryFields(col, item);
          upsert.run(
            col,
            uuid,
            summary.title.slice(0, 200),
            summary.subtitle.slice(0, 300),
            summary.amount,
            summary.recordDate,
            JSON.stringify(item),
            now
          );
          syncedCount++;
        }
      }
      db.exec('COMMIT');
    } catch (err) {
      db.exec('ROLLBACK');
      throw err;
    }

    this.master.prepare('UPDATE shops SET last_sync_at = ?, updated_at = ? WHERE shop_id = ?').run(now, now, safeId);
    this.master.prepare('INSERT INTO sync_logs (shop_id, batch_uuid, items_synced, synced_at) VALUES (?, ?, ?, ?)')
      .run(safeId, String(batchUuid || crypto.randomUUID()).slice(0, 128), syncedCount, now);

    const { counts, total } = this.getCollectionCounts(safeId);
    return { shopId: safeId, dbFile: fileName, syncedCount, totalRecords: total, counts };
  }

  pullShopData(shopId) {
    const { safeId, fileName } = this.getShopDbPath(shopId);
    const db = this.getShopDb(safeId);
    const result = { shopId: safeId, dbFile: fileName };
    for (const col of COLLECTIONS) {
      const rows = db.prepare('SELECT payload_json FROM records WHERE collection_name = ? ORDER BY record_date DESC').all(col);
      result[col] = rows.map((r) => {
        try { return JSON.parse(r.payload_json); } catch { return null; }
      }).filter(Boolean);
    }
    return result;
  }

  listCollectionRecords(shopId, collection, search = '') {
    if (!isValidCollection(collection)) throw new Error('Invalid collection name');
    const db = this.getShopDb(shopId);
    const q = String(search || '').trim().toLowerCase();
    let rows;
    if (q) {
      const like = `%${q}%`;
      rows = db.prepare(`
        SELECT uuid, title, subtitle, amount, record_date, payload_json, synced_at
        FROM records
        WHERE collection_name = ? AND (LOWER(title) LIKE ? OR LOWER(subtitle) LIKE ? OR LOWER(uuid) LIKE ?)
        ORDER BY record_date DESC
        LIMIT 500
      `).all(collection, like, like, like);
    } else {
      rows = db.prepare(`
        SELECT uuid, title, subtitle, amount, record_date, payload_json, synced_at
        FROM records
        WHERE collection_name = ?
        ORDER BY record_date DESC
        LIMIT 500
      `).all(collection);
    }
    return rows.map((r) => ({
      uuid: r.uuid,
      title: r.title,
      subtitle: r.subtitle,
      amount: r.amount,
      recordDate: r.record_date,
      syncedAt: r.synced_at,
      data: (() => { try { return JSON.parse(r.payload_json); } catch { return {}; } })()
    }));
  }

  deleteRecord(shopId, collection, uuid) {
    if (!isValidCollection(collection)) throw new Error('Invalid collection name');
    const db = this.getShopDb(shopId);
    const res = db.prepare('DELETE FROM records WHERE collection_name = ? AND uuid = ?')
      .run(collection, sanitizeUuid(uuid));
    return Number(res.changes || 0);
  }

  clearCollection(shopId, collection) {
    if (!isValidCollection(collection)) throw new Error('Invalid collection name');
    const db = this.getShopDb(shopId);
    const res = db.prepare('DELETE FROM records WHERE collection_name = ?').run(collection);
    return Number(res.changes || 0);
  }

  deleteShop(shopId, removeDbFile = true) {
    const { safeId, fullPath } = this.getShopDbPath(shopId);
    if (this.shopConnections.has(safeId)) {
      try { this.shopConnections.get(safeId).close(); } catch {}
      this.shopConnections.delete(safeId);
    }
    this.master.prepare('DELETE FROM sync_logs WHERE shop_id = ?').run(safeId);
    const res = this.master.prepare('DELETE FROM shops WHERE shop_id = ?').run(safeId);
    if (removeDbFile) {
      for (const suffix of ['', '-wal', '-shm']) {
        const p = fullPath + suffix;
        if (fs.existsSync(p)) {
          try { fs.unlinkSync(p); } catch {}
        }
      }
    }
    return Number(res.changes || 0) > 0;
  }

  closeAll() {
    for (const db of this.shopConnections.values()) {
      try { db.close(); } catch {}
    }
    this.shopConnections.clear();
    try { this.master.close(); } catch {}
  }
}

module.exports = {
  COLLECTIONS,
  COLLECTION_LABELS,
  ShopDatabaseManager,
  sanitizeShopId,
  isValidCollection
};

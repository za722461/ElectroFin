const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'electropos-node-test-'));
process.env.DATA_DIR = tmpDir;
process.env.ADMIN_API_KEY = 'test-admin-key-12345';
process.env.SYNC_SECRET = 'test-hmac-secret-67890';

const { createServer, dbManager } = require('./server');

async function run() {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const port = server.address().port;
  const base = `http://127.0.0.1:${port}`;
  const adminHeaders = {
    'Authorization': `Bearer ${process.env.ADMIN_API_KEY}`,
    'Content-Type': 'application/json'
  };

  try {
    // 1. Health check
    let res = await fetch(`${base}/api/health`);
    assert.equal(res.status, 200);
    let data = await res.json();
    assert.equal(data.ok, true);
    assert.equal(data.googleRequired, false);

    // 2. Reject unauthorized sync
    res = await fetch(`${base}/api/sync/batch`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ shopId: 'shop_a', products: [] })
    });
    assert.equal(res.status, 401);

    // 3. Create Shop A and Shop B (isolated DB files!)
    res = await fetch(`${base}/api/admin/shops`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ shopId: 'shop_a', shopName: 'Alpha Mobiles', loginEmail: 'alpha@test.com', password: 'pw1' })
    });
    const shopA = await res.json();
    assert.equal(shopA.ok, true);
    assert.ok(fs.existsSync(path.join(tmpDir, 'shops', 'shop_a.db')));

    res = await fetch(`${base}/api/admin/shops`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ shopId: 'shop_b', shopName: 'Beta Solar', loginEmail: 'beta@test.com', password: 'pw2' })
    });
    const shopB = await res.json();
    assert.equal(shopB.ok, true);
    assert.ok(fs.existsSync(path.join(tmpDir, 'shops', 'shop_b.db')));

    // 4. Cross-shop token isolation check (Shop A token cannot write to Shop B)
    res = await fetch(`${base}/api/sync/batch`, {
      method: 'POST',
      headers: { 'Authorization': `Bearer ${shopA.syncToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ shopId: 'shop_b', products: [{ uuid: 'p1', name: 'Leak' }] })
    });
    assert.equal(res.status, 403);

    // 5. Sync batch into Shop A using Shop A token (no Google!)
    res = await fetch(`${base}/api/sync/batch`, {
      method: 'POST',
      headers: { 'Authorization': `Bearer ${shopA.syncToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        shopId: 'shop_a',
        shopName: 'Alpha Mobiles',
        batchUuid: 'b1',
        products: [{ uuid: 'prod-1', name: 'Samsung A55', category: 'MOBILE', retailPrice: 120000, stockQty: 4 }],
        sales: [{ uuid: 'sale-1', invoiceNumber: 'INV-1', saleType: 'CASH', grandTotal: 120000, paidAmount: 120000, saleDate: Date.now() }],
        expenses: [{ uuid: 'exp-1', category: 'RENT', amount: 5000, description: 'Tea & bills', expenseDate: Date.now() }]
      })
    });
    data = await res.json();
    assert.equal(res.status, 200);
    assert.equal(data.syncedCount, 3);

    // 6. Verify Shop B stays 100% isolated (0 records)
    res = await fetch(`${base}/api/sync/pull?shopId=shop_b`, {
      headers: { 'Authorization': `Bearer ${shopB.syncToken}` }
    });
    data = await res.json();
    assert.equal(data.products.length, 0);
    assert.equal(data.sales.length, 0);

    // 7. Verify Shop A pull returns all records
    res = await fetch(`${base}/api/sync/pull?shopId=shop_a`, {
      headers: { 'Authorization': `Bearer ${shopA.syncToken}` }
    });
    data = await res.json();
    assert.equal(data.products.length, 1);
    assert.equal(data.products[0].name, 'Samsung A55');
    assert.equal(data.sales.length, 1);
    assert.equal(data.expenses.length, 1);

    // 8. Admin search + single delete
    res = await fetch(`${base}/api/admin/shops/shop_a/products?q=samsung`, { headers: adminHeaders });
    data = await res.json();
    assert.equal(data.records.length, 1);

    res = await fetch(`${base}/api/admin/shops/shop_a/products/prod-1`, { method: 'DELETE', headers: adminHeaders });
    data = await res.json();
    assert.equal(data.deleted, 1);

    // 9. Password reset + shop-token login
    res = await fetch(`${base}/api/admin/shops/shop_a/password`, {
      method: 'POST',
      headers: adminHeaders,
      body: JSON.stringify({ newPassword: 'new-strong-password' })
    });
    assert.equal(res.status, 200);

    res = await fetch(`${base}/api/auth/shop-token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'alpha@test.com', password: 'new-strong-password' })
    });
    data = await res.json();
    assert.equal(res.status, 200);
    assert.ok(data.token);

    console.log('ALL_NODE_BACKEND_SMOKE_TESTS_PASSED');
  } finally {
    dbManager.closeAll();
    server.close();
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
}

run().catch((err) => {
  console.error(err);
  process.exit(1);
});

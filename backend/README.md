# ElectroPOS Standalone Node.js Sync Backend (No Google Login!)

Ye alag **Node.js + SQLite** backend hai jisme **kisi Google account ki zaroorat nahi hai**.
Har shop ke liye **alag isolated SQLite database file** banti hai (`data/shops/<shopId>.db`).

## Quick Start (Local / VPS)

```bash
cd backend
cp .env.example .env
# Edit .env and set strong ADMIN_API_KEY & SYNC_SECRET
node server.js
```

Server runs on: `http://localhost:4000`
Admin Console: `http://localhost:4000/`

Requires **Node.js 22.5+** (zero `npm install` needed — uses built-in `node:sqlite`, `node:http`, and `node:crypto`).

## Deploy Free / Cloud (Render / Railway / Docker)

- **Render**: New → Web Service → Connect GitHub repo → Root Directory: `backend` → Start Command: `node server.js` → Add env vars `ADMIN_API_KEY` and `SYNC_SECRET`. (For persistent storage across restarts, attach a disk mounted at `/data` and set `DATA_DIR=/data`.)
- **Docker**:
  ```bash
  docker build -t electropos-sync ./backend
  docker run -p 4000:4000 -v electropos_data:/data -e ADMIN_API_KEY="YOUR_SECRET" -e SYNC_SECRET="YOUR_HMAC" electropos-sync
  ```

## Connect Android App (No Google Required!)

1. Open the Node.js Admin Console (`https://your-server-url/`) and unlock with `ADMIN_API_KEY`.
2. Create a shop (or click **Get Token** on an existing shop) to copy its **Server URL** and **Sync Token**.
3. In the ElectroPOS Android app go to **More → Settings & Owner → Cloud Sync**.
4. Paste **Server URL** (`https://your-server-url`) and **Sync Token** under **Node.js Server Sync**, then tap **Save & Sync Now**.
5. Done! With **Auto-Sync Live When Online** ON, every sale, product, customer, installment, and expense syncs straight to that shop's own SQLite `.db` file with **zero Google login**.

## Endpoints

- `GET /api/health` — Health check
- `POST /api/auth/shop-token` — Issue shop token from email + password
- `POST /api/sync/batch` — Upsert all 11 collections into shop's isolated `.db`
- `GET /api/sync/pull?shopId=...` — Full restore of shop data
- `GET /api/admin/shops` — List all shops + live record counts
- `POST /api/admin/shops` — Create/update shop + generate sync token
- `GET /api/admin/shops/:shopId/:collection` — Browse/search records
- `DELETE /api/admin/shops/:shopId/:collection/:uuid` — Delete single record
- `DELETE /api/admin/shops/:shopId/:collection` — Clear collection
- `POST /api/admin/shops/:shopId/password` — Reset shop password
- `GET /api/admin/shops/:shopId/download-db` — Download shop `.db` backup
- `DELETE /api/admin/shops/:shopId` — Delete shop & `.db` file

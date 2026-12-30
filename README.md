# Saurally Call Sync

A minimal Android app that reads **your own** phone's call log (with contact-name
resolution) and **pushes** new calls to your backend over HTTPS, so your
helpdesk/leads system can show a "Phone Call Leads" view: how many times you've
called each client and total talk time.

- Phone → server **push** model (reliable, works anywhere).
- Configurable endpoint + bearer token in the app (no backend details baked in).
- Dedupe via a per-device sync cursor + a stable `id` per call for upserts.
- Manual "Sync now" + optional background auto-sync (~every 30 min via WorkManager).

> Uses `READ_CALL_LOG` + `READ_CONTACTS`, which Google Play restricts, so this is
> distributed as a **sideloaded APK**, not via the Play Store.

## Download the APK

Every push to `main` builds the APK automatically (GitHub Actions). Get it from:

- **Releases → `latest`**: <https://github.com/abhishekbana/saurally-call-sync/releases/latest>
  (file: `saurally-call-sync.apk`), or
- **Actions** tab → latest run → artifact `saurally-call-sync-apk`.

On the phone, enable "Install unknown apps" for your browser/file manager, open
the APK, install, then open the app, grant permissions, enter your server URL +
token, Save, and tap **Sync now**.

## What the app sends (backend contract)

`POST <your server URL>` with header `Authorization: Bearer <token>` and body:

```json
{
  "device_id": "uuid-generated-once-per-install",
  "calls": [
    {
      "id": 10427,
      "number": "+919812345678",
      "contact_name": "Acme Corp (Rahul)",
      "type": "outgoing",
      "timestamp": "2026-12-28T06:14:03Z",
      "timestamp_ms": 1766902443000,
      "duration_seconds": 184
    }
  ]
}
```

Field notes:

- `id` — the phone's local call-log row id. **Not globally unique** on its own;
  dedupe/upsert on the pair **(`device_id`, `id`)**.
- `number` — raw as stored on the device (may be with/without country code).
- `contact_name` — matched from contacts, or `null` if unknown.
- `type` — one of `incoming`, `outgoing`, `missed`, `voicemail`, `rejected`,
  `blocked`, `answered_externally`, `unknown`.
- `timestamp` — ISO-8601 UTC; `timestamp_ms` — epoch millis (use either).
- `duration_seconds` — connected call length (0 for missed/rejected).

Calls are sent oldest-first in batches of up to 200. The app only advances its
cursor after your server replies **2xx**, so a failed/5xx response makes it
retry those calls next time — your endpoint should therefore be **idempotent**
on (`device_id`, `id`).

Respond `200`/`201` on success. Any non-2xx is treated as failure and retried.

## Build locally (optional)

Open in Android Studio, or: `gradle assembleDebug` (needs Android SDK + JDK 17).
Output: `app/build/outputs/apk/debug/app-debug.apk`.

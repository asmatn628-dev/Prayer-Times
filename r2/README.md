# Cloudflare R2 Version & Pakistan Hijri Worker

This folder contains a Cloudflare Worker backed by a Cloudflare R2 bucket that serves `version.json` for:
1. **App update checks** on every app open (`version`, `build`, `whatsNew`, `playStoreUrl`, `forceUpdate`).
2. **Pakistan Islamic (Hijri) date anchoring** (`pakistanHijri`) so setting the Gregorian start date of the 1st of an Islamic month automatically aligns the month (and subsequent dates after 29-day or 30-day months) without overriding manual user Hijri adjustments.

## Setup

1. Install dependencies inside `/r2`:
   ```bash
   cd r2
   npm install
   ```

2. Create the R2 bucket:
   ```bash
   npx wrangler r2 bucket create prayer-times-config
   ```

3. Upload the initial `version.json`:
   ```bash
   npx wrangler r2 object put prayer-times-config/version.json --file=version.json --content-type="application/json"
   ```

4. Deploy the Worker:
   ```bash
   npx wrangler deploy
   ```
   Copy the deployed Worker URL, e.g. `https://prayer-times-version-worker.<subdomain>.workers.dev/version.json`.

5. Set Worker secrets (`R2_READ_TOKEN` to block direct browser opens with `401 Unauthorized`, and optional `ADMIN_TOKEN` for `PUT /version.json`):
   ```bash
   npx wrangler secret put R2_READ_TOKEN
   npx wrangler secret put ADMIN_TOKEN
   ```
   Example update request:
   ```bash
   curl -X PUT "https://<worker-url>/version.json" \
     -H "Authorization: Bearer <ADMIN_TOKEN>" \
     -H "Content-Type: application/json" \
     --data-binary @version.json
   ```

6. Configure the Android app:
   - In **AI Studio Secrets** (or your local `.env`), set both:
     ```env
     VERSION_JSON_URL=https://prayer-times-version-worker.<subdomain>.workers.dev/version.json
     R2_READ_TOKEN=<your-read-token>
     ```
   - Rebuild the app. If `VERSION_JSON_URL` is left blank, remote update checks are skipped safely without errors. When `R2_READ_TOKEN` is set, the app sends `X-Read-Token` / `Authorization: Bearer` headers automatically.

## `version.json` Schema

```json
{
  "version": "1.1",
  "build": 2,
  "playStoreUrl": "https://play.google.com/store/apps/details?id=com.timing.prayer",
  "forceUpdate": false,
  "whatsNew": [
    "Improved Fajr countdown",
    "Updated Pakistan Hijri month start"
  ],
  "pakistanHijri": {
    "gregorianStartDate": "2027-01-09",
    "hijriYear": 1448,
    "hijriMonth": 8,
    "hijriDay": 1,
    "hijriMonthName": "Shaban",
    "updatedAt": "2027-01-08T19:00:00Z"
  }
}
```

- `build` is compared against Android `versionCode`; `version` is used as a fallback semver comparison when `build` matches.
- `pakistanHijri.gregorianStartDate` (`YYYY-MM-DD`) marks the Gregorian date of the 1st of that Hijri month in Pakistan.
- Days after the start date advance automatically from that anchor; if a previous month had 29 or 30 days, updating `gregorianStartDate` and `hijriMonth` immediately realigns Pakistan dates.
- Users who choose a manual Hijri offset (`autoHijriByLocation = false`) always keep their manual adjustment.

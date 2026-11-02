# Kisan Haat

Digital agricultural marketplace for India (SIH 2026 PSID 26033). Farmers sell produce directly to households, kiranas, restaurants and processors. Logistics is simulated in software only.

The app is India-only: PAN, 10-digit mobiles, India Post PIN codes, IFSC bank lookup, and prices in ₹.

## Layout

- `backend/` — Express, MongoDB, JWT, uploads
- `frontend/` — React (Vite)

## Farmer flow (this release)

1. Farmer submits PAN, PAN document, name, Indian address, mobile, email, account number, IFSC, cancelled cheque.
2. System issues a **registration request ID** and status stays `pending`.
3. Email is stored in MongoDB and appended to a Google Sheet (when you add sheet credentials).
4. Admin approves or rejects on the verification desk.
5. Approve → Farmer ID generated, temporary password emailed (and shown in sandbox).
6. Reject → reason emailed; farmer edits the same form and resubmits.
7. Login: Farmer ID + password + captcha.

## Local setup

Need Node 18+ and MongoDB on `127.0.0.1:27017`.

```bash
# backend
cd backend
cp .env.example .env
npm install
npm run seed
npm run dev

# frontend (another terminal)
cd frontend
npm install
npm run dev
```

Open http://localhost:5173

Seeded admin:

- email: `admin@kisanhaat.in`
- password: `Admin@12345` (change in `.env`)

## Google Sheet (registration emails)

Share the sheet with the service-account email as **Editor**. Put in `backend/.env`:

```
GOOGLE_SHEETS_ID=your_spreadsheet_id
GOOGLE_SHEETS_TAB=Emails
GOOGLE_SERVICE_ACCOUNT_EMAIL=...
GOOGLE_PRIVATE_KEY="-----BEGIN PRIVATE KEY-----\n...\n-----END PRIVATE KEY-----\n"
```

Or set `GOOGLE_APPLICATION_CREDENTIALS` to a JSON key file. Columns written: timestamp, request ID, name, email, phone, role, state, city, PIN.

Until this is configured, emails still save in MongoDB and the sheet write is skipped with a log line.

## Useful APIs

- `GET /api/locations/states`
- `GET /api/locations/cities?state=Maharashtra`
- `GET /api/locations/pincodes?state=Maharashtra&city=Pune` (India Post)
- `GET /api/ifsc/HDFC0CAGSBK` (Razorpay IFSC)
- `POST /api/farmers/register` (multipart)
- `POST /api/auth/farmer/login`

## Validation

- Email and Indian mobile via `express-validator`
- PAN: `AAAAA9999A`
- IFSC: `AAAA0XXXXXX`
- PIN: 6-digit India Post codes

OTP for contact is sandbox (code is returned in development and printed to the server log if SMTP is not set).

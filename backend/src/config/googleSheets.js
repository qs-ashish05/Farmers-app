import { google } from "googleapis";
import { GoogleAuth, JWT } from "google-auth-library";

function getPrivateKey() {
  const raw = process.env.GOOGLE_PRIVATE_KEY || "";
  return raw.replace(/\\n/g, "\n");
}

function isConfigured() {
  const hasFile = Boolean(process.env.GOOGLE_APPLICATION_CREDENTIALS);
  const hasInline =
    Boolean(process.env.GOOGLE_SERVICE_ACCOUNT_EMAIL) &&
    Boolean(process.env.GOOGLE_PRIVATE_KEY);
  return Boolean(process.env.GOOGLE_SHEETS_ID) && (hasFile || hasInline);
}

async function getSheetsClient() {
  const scopes = ["https://www.googleapis.com/auth/spreadsheets"];
  let auth;
  if (process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    auth = new GoogleAuth({
      keyFile: process.env.GOOGLE_APPLICATION_CREDENTIALS,
      scopes,
    });
  } else {
    auth = new JWT({
      email: process.env.GOOGLE_SERVICE_ACCOUNT_EMAIL,
      key: getPrivateKey(),
      scopes,
    });
  }
  return google.sheets({ version: "v4", auth });
}

async function appendRegistrationEmail(row) {
  if (!isConfigured()) {
    console.log("[google sheets not configured] skip email append", row);
    return { skipped: true };
  }

  const sheets = await getSheetsClient();
  const spreadsheetId = process.env.GOOGLE_SHEETS_ID;
  const tab = process.env.GOOGLE_SHEETS_TAB || "Emails";
  const values = [
    [
      row.timestamp,
      row.registrationRequestId,
      row.name,
      row.email,
      row.phone,
      row.role,
      row.state,
      row.city,
      row.pincode,
    ],
  ];

  await sheets.spreadsheets.values.append({
    spreadsheetId,
    range: `${tab}!A1`,
    valueInputOption: "USER_ENTERED",
    insertDataOption: "INSERT_ROWS",
    requestBody: { values },
  });

  return { skipped: false };
}

export { appendRegistrationEmail, isConfigured };

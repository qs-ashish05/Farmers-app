import crypto from "crypto";

function randomDigits(length) {
  const max = 10 ** length;
  const n = crypto.randomInt(0, max);
  return String(n).padStart(length, "0");
}

function makeRegistrationRequestId() {
  const year = new Date().getFullYear();
  return `REG-${year}-${randomDigits(6)}`;
}

const STATE_CODES = {
  "Andaman and Nicobar Islands": "AN",
  "Andhra Pradesh": "AP",
  "Arunachal Pradesh": "AR",
  Assam: "AS",
  Bihar: "BR",
  Chandigarh: "CH",
  Chhattisgarh: "CG",
  "Dadra and Nagar Haveli and Daman and Diu": "DH",
  Delhi: "DL",
  Goa: "GA",
  Gujarat: "GJ",
  Haryana: "HR",
  "Himachal Pradesh": "HP",
  "Jammu and Kashmir": "JK",
  Jharkhand: "JH",
  Karnataka: "KA",
  Kerala: "KL",
  Ladakh: "LA",
  Lakshadweep: "LD",
  "Madhya Pradesh": "MP",
  Maharashtra: "MH",
  Manipur: "MN",
  Meghalaya: "ML",
  Mizoram: "MZ",
  Nagaland: "NL",
  Odisha: "OD",
  Puducherry: "PY",
  Punjab: "PB",
  Rajasthan: "RJ",
  Sikkim: "SK",
  "Tamil Nadu": "TN",
  Telangana: "TS",
  Tripura: "TR",
  "Uttar Pradesh": "UP",
  Uttarakhand: "UK",
  "West Bengal": "WB",
};

function makeFarmerId(state = "") {
  const prefix =
    STATE_CODES[state] ||
    (state || "IN")
      .toUpperCase()
      .replace(/[^A-Z]/g, "")
      .slice(0, 2)
      .padEnd(2, "X");
  return `FRM-${prefix}-${randomDigits(6)}`;
}

function makeOrderNumber() {
  return `ORD-${Date.now()}-${randomDigits(4)}`;
}

function makeTempPassword() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#";
  let out = "";
  for (let i = 0; i < 10; i += 1) {
    out += alphabet[crypto.randomInt(0, alphabet.length)];
  }
  return out;
}

function makeOtp() {
  return randomDigits(6);
}

export {
  makeRegistrationRequestId,
  makeFarmerId,
  makeOrderNumber,
  makeTempPassword,
  makeOtp,
};

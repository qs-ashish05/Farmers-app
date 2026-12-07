import assert from "node:assert/strict";
import test from "node:test";
import { lookupIfsc } from "./ifsc.js";

const validBank = {
  IFSC: "HDFC0CAGSBK",
  BANK: "HDFC BANK",
  CITY: "BANGALORE",
};

test("looks up a normalized IFSC and returns the verified bank and city", async () => {
  let requestedUrl = "";
  const result = await lookupIfsc("hdfc0cagsbk", async (url) => {
    requestedUrl = url;
    return { ok: true, status: 200, json: async () => validBank };
  });

  assert.equal(requestedUrl, "https://ifsc.razorpay.com/HDFC0CAGSBK");
  assert.deepEqual(result, validBank);
});

test("rejects malformed IFSC input without making a request", async () => {
  let requested = false;
  await assert.rejects(
    lookupIfsc("not-an-ifsc", async () => {
      requested = true;
    }),
    /11-character IFSC/,
  );
  assert.equal(requested, false);
});

test("rejects IFSC codes that the lookup service does not find", async () => {
  await assert.rejects(
    lookupIfsc("HDFC0CAGSBK", async () => ({ ok: false, status: 404 })),
    /was not found/,
  );
});

test("rejects incomplete or mismatched bank data", async () => {
  await assert.rejects(
    lookupIfsc("HDFC0CAGSBK", async () => ({
      ok: true,
      status: 200,
      json: async () => ({ ...validBank, IFSC: "OTHER0000000" }),
    })),
    /could not confirm/,
  );
});

test("provides a retry message when the lookup service cannot be reached", async () => {
  await assert.rejects(
    lookupIfsc("HDFC0CAGSBK", async () => {
      throw new Error("Network error");
    }),
    /Could not reach IFSC verification/,
  );
});
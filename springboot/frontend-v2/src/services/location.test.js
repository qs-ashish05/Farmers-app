import assert from "node:assert/strict";
import { afterEach, beforeEach, test } from "node:test";
import { getLocationCities, getLocationDistricts, getLocationPincodes, getLocationStates } from "./location.js";

let originalFetch;

beforeEach(() => {
  originalFetch = globalThis.fetch;
});

afterEach(() => {
  globalThis.fetch = originalFetch;
});

test("location helpers request each documented endpoint and preserve the response list", async () => {
  const requests = [];
  globalThis.fetch = async (url, options) => {
    requests.push({ url, options });
    return { ok: true, json: async () => ["TEST"] };
  };
  const controller = new AbortController();

  assert.deepEqual(await getLocationStates(controller.signal), ["TEST"]);
  assert.deepEqual(await getLocationDistricts("Madhya Pradesh", controller.signal), ["TEST"]);
  assert.deepEqual(await getLocationCities("Bengaluru / Urban", controller.signal), ["TEST"]);
  assert.deepEqual(await getLocationPincodes("Amber nath", controller.signal), ["TEST"]);

  assert.deepEqual(requests.map(({ url }) => url), [
    "/location-api/api/v1/stateList",
    "/location-api/api/v1/district/Madhya%20Pradesh",
    "/location-api/api/v1/city/Bengaluru%20%2F%20Urban",
    "/location-api/api/v1/pincode/Amber%20nath",
  ]);
  assert.ok(requests.every(({ options }) => options.signal === controller.signal));
});

test("location helpers report non-success responses", async () => {
  globalThis.fetch = async () => ({ ok: false, status: 404 });

  await assert.rejects(getLocationDistricts("Unknown state"), /HTTP 404/);
});

test("location helpers reject non-list responses", async () => {
  globalThis.fetch = async () => ({ ok: true, json: async () => ({ message: "not a list" }) });

  await assert.rejects(getLocationStates(), /invalid response/);
});
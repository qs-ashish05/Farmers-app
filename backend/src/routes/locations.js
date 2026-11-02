const express = require("express");
const path = require("path");
const fs = require("fs");
const axios = require("axios");
const PincodeCache = require("../models/PincodeCache");
const { INDIAN_PINCODE_REGEX } = require("../utils/constants");

const router = express.Router();

const locationsPath = path.join(__dirname, "../../data/india-locations.json");
const locations = JSON.parse(fs.readFileSync(locationsPath, "utf8"));

function cityKey(state, city) {
  return `${String(state).trim().toLowerCase()}::${String(city).trim().toLowerCase()}`;
}

function normalize(value) {
  return String(value || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

router.get("/states", (_req, res) => {
  res.json({ states: locations.map((row) => row.state) });
});

router.get("/cities", (req, res) => {
  const state = String(req.query.state || "");
  const row = locations.find((item) => item.state.toLowerCase() === state.toLowerCase());
  if (!row) {
    return res.status(404).json({ message: "State not found in the India directory" });
  }
  res.json({ state: row.state, cities: row.cities });
});

async function fetchFromIndiaPostByCity(city) {
  const url = `https://api.postalpincode.in/postoffice/${encodeURIComponent(city)}`;
  const { data } = await axios.get(url, { timeout: 12000 });
  const payload = Array.isArray(data) ? data[0] : null;
  if (!payload || payload.Status !== "Success" || !payload.PostOffice) {
    return [];
  }
  return payload.PostOffice.filter((office) => office.Country === "India");
}

async function fetchFromIndiaPostByPin(pincode) {
  const url = `https://api.postalpincode.in/pincode/${pincode}`;
  const { data } = await axios.get(url, { timeout: 12000 });
  const payload = Array.isArray(data) ? data[0] : null;
  if (!payload || payload.Status !== "Success" || !payload.PostOffice) {
    return [];
  }
  return payload.PostOffice.filter((office) => office.Country === "India");
}

router.get("/pincodes", async (req, res) => {
  try {
    const state = String(req.query.state || "").trim();
    const city = String(req.query.city || "").trim();
    if (!state || !city) {
      return res.status(400).json({ message: "State and city are required" });
    }

    const key = cityKey(state, city);
    let cached = await PincodeCache.findOne({ cityKey: key });
    if (!cached || Date.now() - cached.fetchedAt.getTime() > 30 * 24 * 60 * 60 * 1000) {
      const offices = await fetchFromIndiaPostByCity(city);
      const mapped = offices
        .filter((office) => normalize(office.State).includes(normalize(state).slice(0, 8)) || normalize(office.State) === normalize(state))
        .map((office) => ({
          name: office.Name,
          pincode: office.Pincode,
          district: office.District,
          state: office.State,
          branchType: office.BranchType,
        }));

      const unique = [];
      const seen = new Set();
      for (const office of mapped.length ? mapped : offices.map((office) => ({
        name: office.Name,
        pincode: office.Pincode,
        district: office.District,
        state: office.State,
        branchType: office.BranchType,
      }))) {
        const stamp = `${office.pincode}-${office.name}`;
        if (seen.has(stamp)) continue;
        seen.add(stamp);
        unique.push(office);
      }

      cached = await PincodeCache.findOneAndUpdate(
        { cityKey: key },
        { state, city, offices: unique, fetchedAt: new Date() },
        { upsert: true, new: true }
      );
    }

    const pincodes = [...new Set(cached.offices.map((o) => o.pincode))].sort();
    res.json({
      state,
      city,
      pincodes,
      offices: cached.offices,
      source: "India Post (api.postalpincode.in)",
    });
  } catch (error) {
    console.error(error);
    res.status(502).json({ message: "Could not fetch India Post PIN data right now" });
  }
});

router.get("/pincode/:pin", async (req, res) => {
  try {
    const pin = String(req.params.pin || "");
    if (!INDIAN_PINCODE_REGEX.test(pin)) {
      return res.status(400).json({ message: "Enter a valid 6-digit Indian PIN code" });
    }
    const offices = await fetchFromIndiaPostByPin(pin);
    if (!offices.length) {
      return res.status(404).json({ message: "PIN code not found in India Post data" });
    }
    res.json({
      pincode: pin,
      state: offices[0].State,
      district: offices[0].District,
      offices: offices.map((office) => ({
        name: office.Name,
        pincode: office.Pincode,
        district: office.District,
        state: office.State,
        city: office.Block || office.District,
      })),
    });
  } catch (error) {
    console.error(error);
    res.status(502).json({ message: "Could not verify PIN code with India Post" });
  }
});

module.exports = router;

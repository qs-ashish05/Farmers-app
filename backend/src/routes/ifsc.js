const express = require("express");
const axios = require("axios");
const { INDIAN_IFSC_REGEX } = require("../utils/constants");

const router = express.Router();
const cache = new Map();

router.get("/:code", async (req, res) => {
  try {
    const code = String(req.params.code || "").toUpperCase().trim();
    if (!INDIAN_IFSC_REGEX.test(code)) {
      return res.status(400).json({ message: "Enter a valid Indian IFSC code" });
    }
    if (cache.has(code)) {
      return res.json(cache.get(code));
    }
    const { data } = await axios.get(`https://ifsc.razorpay.com/${code}`, {
      timeout: 10000,
      validateStatus: (status) => status === 200 || status === 404,
    });
    if (!data || data === "Not Found") {
      return res.status(404).json({ message: "IFSC not found. Check the code on your cheque book." });
    }
    const payload = {
      bank: data.BANK,
      ifsc: data.IFSC,
      branch: data.BRANCH,
      address: data.ADDRESS,
      contact: data.CONTACT,
      city: data.CITY,
      district: data.DISTRICT,
      state: data.STATE,
      rtgs: data.RTGS,
      bankCode: data.BANKCODE,
    };
    cache.set(code, payload);
    res.json(payload);
  } catch (error) {
    console.error(error.message);
    res.status(502).json({ message: "Could not look up IFSC right now" });
  }
});

module.exports = router;

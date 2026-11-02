const express = require("express");
const crypto = require("crypto");
const svgCaptcha = require("svg-captcha");
const Captcha = require("../models/Captcha");

const router = express.Router();

router.get("/", async (_req, res) => {
  const captcha = svgCaptcha.create({
    size: 5,
    noise: 3,
    color: true,
    background: "#f4efe4",
    ignoreChars: "0oO1ilI",
  });
  const captchaId = crypto.randomUUID();
  await Captcha.create({
    captchaId,
    text: captcha.text.toLowerCase(),
    expiresAt: new Date(Date.now() + 5 * 60 * 1000),
  });
  res.json({ captchaId, image: captcha.data });
});

async function consumeCaptcha(captchaId, answer) {
  const record = await Captcha.findOne({ captchaId });
  if (!record) return false;
  await Captcha.deleteOne({ _id: record._id });
  return String(answer || "").trim().toLowerCase() === record.text;
}

module.exports = { router, consumeCaptcha };

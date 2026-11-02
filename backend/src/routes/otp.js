const express = require("express");
const bcrypt = require("bcryptjs");
const { body } = require("express-validator");
const Otp = require("../models/Otp");
const { makeOtp } = require("../utils/ids");
const { sendOtpEmail } = require("../utils/email");
const { handleValidation, indianEmail, indianPhone } = require("../validators/common");
const { INDIAN_PHONE_REGEX } = require("../utils/constants");

const router = express.Router();

router.post(
  "/send",
  body("channel").isIn(["email", "phone"]).withMessage("Choose email or phone"),
  body("email")
    .if(body("channel").equals("email"))
    .trim()
    .toLowerCase()
    .isEmail()
    .withMessage("Enter a valid email address"),
  body("phone")
    .if(body("channel").equals("phone"))
    .trim()
    .customSanitizer((value) => String(value || "").replace(/^(\+91|91)/, "").replace(/\s+/g, ""))
    .matches(INDIAN_PHONE_REGEX)
    .withMessage("Enter a valid 10-digit Indian mobile number"),
  handleValidation,
  async (req, res) => {
    const channel = req.body.channel;
    const destination = channel === "email" ? req.body.email : req.body.phone;
    const code = makeOtp();
    const codeHash = await bcrypt.hash(code, 10);
    await Otp.deleteMany({ destination, purpose: "verify_contact" });
    await Otp.create({
      channel,
      destination,
      codeHash,
      purpose: "verify_contact",
      expiresAt: new Date(Date.now() + 5 * 60 * 1000),
    });
    if (channel === "email") {
      await sendOtpEmail(destination, code);
    } else {
      console.log("[sandbox SMS OTP]", destination, code);
    }
    res.json({
      message: `OTP sent to ${channel === "email" ? "email" : "mobile"} (sandbox)`,
      sandboxOtp: process.env.NODE_ENV === "production" ? undefined : code,
    });
  }
);

router.post(
  "/verify",
  body("channel").isIn(["email", "phone"]),
  body("code").isLength({ min: 6, max: 6 }).withMessage("Enter the 6-digit OTP"),
  indianEmail().optional({ values: "falsy" }),
  indianPhone().optional({ values: "falsy" }),
  handleValidation,
  async (req, res) => {
    const destination = req.body.channel === "email" ? req.body.email : req.body.phone;
    const record = await Otp.findOne({ destination, purpose: "verify_contact" });
    if (!record) {
      return res.status(400).json({ message: "OTP expired. Request a new one." });
    }
    record.attempts += 1;
    const ok = await bcrypt.compare(String(req.body.code), record.codeHash);
    if (!ok || record.attempts > 5) {
      await record.save();
      return res.status(400).json({ message: "Incorrect OTP" });
    }
    await Otp.deleteOne({ _id: record._id });
    res.json({ verified: true, channel: req.body.channel, destination });
  }
);

module.exports = router;

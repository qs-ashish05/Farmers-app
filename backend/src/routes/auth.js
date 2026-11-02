const express = require("express");
const bcrypt = require("bcryptjs");
const { body } = require("express-validator");
const User = require("../models/User");
const { signToken, authRequired, requireRoles, ROLES } = require("../middleware/auth");
const { consumeCaptcha } = require("./captcha");
const {
  handleValidation,
  indianEmail,
  indianPhone,
} = require("../validators/common");
const { REGISTRATION_STATUS } = require("../utils/constants");
const { publicUser } = require("../utils/publicUser");
const { appendRegistrationEmail } = require("../config/googleSheets");

const router = express.Router();

router.post(
  "/farmer/login",
  body("farmerId").trim().notEmpty().withMessage("Enter your Farmer ID"),
  body("password").isLength({ min: 6 }).withMessage("Enter your password"),
  body("captchaId").notEmpty().withMessage("Refresh the captcha"),
  body("captcha").trim().notEmpty().withMessage("Enter the captcha"),
  handleValidation,
  async (req, res) => {
    const captchaOk = await consumeCaptcha(req.body.captchaId, req.body.captcha);
    if (!captchaOk) {
      return res.status(400).json({ message: "Captcha is incorrect. Try again." });
    }

    const user = await User.findOne({
      farmerId: String(req.body.farmerId).trim().toUpperCase(),
      role: ROLES.FARMER,
    });
    if (!user || !user.passwordHash) {
      return res.status(401).json({ message: "Wrong Farmer ID or password" });
    }
    if (user.registrationStatus !== REGISTRATION_STATUS.APPROVED) {
      return res.status(403).json({
        message: "This Farmer ID is not active yet. Wait for admin approval.",
        registrationStatus: user.registrationStatus,
        registrationRequestId: user.registrationRequestId,
      });
    }
    const ok = await bcrypt.compare(req.body.password, user.passwordHash);
    if (!ok) {
      return res.status(401).json({ message: "Wrong Farmer ID or password" });
    }
    user.lastLoginAt = new Date();
    await user.save();
    const token = signToken(user);
    res.json({ token, user: publicUser(user) });
  }
);

router.post(
  "/buyer/register",
  body("role").isIn([ROLES.BUYER, ROLES.BULK_BUYER]),
  body("name").trim().isLength({ min: 3, max: 80 }),
  indianEmail(),
  indianPhone(),
  body("password").isLength({ min: 8 }).withMessage("Password must be at least 8 characters"),
  body("state").trim().notEmpty(),
  body("city").trim().notEmpty(),
  body("pincode").trim().isLength({ min: 6, max: 6 }),
  body("gstin").optional({ values: "falsy" }).trim(),
  handleValidation,
  async (req, res) => {
    const email = String(req.body.email).toLowerCase();
    const phone = String(req.body.phone).replace(/^(\+91|91)/, "").replace(/\s+/g, "");
    const exists = await User.findOne({ $or: [{ email }, { phone }] });
    if (exists) {
      return res.status(409).json({ message: "Email or mobile already registered" });
    }
    const user = await User.create({
      role: req.body.role,
      name: req.body.name,
      email,
      phone,
      passwordHash: await bcrypt.hash(req.body.password, 10),
      address: {
        line1: req.body.line1 || "",
        state: req.body.state,
        city: req.body.city,
        pincode: req.body.pincode,
      },
      gstin: req.body.gstin,
      registrationStatus: REGISTRATION_STATUS.APPROVED,
    });

    try {
      await appendRegistrationEmail({
        timestamp: new Date().toISOString(),
        registrationRequestId: user._id.toString(),
        name: user.name,
        email: user.email,
        phone: user.phone,
        role: user.role,
        state: user.address.state,
        city: user.address.city,
        pincode: user.address.pincode,
      });
    } catch (error) {
      console.error("Google Sheets append failed", error.message);
    }

    const token = signToken(user);
    res.status(201).json({ token, user: publicUser(user) });
  }
);

router.post(
  "/login",
  indianEmail(),
  body("password").isLength({ min: 6 }),
  handleValidation,
  async (req, res) => {
    const user = await User.findOne({ email: String(req.body.email).toLowerCase() });
    if (!user || !user.passwordHash) {
      return res.status(401).json({ message: "Wrong email or password" });
    }
    if (user.role === ROLES.FARMER) {
      return res.status(400).json({ message: "Farmers must log in with Farmer ID on the farmer login page" });
    }
    const ok = await bcrypt.compare(req.body.password, user.passwordHash);
    if (!ok) {
      return res.status(401).json({ message: "Wrong email or password" });
    }
    user.lastLoginAt = new Date();
    await user.save();
    res.json({ token: signToken(user), user: publicUser(user) });
  }
);

router.get("/me", authRequired, (req, res) => {
  res.json({ user: publicUser(req.user) });
});

router.get("/admin/ping", authRequired, requireRoles(ROLES.ADMIN), (_req, res) => {
  res.json({ ok: true });
});

module.exports = router;

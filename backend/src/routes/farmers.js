const express = require("express");
const { body } = require("express-validator");
const axios = require("axios");
const bcrypt = require("bcryptjs");
const User = require("../models/User");
const { upload } = require("../middleware/upload");
const { appendRegistrationEmail } = require("../config/googleSheets");
const {
  handleValidation,
  indianEmail,
  indianPhone,
  indianPan,
  indianPincode,
  indianIfsc,
  indianAccount,
} = require("../validators/common");
const {
  ROLES,
  REGISTRATION_STATUS,
  INDIAN_IFSC_REGEX,
} = require("../utils/constants");
const { makeRegistrationRequestId } = require("../utils/ids");
const { publicUser, fileUrl } = require("../utils/publicUser");
const { authRequired, requireApprovedFarmer } = require("../middleware/auth");
const Product = require("../models/Product");
const Order = require("../models/Order");

const router = express.Router();

const farmerFields = [
  indianPan(),
  body("name").trim().isLength({ min: 3, max: 80 }).withMessage("Enter the farmer / supplier name"),
  body("line1").trim().isLength({ min: 5, max: 120 }).withMessage("Enter address line 1"),
  body("line2").optional({ values: "falsy" }).trim().isLength({ max: 120 }),
  body("state").trim().notEmpty().withMessage("Select an Indian state"),
  body("city").trim().notEmpty().withMessage("Select a city"),
  indianPincode(),
  indianPhone(),
  indianEmail(),
  indianAccount(),
  indianIfsc(),
];

async function lookupIfsc(code) {
  const ifsc = String(code).toUpperCase();
  if (!INDIAN_IFSC_REGEX.test(ifsc)) {
    const error = new Error("Invalid IFSC");
    error.status = 400;
    throw error;
  }
  const { data, status } = await axios.get(`https://ifsc.razorpay.com/${ifsc}`, {
    timeout: 10000,
    validateStatus: (s) => s === 200 || s === 404,
  });
  if (status === 404 || !data || data === "Not Found") {
    const error = new Error("IFSC not found");
    error.status = 400;
    throw error;
  }
  return data;
}

function buildFarmerPayload(body, files, existing) {
  return {
    role: ROLES.FARMER,
    name: body.name,
    panNumber: String(body.panNumber).toUpperCase(),
    email: String(body.email).toLowerCase(),
    phone: String(body.phone).replace(/^(\+91|91)/, "").replace(/\s+/g, ""),
    address: {
      line1: body.line1,
      line2: body.line2 || "",
      state: body.state,
      city: body.city,
      pincode: body.pincode,
      postOffice: body.postOffice || "",
      district: body.district || "",
    },
    bank: {
      accountNumber: body.accountNumber,
      ifsc: String(body.ifsc).toUpperCase(),
      bankName: body.bankName,
      bankCity: body.bankCity,
      branch: body.branch,
      bankState: body.bankState,
      cancelledChequeUrl:
        files?.cancelledCheque?.[0]
          ? fileUrl(files.cancelledCheque[0].filename)
          : existing?.bank?.cancelledChequeUrl,
    },
    panDocumentUrl: files?.panDocument?.[0]
      ? fileUrl(files.panDocument[0].filename)
      : existing?.panDocumentUrl,
  };
}

router.post(
  "/register",
  upload.fields([
    { name: "panDocument", maxCount: 1 },
    { name: "cancelledCheque", maxCount: 1 },
  ]),
  farmerFields,
  handleValidation,
  async (req, res) => {
    try {
      if (!req.files?.panDocument?.[0]) {
        return res.status(422).json({ message: "Upload the PAN PDF or image" });
      }
      if (!req.files?.cancelledCheque?.[0]) {
        return res.status(422).json({
          message: "Upload a cancelled cheque or supporting e-payment document",
        });
      }

      const email = String(req.body.email).toLowerCase();
      const phone = String(req.body.phone).replace(/^(\+91|91)/, "").replace(/\s+/g, "");
      const panNumber = String(req.body.panNumber).toUpperCase();

      const clash = await User.findOne({
        $or: [{ email }, { phone }, { panNumber }],
      });
      if (clash) {
        return res.status(409).json({
          message: "A profile with this PAN, email or mobile already exists",
        });
      }

      const ifscData = await lookupIfsc(req.body.ifsc);
      const registrationRequestId = makeRegistrationRequestId();
      const payload = buildFarmerPayload(
        {
          ...req.body,
          bankName: ifscData.BANK,
          bankCity: ifscData.CITY,
          branch: ifscData.BRANCH,
          bankState: ifscData.STATE,
        },
        req.files
      );

      const user = await User.create({
        ...payload,
        registrationRequestId,
        registrationStatus: REGISTRATION_STATUS.PENDING,
      });

      try {
        await appendRegistrationEmail({
          timestamp: new Date().toISOString(),
          registrationRequestId,
          name: user.name,
          email: user.email,
          phone: user.phone,
          role: user.role,
          state: user.address.state,
          city: user.address.city,
          pincode: user.address.pincode,
        });
      } catch (sheetError) {
        console.error("Google Sheets append failed", sheetError.message);
      }

      res.status(201).json({
        message: "Registration submitted. An admin will verify your form.",
        registrationRequestId,
        farmer: publicUser(user),
      });
    } catch (error) {
      const status = error.status || 500;
      res.status(status).json({ message: error.message || "Could not submit registration" });
    }
  }
);

router.get("/registration/:requestId", async (req, res) => {
  const user = await User.findOne({
    registrationRequestId: req.params.requestId,
    role: ROLES.FARMER,
  });
  if (!user) {
    return res.status(404).json({ message: "Registration request not found" });
  }
  res.json({ farmer: publicUser(user) });
});

router.put(
  "/registration/:requestId",
  upload.fields([
    { name: "panDocument", maxCount: 1 },
    { name: "cancelledCheque", maxCount: 1 },
  ]),
  farmerFields,
  handleValidation,
  async (req, res) => {
    try {
      const user = await User.findOne({
        registrationRequestId: req.params.requestId,
        role: ROLES.FARMER,
      });
      if (!user) {
        return res.status(404).json({ message: "Registration request not found" });
      }
      if (user.registrationStatus !== REGISTRATION_STATUS.REJECTED) {
        return res.status(400).json({ message: "Only a rejected form can be edited and resubmitted" });
      }

      const email = String(req.body.email).toLowerCase();
      const phone = String(req.body.phone).replace(/^(\+91|91)/, "").replace(/\s+/g, "");
      const panNumber = String(req.body.panNumber).toUpperCase();
      const clash = await User.findOne({
        _id: { $ne: user._id },
        $or: [{ email }, { phone }, { panNumber }],
      });
      if (clash) {
        return res.status(409).json({ message: "PAN, email or mobile already used on another profile" });
      }

      const ifscData = await lookupIfsc(req.body.ifsc);
      const payload = buildFarmerPayload(
        {
          ...req.body,
          bankName: ifscData.BANK,
          bankCity: ifscData.CITY,
          branch: ifscData.BRANCH,
          bankState: ifscData.STATE,
        },
        req.files,
        user
      );

      Object.assign(user, payload);
      user.registrationStatus = REGISTRATION_STATUS.PENDING;
      user.rejectionReason = undefined;
      await user.save();

      try {
        await appendRegistrationEmail({
          timestamp: new Date().toISOString(),
          registrationRequestId: user.registrationRequestId,
          name: user.name,
          email: user.email,
          phone: user.phone,
          role: `${user.role}_resubmit`,
          state: user.address.state,
          city: user.address.city,
          pincode: user.address.pincode,
        });
      } catch (sheetError) {
        console.error("Google Sheets append failed", sheetError.message);
      }

      res.json({
        message: "Updated form submitted for verification",
        registrationRequestId: user.registrationRequestId,
        farmer: publicUser(user),
      });
    } catch (error) {
      const status = error.status || 500;
      res.status(status).json({ message: error.message || "Could not resubmit" });
    }
  }
);

router.get("/me/listings", authRequired, requireApprovedFarmer, async (req, res) => {
  const listings = await Product.find({ farmer: req.user._id }).sort({ createdAt: -1 });
  res.json({ listings });
});

router.post(
  "/me/listings",
  authRequired,
  requireApprovedFarmer,
  body("crop").trim().notEmpty(),
  body("quantityKg").isFloat({ min: 1 }),
  body("pricePerKg").isFloat({ min: 1 }),
  body("harvestDate").isISO8601(),
  handleValidation,
  async (req, res) => {
    const listing = await Product.create({
      farmer: req.user._id,
      crop: req.body.crop,
      variety: req.body.variety,
      quantityKg: req.body.quantityKg,
      pricePerKg: req.body.pricePerKg,
      harvestDate: req.body.harvestDate,
      location: {
        state: req.body.state || req.user.address?.state,
        city: req.body.city || req.user.address?.city,
        pincode: req.body.pincode || req.user.address?.pincode,
      },
      freshnessNote: req.body.freshnessNote,
    });
    res.status(201).json({ listing });
  }
);

router.put("/me/listings/:id", authRequired, requireApprovedFarmer, async (req, res) => {
  const listing = await Product.findOneAndUpdate(
    { _id: req.params.id, farmer: req.user._id },
    {
      crop: req.body.crop,
      variety: req.body.variety,
      quantityKg: req.body.quantityKg,
      pricePerKg: req.body.pricePerKg,
      harvestDate: req.body.harvestDate,
      freshnessNote: req.body.freshnessNote,
      isActive: req.body.isActive,
    },
    { new: true }
  );
  if (!listing) return res.status(404).json({ message: "Listing not found" });
  res.json({ listing });
});

router.delete("/me/listings/:id", authRequired, requireApprovedFarmer, async (req, res) => {
  const listing = await Product.findOneAndDelete({ _id: req.params.id, farmer: req.user._id });
  if (!listing) return res.status(404).json({ message: "Listing not found" });
  res.json({ message: "Listing removed" });
});

router.get("/me/orders", authRequired, requireApprovedFarmer, async (req, res) => {
  const orders = await Order.find({ farmer: req.user._id }).populate("buyer", "name phone email").sort({ createdAt: -1 });
  res.json({ orders });
});

router.post("/me/orders/:id/decision", authRequired, requireApprovedFarmer, async (req, res) => {
  const accept = req.body.decision === "accept";
  const order = await Order.findOne({ _id: req.params.id, farmer: req.user._id });
  if (!order) return res.status(404).json({ message: "Order not found" });
  order.status = accept ? "accepted" : "rejected";
  await order.save();
  res.json({ order });
});

router.get("/me/earnings", authRequired, requireApprovedFarmer, async (req, res) => {
  const accepted = await Order.find({ farmer: req.user._id, status: { $in: ["accepted", "packed", "dispatched"] } });
  const total = accepted.reduce((sum, order) => sum + (order.totalAmount || 0), 0);
  res.json({
    acceptedOrders: accepted.length,
    earningsInr: total,
    currency: "INR",
  });
});

router.post(
  "/me/password",
  authRequired,
  requireApprovedFarmer,
  body("currentPassword").isLength({ min: 6 }),
  body("newPassword").isLength({ min: 8 }).withMessage("New password must be at least 8 characters"),
  handleValidation,
  async (req, res) => {
    const ok = await bcrypt.compare(req.body.currentPassword, req.user.passwordHash || "");
    if (!ok) return res.status(400).json({ message: "Current password is incorrect" });
    req.user.passwordHash = await bcrypt.hash(req.body.newPassword, 10);
    await req.user.save();
    res.json({ message: "Password updated" });
  }
);

module.exports = router;

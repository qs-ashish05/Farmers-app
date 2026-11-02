const express = require("express");
const { body } = require("express-validator");
const bcrypt = require("bcryptjs");
const User = require("../models/User");
const Product = require("../models/Product");
const Order = require("../models/Order");
const { authRequired, requireRoles, ROLES } = require("../middleware/auth");
const { REGISTRATION_STATUS } = require("../utils/constants");
const { makeFarmerId, makeTempPassword } = require("../utils/ids");
const { sendApprovalEmail, sendRejectionEmail } = require("../utils/email");
const { publicUser } = require("../utils/publicUser");
const { handleValidation } = require("../validators/common");

const router = express.Router();

router.use(authRequired, requireRoles(ROLES.ADMIN));

router.get("/farmers", async (req, res) => {
  const status = req.query.status;
  const filter = { role: ROLES.FARMER };
  if (status) filter.registrationStatus = status;
  const farmers = await User.find(filter).sort({ createdAt: -1 });
  res.json({ farmers: farmers.map(publicUser) });
});

router.get("/farmers/:id", async (req, res) => {
  const farmer = await User.findOne({ _id: req.params.id, role: ROLES.FARMER });
  if (!farmer) return res.status(404).json({ message: "Farmer not found" });
  res.json({ farmer: publicUser(farmer) });
});

router.post(
  "/farmers/:id/approve",
  handleValidation,
  async (req, res) => {
    const farmer = await User.findOne({ _id: req.params.id, role: ROLES.FARMER });
    if (!farmer) return res.status(404).json({ message: "Farmer not found" });
    if (farmer.registrationStatus === REGISTRATION_STATUS.APPROVED && farmer.farmerId) {
      return res.status(400).json({ message: "This farmer is already approved" });
    }

    let farmerId = farmer.farmerId;
    if (!farmerId) {
      do {
        farmerId = makeFarmerId(farmer.address?.state);
      } while (await User.exists({ farmerId }));
    }

    const tempPassword = makeTempPassword();
    farmer.farmerId = farmerId;
    farmer.passwordHash = await bcrypt.hash(tempPassword, 10);
    farmer.registrationStatus = REGISTRATION_STATUS.APPROVED;
    farmer.rejectionReason = undefined;
    await farmer.save();
    await sendApprovalEmail(farmer, tempPassword);

    res.json({
      message: "Farmer approved. Credentials emailed.",
      farmer: publicUser(farmer),
      sandboxCredentials:
        process.env.NODE_ENV === "production"
          ? undefined
          : { farmerId, tempPassword },
    });
  }
);

router.post(
  "/farmers/:id/reject",
  body("reason").trim().isLength({ min: 8 }).withMessage("Write a short reason the farmer can act on"),
  handleValidation,
  async (req, res) => {
    const farmer = await User.findOne({ _id: req.params.id, role: ROLES.FARMER });
    if (!farmer) return res.status(404).json({ message: "Farmer not found" });
    farmer.registrationStatus = REGISTRATION_STATUS.REJECTED;
    farmer.rejectionReason = req.body.reason;
    await farmer.save();
    await sendRejectionEmail(farmer, req.body.reason);
    res.json({ message: "Rejection email sent. Farmer can edit and resubmit.", farmer: publicUser(farmer) });
  }
);

router.get("/analytics", async (_req, res) => {
  const [farmers, pending, buyers, bulk, listings, orders] = await Promise.all([
    User.countDocuments({ role: ROLES.FARMER, registrationStatus: REGISTRATION_STATUS.APPROVED }),
    User.countDocuments({ role: ROLES.FARMER, registrationStatus: REGISTRATION_STATUS.PENDING }),
    User.countDocuments({ role: ROLES.BUYER }),
    User.countDocuments({ role: ROLES.BULK_BUYER }),
    Product.countDocuments({ isActive: true }),
    Order.countDocuments(),
  ]);
  res.json({
    approvedFarmers: farmers,
    pendingVerifications: pending,
    buyers,
    bulkBuyers: bulk,
    activeListings: listings,
    orders,
  });
});

router.get("/users", async (_req, res) => {
  const users = await User.find({ role: { $ne: ROLES.ADMIN } })
    .select("name email phone role registrationStatus farmerId createdAt isActive")
    .sort({ createdAt: -1 })
    .limit(200);
  res.json({ users });
});

router.patch("/listings/:id/moderate", async (req, res) => {
  const listing = await Product.findByIdAndUpdate(
    req.params.id,
    { isActive: req.body.isActive === true },
    { new: true }
  );
  if (!listing) return res.status(404).json({ message: "Listing not found" });
  res.json({ listing });
});

module.exports = router;

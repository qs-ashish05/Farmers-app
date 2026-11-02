const express = require("express");
const { body } = require("express-validator");
const Product = require("../models/Product");
const Order = require("../models/Order");
const { authRequired, requireRoles, ROLES } = require("../middleware/auth");
const { handleValidation } = require("../validators/common");
const { makeOrderNumber } = require("../utils/ids");

const router = express.Router();

router.get("/products", async (req, res) => {
  const filter = { isActive: true };
  if (req.query.crop) filter.crop = new RegExp(req.query.crop, "i");
  if (req.query.state) filter["location.state"] = req.query.state;
  if (req.query.city) filter["location.city"] = req.query.city;
  if (req.query.maxPrice) filter.pricePerKg = { $lte: Number(req.query.maxPrice) };
  const products = await Product.find(filter)
    .populate("farmer", "name farmerId address")
    .sort({ createdAt: -1 })
    .limit(100);
  res.json({ products });
});

router.post(
  "/orders",
  authRequired,
  requireRoles(ROLES.BUYER, ROLES.BULK_BUYER),
  body("productId").notEmpty(),
  body("quantityKg").isFloat({ min: 1 }),
  handleValidation,
  async (req, res) => {
    const product = await Product.findById(req.body.productId);
    if (!product || !product.isActive) {
      return res.status(404).json({ message: "Produce listing is not available" });
    }
    if (req.body.quantityKg > product.quantityKg) {
      return res.status(400).json({ message: "Requested quantity is more than available stock" });
    }
    const totalAmount = Math.round(req.body.quantityKg * product.pricePerKg);
    const order = await Order.create({
      orderNumber: makeOrderNumber(),
      buyer: req.user._id,
      farmer: product.farmer,
      items: [
        {
          product: product._id,
          crop: product.crop,
          quantityKg: req.body.quantityKg,
          pricePerKg: product.pricePerKg,
        },
      ],
      totalAmount,
      shippingAddress: {
        line1: req.body.line1 || req.user.address?.line1,
        city: req.body.city || req.user.address?.city,
        state: req.body.state || req.user.address?.state,
        pincode: req.body.pincode || req.user.address?.pincode,
        phone: req.user.phone,
      },
      payment: {
        gateway: "razorpay_test",
        status: "sandbox_pending",
      },
    });
    res.status(201).json({ order, payNote: "Razorpay/Stripe test checkout will attach here." });
  }
);

router.get("/orders", authRequired, requireRoles(ROLES.BUYER, ROLES.BULK_BUYER), async (req, res) => {
  const orders = await Order.find({ buyer: req.user._id }).sort({ createdAt: -1 });
  res.json({ orders });
});

module.exports = router;

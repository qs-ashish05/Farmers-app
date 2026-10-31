const mongoose = require("mongoose");
const { ORDER_STATUS, DELIVERY_STATUS } = require("../utils/constants");

const orderSchema = new mongoose.Schema(
  {
    orderNumber: { type: String, unique: true, required: true },
    buyer: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
    farmer: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
    items: [
      {
        product: { type: mongoose.Schema.Types.ObjectId, ref: "Product" },
        crop: String,
        quantityKg: Number,
        pricePerKg: Number,
      },
    ],
    totalAmount: Number,
    status: {
      type: String,
      enum: Object.values(ORDER_STATUS),
      default: ORDER_STATUS.PLACED,
    },
    delivery: {
      status: {
        type: String,
        enum: Object.values(DELIVERY_STATUS),
        default: DELIVERY_STATUS.PENDING,
      },
      driver: { type: mongoose.Schema.Types.ObjectId, ref: "User" },
      estimatedCost: Number,
      distanceKm: Number,
    },
    shippingAddress: {
      line1: String,
      city: String,
      state: String,
      pincode: String,
      phone: String,
    },
    payment: {
      gateway: { type: String, default: "razorpay_test" },
      status: { type: String, default: "sandbox_pending" },
      reference: String,
    },
  },
  { timestamps: true }
);

module.exports = mongoose.model("Order", orderSchema);

const mongoose = require("mongoose");

const productSchema = new mongoose.Schema(
  {
    farmer: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
    crop: { type: String, required: true, trim: true },
    variety: String,
    quantityKg: { type: Number, required: true, min: 1 },
    pricePerKg: { type: Number, required: true, min: 1 },
    harvestDate: { type: Date, required: true },
    images: [String],
    location: {
      state: String,
      city: String,
      pincode: String,
    },
    freshnessNote: String,
    isActive: { type: Boolean, default: true },
  },
  { timestamps: true }
);

productSchema.index({ crop: "text", variety: "text" });
productSchema.index({ "location.state": 1, "location.city": 1, pricePerKg: 1 });

module.exports = mongoose.model("Product", productSchema);

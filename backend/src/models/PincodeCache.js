const mongoose = require("mongoose");

const pincodeCacheSchema = new mongoose.Schema(
  {
    cityKey: { type: String, required: true, unique: true },
    state: String,
    city: String,
    offices: [
      {
        name: String,
        pincode: String,
        district: String,
        state: String,
        branchType: String,
      },
    ],
    fetchedAt: { type: Date, default: Date.now },
  },
  { timestamps: true }
);

module.exports = mongoose.model("PincodeCache", pincodeCacheSchema);

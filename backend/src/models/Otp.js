import mongoose from "mongoose";

const otpSchema = new mongoose.Schema({
  channel: { type: String, enum: ["email", "phone"], required: true },
  destination: { type: String, required: true },
  codeHash: { type: String, required: true },
  purpose: { type: String, default: "verify_contact" },
  attempts: { type: Number, default: 0 },
  expiresAt: { type: Date, required: true },
});

otpSchema.index({ expiresAt: 1 }, { expireAfterSeconds: 0 });
otpSchema.index({ destination: 1, purpose: 1 });

export default mongoose.model("Otp", otpSchema);

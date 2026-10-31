import mongoose from "mongoose";

const captchaSchema = new mongoose.Schema({
  captchaId: { type: String, required: true, unique: true },
  text: { type: String, required: true },
  expiresAt: { type: Date, required: true },
});

captchaSchema.index({ expiresAt: 1 }, { expireAfterSeconds: 0 });

export default mongoose.model("Captcha", captchaSchema);

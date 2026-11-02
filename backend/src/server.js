import "dotenv/config";
import path from "path";
import { fileURLToPath } from "url";
import express from "express";
import cors from "cors";
import helmet from "helmet";
import morgan from "morgan";
import { connectDb } from "./config/db.js";
import locationRoutes from "./routes/locations.js";
import ifscRoutes from "./routes/ifsc.js";
import { captchaRouter } from "./routes/captcha.js";
import otpRoutes from "./routes/otp.js";
import farmerRoutes from "./routes/farmers.js";
import authRoutes from "./routes/auth.js";
import adminRoutes from "./routes/admin.js";
import marketplaceRoutes from "./routes/marketplace.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const app = express();
const port = Number(process.env.PORT || 5000);

app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
app.use(
  cors({
    origin: process.env.CLIENT_URL || "http://localhost:5173",
    credentials: true,
  })
);
app.use(morgan("dev"));
app.use(express.json({ limit: "2mb" }));
app.use(express.urlencoded({ extended: true }));
app.use("/uploads", express.static(path.join(__dirname, "../uploads")));

app.get("/api/health", (_req, res) => {
  res.json({
    ok: true,
    service: "kisan-haat",
    country: "IN",
    currency: "INR",
  });
});

app.use("/api/locations", locationRoutes);
app.use("/api/ifsc", ifscRoutes);
app.use("/api/captcha", captchaRouter);
app.use("/api/otp", otpRoutes);
app.use("/api/farmers", farmerRoutes);
app.use("/api/auth", authRoutes);
app.use("/api/admin", adminRoutes);
app.use("/api/marketplace", marketplaceRoutes);

app.use((err, _req, res, _next) => {
  console.error(err);
  res.status(err.status || 500).json({ message: err.message || "Server error" });
});

connectDb()
  .then(() => {
    app.listen(port, () => {
      console.log(`API listening on http://localhost:${port}`);
    });
  })
  .catch((error) => {
    console.error("Failed to start", error);
    process.exit(1);
  });

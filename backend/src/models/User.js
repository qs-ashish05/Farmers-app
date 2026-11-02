import mongoose from "mongoose";
import { ROLES, REGISTRATION_STATUS } from "../utils/constants.js";

const addressSchema = new mongoose.Schema(
  {
    line1: String,
    line2: String,
    state: String,
    city: String,
    pincode: String,
    postOffice: String,
    district: String,
  },
  { _id: false }
);

const bankSchema = new mongoose.Schema(
  {
    accountNumber: String,
    ifsc: String,
    bankName: String,
    branch: String,
    bankCity: String,
    bankState: String,
    cancelledChequeUrl: String,
  },
  { _id: false }
);

const userSchema = new mongoose.Schema(
  {
    role: {
      type: String,
      enum: Object.values(ROLES),
      required: true,
    },
    farmerId: { type: String, unique: true, sparse: true },
    name: { type: String, required: true, trim: true },
    panNumber: { type: String, uppercase: true, unique: true, sparse: true },
    panDocumentUrl: String,
    email: { type: String, required: true, lowercase: true, unique: true },
    phone: { type: String, required: true, unique: true },
    passwordHash: String,
    address: addressSchema,
    bank: bankSchema,
    registrationRequestId: { type: String, unique: true, sparse: true },
    registrationStatus: {
      type: String,
      enum: Object.values(REGISTRATION_STATUS),
      default: REGISTRATION_STATUS.PENDING,
    },
    rejectionReason: String,
    emailVerified: { type: Boolean, default: false },
    phoneVerified: { type: Boolean, default: false },
    isActive: { type: Boolean, default: true },
    gstin: String,
    lastLoginAt: Date,
  },
  { timestamps: true }
);

userSchema.index({ role: 1, registrationStatus: 1 });

export default mongoose.model("User", userSchema);

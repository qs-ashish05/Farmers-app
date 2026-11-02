require("dotenv").config();
const bcrypt = require("bcryptjs");
const { connectDb } = require("../config/db");
const User = require("../models/User");
const { ROLES, REGISTRATION_STATUS } = require("../utils/constants");

async function seed() {
  await connectDb();
  const email = (process.env.ADMIN_EMAIL || "admin@kisanhaat.in").toLowerCase();
  const password = process.env.ADMIN_PASSWORD || "Admin@12345";
  const name = process.env.ADMIN_NAME || "Kisan Haat Admin";

  let admin = await User.findOne({ email });
  const passwordHash = await bcrypt.hash(password, 10);
  if (!admin) {
    admin = await User.create({
      role: ROLES.ADMIN,
      name,
      email,
      phone: "9999999999",
      passwordHash,
      registrationStatus: REGISTRATION_STATUS.APPROVED,
    });
    console.log("Admin created", email);
  } else {
    admin.passwordHash = passwordHash;
    admin.role = ROLES.ADMIN;
    await admin.save();
    console.log("Admin password refreshed", email);
  }
  process.exit(0);
}

seed().catch((error) => {
  console.error(error);
  process.exit(1);
});

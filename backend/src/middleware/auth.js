import jwt from "jsonwebtoken";
import User from "../models/User.js";
import { ROLES, REGISTRATION_STATUS } from "../utils/constants.js";

function signToken(user) {
  return jwt.sign(
    { sub: user._id.toString(), role: user.role, farmerId: user.farmerId || null },
    process.env.JWT_SECRET,
    { expiresIn: "7d" }
  );
}

async function authRequired(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    const token = header.startsWith("Bearer ") ? header.slice(7) : null;
    if (!token) {
      return res.status(401).json({ message: "Please log in" });
    }
    const payload = jwt.verify(token, process.env.JWT_SECRET);
    const user = await User.findById(payload.sub);
    if (!user || !user.isActive) {
      return res.status(401).json({ message: "Account is not active" });
    }
    req.user = user;
    next();
  } catch {
    return res.status(401).json({ message: "Invalid or expired session" });
  }
}

function requireRoles(...roles) {
  return (req, res, next) => {
    if (!req.user || !roles.includes(req.user.role)) {
      return res.status(403).json({ message: "You do not have access to this section" });
    }
    next();
  };
}

function requireApprovedFarmer(req, res, next) {
  if (
    req.user.role !== ROLES.FARMER ||
    req.user.registrationStatus !== REGISTRATION_STATUS.APPROVED
  ) {
    return res.status(403).json({ message: "Farmer account is not approved yet" });
  }
  next();
}

export { signToken, authRequired, requireRoles, requireApprovedFarmer, ROLES };

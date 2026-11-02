import { body, validationResult } from "express-validator";
import {
  INDIAN_PAN_REGEX,
  INDIAN_PHONE_REGEX,
  INDIAN_PINCODE_REGEX,
  INDIAN_IFSC_REGEX,
  INDIAN_ACCOUNT_REGEX,
} from "../utils/constants.js";

function handleValidation(req, res, next) {
  const errors = validationResult(req);
  if (errors.isEmpty()) {
    next();
    return;
  }
  return res.status(422).json({
    message: "Please correct the highlighted fields",
    errors: errors.array().map((e) => ({ field: e.path, message: e.msg })),
  });
}

const indianEmail = () =>
  body("email")
    .trim()
    .toLowerCase()
    .isEmail()
    .withMessage("Enter a valid email address")
    .isLength({ max: 120 })
    .withMessage("Email is too long");

const indianPhone = (field = "phone") =>
  body(field)
    .trim()
    .customSanitizer((value) => String(value || "").replace(/^(\+91|91)/, "").replace(/\s+/g, ""))
    .matches(INDIAN_PHONE_REGEX)
    .withMessage("Enter a valid 10-digit Indian mobile number starting with 6, 7, 8 or 9");

const indianPan = () =>
  body("panNumber")
    .trim()
    .toUpperCase()
    .matches(INDIAN_PAN_REGEX)
    .withMessage("Enter a valid PAN (AAAAA9999A)");

const indianPincode = () =>
  body("pincode")
    .trim()
    .matches(INDIAN_PINCODE_REGEX)
    .withMessage("Enter a valid 6-digit Indian PIN code");

const indianIfsc = () =>
  body("ifsc")
    .trim()
    .toUpperCase()
    .matches(INDIAN_IFSC_REGEX)
    .withMessage("Enter a valid IFSC code (e.g. HDFC0000001)");

const indianAccount = () =>
  body("accountNumber")
    .trim()
    .matches(INDIAN_ACCOUNT_REGEX)
    .withMessage("Enter a valid Indian bank account number (9–18 digits)");

export {
  handleValidation,
  indianEmail,
  indianPhone,
  indianPan,
  indianPincode,
  indianIfsc,
  indianAccount,
};

const INDIAN_PAN_REGEX = /^[A-Z]{5}[0-9]{4}[A-Z]$/;
const INDIAN_PHONE_REGEX = /^[6-9]\d{9}$/;
const INDIAN_PINCODE_REGEX = /^[1-9][0-9]{5}$/;
const INDIAN_IFSC_REGEX = /^[A-Z]{4}0[A-Z0-9]{6}$/;
const INDIAN_ACCOUNT_REGEX = /^\d{9,18}$/;

const ROLES = Object.freeze({
  FARMER: "farmer",
  BUYER: "buyer",
  BULK_BUYER: "bulk_buyer",
  ADMIN: "admin",
  DRIVER: "driver",
});

const REGISTRATION_STATUS = Object.freeze({
  PENDING: "pending",
  APPROVED: "approved",
  REJECTED: "rejected",
});

const ORDER_STATUS = Object.freeze({
  PLACED: "placed",
  ACCEPTED: "accepted",
  REJECTED: "rejected",
  PACKED: "packed",
  DISPATCHED: "dispatched",
});

const DELIVERY_STATUS = Object.freeze({
  PENDING: "pending",
  PICKED_UP: "picked_up",
  IN_TRANSIT: "in_transit",
  DELIVERED: "delivered",
});

export {
  INDIAN_PAN_REGEX,
  INDIAN_PHONE_REGEX,
  INDIAN_PINCODE_REGEX,
  INDIAN_IFSC_REGEX,
  INDIAN_ACCOUNT_REGEX,
  ROLES,
  REGISTRATION_STATUS,
  ORDER_STATUS,
  DELIVERY_STATUS,
};

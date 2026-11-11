// Uses Vite proxy to localhost:8080 in dev; falls back to absolute URL in production
const BASE_URL = import.meta.env.PROD ? "http://localhost:8080/api/v1" : "/api/v1";

const getAuthHeaders = () => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = { "Content-Type": "application/json" };
  if (token) {
    headers["Authorization"] = `Bearer ${token}`;
  }
  return headers;
};

// Submit registration request with PDF files
export const submitRegistration = async (formData) => {
  const res = await fetch(`${BASE_URL}/request`, {
    method: "POST",
    body: formData,
  });
  return res.json();
};

// Verify OTP
export const verifyOtp = async (requestId, otp) => {
  const res = await fetch(`${BASE_URL}/verify-otp`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ requestId, otp }),
  });
  return res.json();
};

// Get request status by PAN
export const getRequestStatusByPan = async (panNumber) => {
  const res = await fetch(`${BASE_URL}/request/status/${panNumber}`);
  return res.json();
};

// Get request by ID
export const getRequestById = async (id) => {
  const res = await fetch(`${BASE_URL}/request/${id}`, {
    headers: getAuthHeaders(),
  });
  return res.json();
};

// Get pending requests
export const getPendingRequests = async () => {
  const res = await fetch(`${BASE_URL}/admin/requests/pending`, {
    headers: getAuthHeaders(),
  });
  return res.json();
};

// Generic login (works for any role)
export const login = async (username, password) => {
  const res = await fetch(`${BASE_URL}/admin/login`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username, password }),
  });
  return res.json();
};

// Admin decision (approve/reject)
export const adminDecision = async (reqId, status, remarks) => {
  const res = await fetch(`${BASE_URL}/admin/requests/decision`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify({ req_id: reqId, status, remarks }),
  });
  return res.json();
};

// Get all requests (for admin search)
export const getAllRequests = async () => {
  const res = await fetch(`${BASE_URL}/request`, {
    headers: getAuthHeaders(),
  });
  return res.json();
};

// Download document (PAN or BANK) by request ID
export const downloadDocument = async (requestId, type) => {
  const res = await fetch(`${BASE_URL}/admin/documents/${requestId}/${type}`, {
    headers: getAuthHeaders(),
  });
  if (!res.ok) {
    throw new Error("Document not found");
  }
  return res.blob();
};

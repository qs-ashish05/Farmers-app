// Uses the Vite proxy in development and the configured API origin in production.
const BASE_API = import.meta.env.BASE_API.replace(/\/+$/, "");
const BASE_URL = import.meta.env.PROD ? `${BASE_API}/api/v1` : "/api/v1";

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

export const regenerateFarmerOtp = async (requestId) => {
  const res = await fetch(`${BASE_URL}/request/${requestId}/regenerate-otp`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not regenerate the OTP.");
  }
  return data;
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

export const getFarmerProfile = async () => {
  const res = await fetch(`${BASE_URL}/auth/profile`, { headers: getAuthHeaders() });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not load your profile.");
  }
  return data;
};

export const changePassword = async (currentPassword, newPassword) => {
  const res = await fetch(`${BASE_URL}/auth/password`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({ currentPassword, newPassword }),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok || !data.success) {
    throw new Error(data.message || "Could not change your password.");
  }
  return data;
};

export const getBuyerProfile = async (emailId) => {
  const params = new URLSearchParams({ emailId });
  const res = await fetch(`${BASE_URL}/users?${params}`, { headers: getAuthHeaders() });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not load your account information.");
  }
  return data;
};

export const updateBuyerAddress = async (address) => {
  const res = await fetch(`${BASE_URL}/users/address`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify(address),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not update your delivery address.");
  }
  return data;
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

// Create a product with its image
export const createProduct = async (formData) => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(`${BASE_URL}/products`, {
    method: "POST",
    headers,
    body: formData,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not add the product.");
  }
  return data;
};

export const addProductImages = async (productId, images) => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const formData = new FormData();
  images.forEach((image) => formData.append("images", image));
  const res = await fetch(`${BASE_URL}/products/${productId}/images`, {
    method: "POST",
    headers,
    body: formData,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not add product photos.");
  }
  return data;
};

// Get products owned by the authenticated farmer
export const getProducts = async () => {
  const res = await fetch(`${BASE_URL}/products`, {
    headers: getAuthHeaders(),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not load your products.");
  }
  return data;
};

// Update a product and optionally replace its image
export const updateProduct = async (productId, formData) => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(`${BASE_URL}/products/${productId}`, {
    method: "PUT",
    headers,
    body: formData,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not update the product.");
  }
  return data;
};

// Load a product image with the farmer's authorization token
export const getProductImages = async (productId) => {
  const res = await fetch(`${BASE_URL}/products/${productId}/images`, {
    headers: getAuthHeaders(),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || "Could not load product photos.");
  }
  return data;
};

export const getProductImage = async (productId, imageId) => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const imagePath = imageId
    ? `/products/${productId}/images/${imageId}`
    : `/products/${productId}/image`;
  const res = await fetch(`${BASE_URL}${imagePath}`, { headers });
  if (!res.ok) {
    throw new Error("Could not load the product image.");
  }
  return res.blob();
};

const readShoppingResponse = async (res, fallback) => {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || data.detail || fallback);
  }
  return data;
};

export const getCatalogFilters = async () => {
  const res = await fetch(`${BASE_URL}/products/catalog/filters`, { headers: getAuthHeaders() });
  return readShoppingResponse(res, "Could not load catalog filters.");
};

export const getBuyerCatalogProducts = async () => {
  const res = await fetch(`${BASE_URL}/products`, { headers: getAuthHeaders() });
  return readShoppingResponse(res, "Could not load products.");
};

export const searchProductCatalog = async (filters, page = 0, size = 20) => {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  Object.entries(filters).forEach(([key, value]) => {
    if (value !== "" && value !== null && value !== undefined && value !== false) {
      params.set(key, String(value));
    }
  });
  const res = await fetch(`${BASE_URL}/products/catalog/search?${params}`, { headers: getAuthHeaders() });
  return readShoppingResponse(res, "Could not search products.");
};

export const getShoppingCart = async () => {
  const res = await fetch(`${BASE_URL}/cart`, { headers: getAuthHeaders() });
  return readShoppingResponse(res, "Could not load your cart.");
};

export const setShoppingCartQuantity = async (productId, quantity) => {
  const res = await fetch(`${BASE_URL}/cart/items/${productId}`, {
    method: "PUT",
    headers: getAuthHeaders(),
    body: JSON.stringify({ quantity }),
  });
  return readShoppingResponse(res, "Could not update your cart.");
};

export const removeShoppingCartItem = async (productId) => {
  const res = await fetch(`${BASE_URL}/cart/items/${productId}`, {
    method: "DELETE",
    headers: getAuthHeaders(),
  });
  return readShoppingResponse(res, "Could not remove this item.");
};

export const clearShoppingCart = async () => {
  const res = await fetch(`${BASE_URL}/cart/items`, {
    method: "DELETE",
    headers: getAuthHeaders(),
  });
  return readShoppingResponse(res, "Could not clear your cart.");
};

export const getBuyerOrders = async () => {
  const res = await fetch(`${BASE_URL}/orders`, { headers: getAuthHeaders() });
  return readShoppingResponse(res, "Could not load your orders.");
};

export const checkoutShoppingCart = async () => {
  const res = await fetch(`${BASE_URL}/orders/checkout`, {
    method: "POST",
    headers: getAuthHeaders(),
  });
  return readShoppingResponse(res, "Could not start checkout.");
};

export const verifyBuyerCheckoutPayment = async (attemptId, payment) => {
  const res = await fetch(`${BASE_URL}/orders/checkout/${attemptId}/verify`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: JSON.stringify(payment),
  });
  return readShoppingResponse(res, "Could not verify the Razorpay payment.");
};

export const cancelBuyerOrder = async (orderId) => {
  const res = await fetch(`${BASE_URL}/orders/${orderId}/cancel`, {
    method: "POST",
    headers: getAuthHeaders(),
  });
  return readShoppingResponse(res, "Could not cancel this order.");
};

const BASE_API = import.meta.env.BASE_API.replace(/\/+$/, "");
const BASE_URL = import.meta.env.PROD ? `${BASE_API}/api/v1` : "/api/v1";

export const getFarmerSales = async (farmerUserId) => {
  const token = localStorage.getItem("token") || localStorage.getItem("adminToken");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(
    `${BASE_URL}/orders/seller/${encodeURIComponent(farmerUserId)}/sales`,
    { headers },
  );
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.message || data.detail || "Could not load your sales.");
  }
  return data;
};
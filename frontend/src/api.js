const API = "/api";

function getToken() {
  return localStorage.getItem("kh_token");
}

export async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) };
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (!(options.body instanceof FormData) && !headers["Content-Type"] && options.body) {
    headers["Content-Type"] = "application/json";
  }
  const res = await fetch(`${API}${path}`, { ...options, headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const error = new Error(data.message || "Request failed");
    error.details = data.errors;
    error.status = res.status;
    throw error;
  }
  return data;
}

export function setSession(token, user) {
  localStorage.setItem("kh_token", token);
  localStorage.setItem("kh_user", JSON.stringify(user));
}

export function clearSession() {
  localStorage.removeItem("kh_token");
  localStorage.removeItem("kh_user");
}

export function readUser() {
  try {
    return JSON.parse(localStorage.getItem("kh_user") || "null");
  } catch {
    return null;
  }
}

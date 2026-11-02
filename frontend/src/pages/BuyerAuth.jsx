import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function BuyerAuth() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = useState("login");
  const [states, setStates] = useState([]);
  const [cities, setCities] = useState([]);
  const [error, setError] = useState("");
  const [form, setForm] = useState({
    role: "buyer",
    name: "",
    email: "",
    phone: "",
    password: "",
    state: "",
    city: "",
    pincode: "",
    line1: "",
    gstin: "",
  });

  useEffect(() => {
    api("/locations/states").then((d) => setStates(d.states));
  }, []);
  useEffect(() => {
    if (!form.state) return;
    api(`/locations/cities?state=${encodeURIComponent(form.state)}`).then((d) => setCities(d.cities));
  }, [form.state]);

  async function onSubmit(e) {
    e.preventDefault();
    setError("");
    try {
      if (mode === "login") {
        const data = await api("/auth/login", {
          method: "POST",
          body: JSON.stringify({ email: form.email, password: form.password }),
        });
        login(data.token, data.user);
      } else {
        const data = await api("/auth/buyer/register", {
          method: "POST",
          body: JSON.stringify(form),
        });
        login(data.token, data.user);
      }
      navigate("/market");
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="card form-card" style={{ maxWidth: 560 }}>
      <div className="split">
        <button className={`btn ${mode === "login" ? "primary" : "ghost"}`} onClick={() => setMode("login")}>
          Login
        </button>
        <button className={`btn ${mode === "register" ? "primary" : "ghost"}`} onClick={() => setMode("register")}>
          Register
        </button>
      </div>
      <h2>{mode === "login" ? "Buyer / bulk buyer login" : "Create a kitchen or kirana account"}</h2>
      {error ? <div className="alert error">{error}</div> : null}
      <form onSubmit={onSubmit} className="form-grid">
        {mode === "register" ? (
          <>
            <div>
              <label>Role</label>
              <select value={form.role} onChange={(e) => setForm({ ...form, role: e.target.value })}>
                <option value="buyer">Household / retail buyer</option>
                <option value="bulk_buyer">Bulk buyer (hotel, processor, mandi trader-direct)</option>
              </select>
            </div>
            <div>
              <label>Name</label>
              <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} required />
            </div>
            <div>
              <label>Mobile</label>
              <input value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} required />
            </div>
            <div>
              <label>State</label>
              <select value={form.state} onChange={(e) => setForm({ ...form, state: e.target.value, city: "" })} required>
                <option value="">Select</option>
                {states.map((s) => (
                  <option key={s}>{s}</option>
                ))}
              </select>
            </div>
            <div>
              <label>City</label>
              <select value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} required>
                <option value="">Select</option>
                {cities.map((c) => (
                  <option key={c}>{c}</option>
                ))}
              </select>
            </div>
            <div>
              <label>PIN code</label>
              <input value={form.pincode} onChange={(e) => setForm({ ...form, pincode: e.target.value })} required />
            </div>
            <div className="span-2">
              <label>GSTIN (bulk buyers)</label>
              <input value={form.gstin} onChange={(e) => setForm({ ...form, gstin: e.target.value.toUpperCase() })} />
            </div>
          </>
        ) : null}
        <div className={mode === "login" ? "span-2" : ""}>
          <label>Email</label>
          <input type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} required />
        </div>
        <div className={mode === "login" ? "span-2" : ""}>
          <label>Password</label>
          <input type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} required />
        </div>
        <button className="btn primary span-2">{mode === "login" ? "Login" : "Create account"}</button>
      </form>
    </div>
  );
}

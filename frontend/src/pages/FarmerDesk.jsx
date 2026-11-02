import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function FarmerDesk() {
  const { user } = useAuth();
  const [listings, setListings] = useState([]);
  const [orders, setOrders] = useState([]);
  const [earnings, setEarnings] = useState(null);
  const [form, setForm] = useState({ crop: "Tomato", quantityKg: 100, pricePerKg: 28, harvestDate: "", freshnessNote: "Picked this week" });
  const [error, setError] = useState("");

  async function load() {
    const [l, o, e] = await Promise.all([
      api("/farmers/me/listings"),
      api("/farmers/me/orders"),
      api("/farmers/me/earnings"),
    ]);
    setListings(l.listings);
    setOrders(o.orders);
    setEarnings(e);
  }

  useEffect(() => {
    if (user?.role === "farmer") load().catch((err) => setError(err.message));
  }, [user]);

  if (!user || user.role !== "farmer") {
    return (
      <div className="card">
        <p>
          Farmer desk needs a Farmer ID login. <Link to="/login">Log in</Link>
        </p>
      </div>
    );
  }

  async function addListing(e) {
    e.preventDefault();
    await api("/farmers/me/listings", { method: "POST", body: JSON.stringify(form) });
    load();
  }

  return (
    <div>
      <h2>Namaste, {user.name}</h2>
      <p className="hint">
        Farmer ID <code>{user.farmerId}</code> · {user.address?.city}, {user.address?.state}
      </p>
      {earnings ? (
        <div className="stat">
          <b>₹ {earnings.earningsInr}</b> from {earnings.acceptedOrders} accepted orders
        </div>
      ) : null}
      {error ? <div className="alert error">{error}</div> : null}

      <div className="grid-3" style={{ marginTop: 18 }}>
        <form className="card" onSubmit={addListing}>
          <h3>Add produce</h3>
          <label>Crop</label>
          <input value={form.crop} onChange={(e) => setForm({ ...form, crop: e.target.value })} />
          <label>Quantity (kg)</label>
          <input type="number" value={form.quantityKg} onChange={(e) => setForm({ ...form, quantityKg: Number(e.target.value) })} />
          <label>Price ₹ / kg</label>
          <input type="number" value={form.pricePerKg} onChange={(e) => setForm({ ...form, pricePerKg: Number(e.target.value) })} />
          <label>Harvest date</label>
          <input type="date" value={form.harvestDate} onChange={(e) => setForm({ ...form, harvestDate: e.target.value })} required />
          <button className="btn primary" style={{ marginTop: 12 }}>
            List
          </button>
        </form>
        <div className="card span-2" style={{ gridColumn: "span 2" }}>
          <h3>Your listings</h3>
          {listings.map((item) => (
            <div key={item._id} style={{ display: "flex", justifyContent: "space-between", padding: "8px 0", borderBottom: "1px solid var(--line)" }}>
              <div>
                <strong>{item.crop}</strong> · {item.quantityKg} kg · ₹{item.pricePerKg}/kg
              </div>
              <button className="btn ghost" onClick={() => api(`/farmers/me/listings/${item._id}`, { method: "DELETE" }).then(load)}>
                Delete
              </button>
            </div>
          ))}
          {!listings.length ? <p className="hint">No lots listed yet.</p> : null}
        </div>
      </div>

      <div className="card" style={{ marginTop: 16 }}>
        <h3>Orders</h3>
        {orders.map((order) => (
          <div key={order._id} className="split" style={{ justifyContent: "space-between", padding: "8px 0" }}>
            <div>
              {order.orderNumber} · ₹{order.totalAmount} · {order.status}
            </div>
            {order.status === "placed" ? (
              <div className="split">
                <button className="btn primary" onClick={() => api(`/farmers/me/orders/${order._id}/decision`, { method: "POST", body: JSON.stringify({ decision: "accept" }) }).then(load)}>
                  Accept
                </button>
                <button className="btn danger" onClick={() => api(`/farmers/me/orders/${order._id}/decision`, { method: "POST", body: JSON.stringify({ decision: "reject" }) }).then(load)}>
                  Reject
                </button>
              </div>
            ) : null}
          </div>
        ))}
        {!orders.length ? <p className="hint">No inbound orders.</p> : null}
      </div>
    </div>
  );
}

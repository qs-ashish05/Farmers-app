import { useEffect, useState } from "react";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function Market() {
  const { user } = useAuth();
  const [products, setProducts] = useState([]);
  const [crop, setCrop] = useState("");
  const [message, setMessage] = useState("");

  async function load() {
    const data = await api(`/marketplace/products?crop=${encodeURIComponent(crop)}`);
    setProducts(data.products);
  }

  useEffect(() => {
    load().catch((e) => setMessage(e.message));
  }, []);

  async function buy(product) {
    try {
      const data = await api("/marketplace/orders", {
        method: "POST",
        body: JSON.stringify({ productId: product._id, quantityKg: Math.min(5, product.quantityKg) }),
      });
      setMessage(`Order ${data.order.orderNumber} placed for ₹${data.order.totalAmount} (sandbox payment).`);
    } catch (e) {
      setMessage(e.message);
    }
  }

  return (
    <div>
      <h2>Today&apos;s mandi</h2>
      <form
        className="split"
        onSubmit={(e) => {
          e.preventDefault();
          load();
        }}
      >
        <input placeholder="Search crop — tomato, onion, paddy…" value={crop} onChange={(e) => setCrop(e.target.value)} />
        <button className="btn primary">Filter</button>
      </form>
      {message ? <div className="alert warn">{message}</div> : null}
      <div className="grid-3" style={{ marginTop: 16 }}>
        {products.map((p) => (
          <article className="card" key={p._id}>
            <h3>{p.crop}</h3>
            <p>
              ₹{p.pricePerKg}/kg · {p.quantityKg} kg available
            </p>
            <p className="hint">
              {p.location?.city}, {p.location?.state} · Farmer {p.farmer?.farmerId}
            </p>
            {user && (user.role === "buyer" || user.role === "bulk_buyer") ? (
              <button className="btn gold" onClick={() => buy(p)}>
                Place 5 kg order
              </button>
            ) : (
              <p className="hint">Log in as a buyer to checkout.</p>
            )}
          </article>
        ))}
      </div>
      {!products.length ? <p className="hint">No lots yet. Approved farmers can list produce from their desk.</p> : null}
    </div>
  );
}

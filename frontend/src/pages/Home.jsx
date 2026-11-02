import { Link } from "react-router-dom";

export default function Home() {
  return (
    <>
      <section className="hero">
        <div>
          <div className="kicker">SIH 2026 · PSID 26033</div>
          <h1>Sell the harvest once. Let the plate pay the farmer, not the chain of traders.</h1>
          <p className="lede">
            Kisan Haat is a digital mandi for India: farmers list produce, households and bulk buyers
            purchase directly, and a simulated logistics layer estimates delivery. Fewer middlemen,
            a fairer rupee for the grower, a lighter bill for the kitchen.
          </p>
          <div className="split" style={{ marginTop: 18 }}>
            <Link className="btn primary" to="/register">
              Register as a farmer
            </Link>
            <Link className="btn gold" to="/market">
              Browse today&apos;s mandi
            </Link>
          </div>
        </div>
        <div className="hero-card">
          <h3>How a farmer joins</h3>
          <ol>
            <li>Fill PAN, address (India Post PIN), contact and bank (IFSC lookup).</li>
            <li>Get a registration request ID while admin verifies documents.</li>
            <li>On approval, a Farmer ID is created and login credentials are emailed.</li>
            <li>If rejected, edit the same form and send it again.</li>
          </ol>
          <div className="stat-row">
            <div className="stat">
              <b>4 roles</b>
              Farmer, buyer, bulk, admin
            </div>
            <div className="stat">
              <b>₹ INR</b>
              India-only commerce
            </div>
            <div className="stat">
              <b>OTP</b>
              Sandbox email / mobile
            </div>
          </div>
        </div>
      </section>
      <section className="grid-3" style={{ marginBottom: 40 }}>
        <article className="card">
          <h3>For farmers</h3>
          <p>List crop, quintals, harvest date and mandi price. Accept or decline orders. Track earnings.</p>
        </article>
        <article className="card">
          <h3>For kitchens &amp; kiranas</h3>
          <p>Search by crop, state, price and freshness. Cart and checkout in test-mode payments later.</p>
        </article>
        <article className="card">
          <h3>Virtual logistics</h3>
          <p>Delivery cost from distance and weight, plus batching nearby orders — software only, no fleet.</p>
        </article>
      </section>
    </>
  );
}

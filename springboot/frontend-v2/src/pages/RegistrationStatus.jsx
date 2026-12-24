import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { getRequestStatusByPan } from "../services/api";

const RegistrationStatus = () => {
  const [pan, setPan] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";

    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, []);

  const handleSearch = async (e) => {
    e.preventDefault();
    if (!pan.trim()) return;
    setLoading(true);
    setError("");
    setResult(null);
    try {
      const data = await getRequestStatusByPan(pan);
      if (data.requestId) {
        setResult(data);
      } else {
        setError(data.message || "No registration found for this PAN.");
      }
    } catch {
      setError("No registration found for this PAN.");
    }
    setLoading(false);
  };

  return (
    <main className="registration-page registration-status-page">
      <nav className="registration-topbar" aria-label="Main navigation">
        <Link className="registration-brand" to="/" aria-label="AMKURA home">
          <img className="amkura-brand-logo" src="/Icon.jpeg" alt="" />
          <span>AMKURA</span>
        </Link>
        <Link className="registration-back" to="/">&larr; Back to home</Link>
      </nav>

      <div className="registration-layout registration-status-layout">
        <section className="registration-intro registration-status-intro" aria-labelledby="status-intro-title">
          <span className="registration-orbit registration-orbit-one" aria-hidden="true" />
          <span className="registration-orbit registration-orbit-two" aria-hidden="true" />
          <span className="registration-eyebrow">A CLEAR VIEW OF WHAT COMES NEXT</span>
          <h1 id="status-intro-title">Your application, with a little more clarity.</h1>
          <p>Keep track of your place in the AMKURA marketplace and see the latest update on your registration request.</p>

          <div className="registration-points">
            <div>
              <span aria-hidden="true">01</span>
              <p><strong>Look up your request</strong><small>Use the PAN entered with your application.</small></p>
            </div>
            <div>
              <span aria-hidden="true">02</span>
              <p><strong>See the latest status</strong><small>Your current review result appears here.</small></p>
            </div>
            <div>
              <span aria-hidden="true">03</span>
              <p><strong>Keep your request ID</strong><small>It helps you refer to your application later.</small></p>
            </div>
          </div>
        </section>

        <section className="registration-card registration-status-card" aria-labelledby="status-form-title">
          <header className="registration-card-header">
            <div>
              <span className="registration-step-label">APPLICATION TRACKER</span>
              <h2 id="status-form-title">Check your status</h2>
              <p>Enter the PAN linked to your registration request.</p>
            </div>
            <span className="registration-secure-badge"><span aria-hidden="true">●</span> Private lookup</span>
          </header>

          <form className="registration-status-form" onSubmit={handleSearch}>
            <label className="registration-status-label" htmlFor="registration-pan">PAN number</label>
            <input
              id="registration-pan"
              type="text"
              value={pan}
              onChange={(e) => setPan(e.target.value)}
              className="registration-status-input"
              placeholder="e.g. ABCDE1234F"
              autoComplete="off"
              maxLength={10}
              aria-describedby="registration-pan-hint"
              required
            />
            <small id="registration-pan-hint" className="registration-status-hint">Enter the same PAN used when you submitted your application.</small>
            <button type="submit" className="registration-status-submit" disabled={loading}>
              {loading ? "Searching…" : "Find my application"}
              {!loading && <span aria-hidden="true">&rarr;</span>}
            </button>
          </form>

          {error && <div className="registration-status-error" role="alert">{error}</div>}

          {result && ["rejected", "approved"].includes(String(result.status).toLowerCase()) ? (
            <section className="registration-status-result" aria-live="polite" aria-label="Request status">
              <p>Your request is {String(result.status).toLowerCase()}.</p>
            </section>
          ) : result && (
            <section className="registration-status-result" aria-live="polite" aria-labelledby="registration-result-title">
              <div className="registration-status-result-heading">
                <div>
                  <span className="registration-step-label">LATEST UPDATE</span>
                  <h3 id="registration-result-title">Request overview</h3>
                </div>
                <span className={`registration-status-pill status status-${result.status?.toLowerCase()}`}>
                  {result.status}
                </span>
              </div>
              <dl className="registration-status-details">
                <div>
                  <dt>Request ID</dt>
                  <dd>{result.requestId}</dd>
                </div>
                <div>
                  <dt>PAN number</dt>
                  <dd>{result.panNumber}</dd>
                </div>
                {result.remarks && (
                  <div className="registration-status-remarks">
                    <dt>Remarks</dt>
                    <dd>{result.remarks}</dd>
                  </div>
                )}
              </dl>
            </section>
          )}

          <footer className="registration-card-footer registration-status-footer">
            Need to submit a request? <Link to="/register">Start a registration</Link>
          </footer>
        </section>
      </div>
    </main>
  );
};

export default RegistrationStatus;

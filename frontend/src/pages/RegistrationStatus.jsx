import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api } from "../api";

export default function RegistrationStatus() {
  const { requestId } = useParams();
  const navigate = useNavigate();
  const [id, setId] = useState(requestId === "lookup" ? "" : requestId || "");
  const [farmer, setFarmer] = useState(null);
  const [error, setError] = useState("");

  async function load(nextId) {
    setError("");
    try {
      const data = await api(`/farmers/registration/${nextId}`);
      setFarmer(data.farmer);
    } catch (e) {
      setFarmer(null);
      setError(e.message);
    }
  }

  useEffect(() => {
    if (requestId && requestId !== "lookup") load(requestId);
  }, [requestId]);

  return (
    <div className="card form-card">
      <div className="kicker">Registration request</div>
      <h2>Track verification</h2>
      <form
        className="split"
        onSubmit={(e) => {
          e.preventDefault();
          navigate(`/status/${id}`);
          load(id);
        }}
      >
        <input value={id} onChange={(e) => setId(e.target.value.toUpperCase())} placeholder="REG-2026-000000" />
        <button className="btn primary">Look up</button>
      </form>
      {error ? <div className="alert error">{error}</div> : null}
      {farmer ? (
        <div style={{ marginTop: 18 }}>
          <p>
            <span className={`badge ${farmer.registrationStatus}`}>{farmer.registrationStatus}</span>
          </p>
          <p>
            <strong>{farmer.name}</strong> · {farmer.email} · {farmer.phone}
          </p>
          <p>
            Request ID <code>{farmer.registrationRequestId}</code>
            {farmer.farmerId ? (
              <>
                {" "}
                · Farmer ID <code>{farmer.farmerId}</code>
              </>
            ) : null}
          </p>
          {farmer.registrationStatus === "pending" ? (
            <div className="alert warn">Admin is verifying PAN, address and bank proof. You will get mail on decision.</div>
          ) : null}
          {farmer.registrationStatus === "rejected" ? (
            <div className="alert error">
              {farmer.rejectionReason || "Needs correction."}{" "}
              <Link to={`/register/${farmer.registrationRequestId}`}>Edit and fill the form again</Link>
            </div>
          ) : null}
          {farmer.registrationStatus === "approved" ? (
            <div className="alert ok">
              Approved. Log in with Farmer ID and the password emailed to you.{" "}
              <Link to="/login">Go to login</Link>
            </div>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}

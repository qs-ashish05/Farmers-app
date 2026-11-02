import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function AdminDesk() {
  const { user } = useAuth();
  const [tab, setTab] = useState("pending");
  const [farmers, setFarmers] = useState([]);
  const [stats, setStats] = useState(null);
  const [reason, setReason] = useState("PAN copy is unclear. Please upload a sharper PDF.");
  const [flash, setFlash] = useState("");
  const [error, setError] = useState("");

  async function load() {
    if (!user || user.role !== "admin") return;
    const [list, analytics] = await Promise.all([
      api(`/admin/farmers?status=${tab}`),
      api("/admin/analytics"),
    ]);
    setFarmers(list.farmers);
    setStats(analytics);
  }

  useEffect(() => {
    load().catch((e) => setError(e.message));
  }, [tab, user]);

  if (!user || user.role !== "admin") {
    return (
      <div className="card form-card">
        <p>Admin only. <Link to="/admin/login">Sign in to the desk</Link></p>
      </div>
    );
  }

  async function approve(id) {
    const data = await api(`/admin/farmers/${id}/approve`, { method: "POST", body: JSON.stringify({}) });
    setFlash(
      data.sandboxCredentials
        ? `Approved ${data.farmer.farmerId}. Sandbox password: ${data.sandboxCredentials.tempPassword}`
        : data.message
    );
    load();
  }

  async function reject(id) {
    await api(`/admin/farmers/${id}/reject`, { method: "POST", body: JSON.stringify({ reason }) });
    setFlash("Rejection email queued. Farmer can edit and resubmit.");
    load();
  }

  return (
    <div>
      <h2>Admin desk</h2>
      {stats ? (
        <div className="stat-row" style={{ marginBottom: 18 }}>
          <div className="stat"><b>{stats.pendingVerifications}</b> pending forms</div>
          <div className="stat"><b>{stats.approvedFarmers}</b> approved farmers</div>
          <div className="stat"><b>{stats.activeListings}</b> live listings</div>
        </div>
      ) : null}
      {flash ? <div className="alert ok">{flash}</div> : null}
      {error ? <div className="alert error">{error}</div> : null}
      <div className="split" style={{ marginBottom: 12 }}>
        {["pending", "rejected", "approved"].map((s) => (
          <button key={s} className={`btn ${tab === s ? "primary" : "ghost"}`} onClick={() => setTab(s)}>
            {s}
          </button>
        ))}
      </div>
      <div className="card">
        <label>Reject reason (used for the email)</label>
        <input value={reason} onChange={(e) => setReason(e.target.value)} />
        <table className="table">
          <thead>
            <tr>
              <th>Request</th>
              <th>Farmer</th>
              <th>PAN / Bank</th>
              <th>Docs</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {farmers.map((f) => (
              <tr key={f.id}>
                <td>
                  <code>{f.registrationRequestId}</code>
                  <div className="hint">{new Date(f.createdAt).toLocaleString("en-IN")}</div>
                </td>
                <td>
                  {f.name}
                  <div className="hint">
                    {f.email} · {f.phone}
                    <br />
                    {f.address?.city}, {f.address?.state} {f.address?.pincode}
                  </div>
                </td>
                <td>
                  {f.panNumber}
                  <div className="hint">
                    {f.bank?.bankName} · {f.bank?.bankCity} · {f.bank?.ifsc}
                  </div>
                </td>
                <td>
                  {f.panDocumentUrl ? (
                    <a href={f.panDocumentUrl} target="_blank" rel="noreferrer">
                      PAN
                    </a>
                  ) : null}
                  <br />
                  {f.bank?.cancelledChequeUrl ? (
                    <a href={f.bank.cancelledChequeUrl} target="_blank" rel="noreferrer">
                      Cheque
                    </a>
                  ) : null}
                </td>
                <td>
                  {tab === "pending" ? (
                    <div className="split">
                      <button className="btn primary" onClick={() => approve(f.id)}>
                        Approve
                      </button>
                      <button className="btn danger" onClick={() => reject(f.id)}>
                        Reject
                      </button>
                    </div>
                  ) : (
                    <span className={`badge ${f.registrationStatus}`}>{f.registrationStatus}</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {!farmers.length ? <p className="hint">No {tab} registrations.</p> : null}
      </div>
    </div>
  );
}

import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { getRequestStatusByPan } from "../services/api";

const RegistrationStatus = () => {
  const navigate = useNavigate();
  const [pan, setPan] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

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
    } catch (err) {
      setError("No registration found for this PAN.");
    }
    setLoading(false);
  };

  return (
    <div className="form-page">
      <h2>Check Registration Status</h2>
      <button onClick={() => navigate("/")} className="btn btn-back">
        &larr; Back to Home
      </button>

      <form onSubmit={handleSearch} style={{ maxWidth: "400px", marginBottom: "20px" }}>
        <div style={{ marginBottom: "12px" }}>
          <label style={{ display: "block", marginBottom: "4px", fontWeight: "bold" }}>PAN Number</label>
          <input
            type="text"
            value={pan}
            onChange={(e) => setPan(e.target.value)}
            style={{
              display: "block",
              width: "100%",
              padding: "8px",
              border: "1px solid #ccc",
              borderRadius: "4px",
              boxSizing: "border-box",
              fontSize: "14px",
            }}
            required
          />
        </div>
        <button type="submit" className="btn btn-primary" disabled={loading}>
          {loading ? "Searching..." : "Check Status"}
        </button>
      </form>

      {error && <div className="error">{error}</div>}

      {result && (
        <div className="result-box">
          <h3>Registration Details</h3>
          <table>
            <tbody>
              <tr>
                <td><strong>Request ID</strong></td>
                <td>{result.requestId}</td>
              </tr>
              <tr>
                <td><strong>PAN Number</strong></td>
                <td>{result.panNumber}</td>
              </tr>
              <tr>
                <td><strong>Status</strong></td>
                <td>
                  <span className={`status status-${result.status?.toLowerCase()}`}>
                    {result.status}
                  </span>
                </td>
              </tr>
              {result.remarks && (
                <tr>
                  <td><strong>Remarks</strong></td>
                  <td>{result.remarks}</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default RegistrationStatus;

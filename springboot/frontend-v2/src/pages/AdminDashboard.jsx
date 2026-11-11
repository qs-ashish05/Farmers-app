import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { getPendingRequests, getAllRequests, getRequestById } from "../services/api";

const AdminDashboard = () => {
  const navigate = useNavigate();
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [searchMode, setSearchMode] = useState("all"); // "all", "pending"

  const fetchRequests = async (mode) => {
    setLoading(true);
    setError("");
    try {
      let data;
      if (mode === "pending") {
        data = await getPendingRequests();
      } else {
        data = await getAllRequests();
      }
      if (Array.isArray(data)) {
        setRequests(data);
      } else {
        setError(data.message || "Failed to fetch requests.");
      }
    } catch (err) {
      if (err.status === 401) {
        localStorage.removeItem("token");
        navigate("/login");
        return;
      }
      setError("Failed to fetch requests.");
    }
    setLoading(false);
  };

  useEffect(() => {
    fetchRequests(searchMode);
  }, [searchMode]);

  const handleSearch = async (e) => {
    e.preventDefault();
    if (!searchQuery.trim()) {
      fetchRequests(searchMode);
      return;
    }
    setLoading(true);
    setError("");
    try {
      // Try as request ID first (numeric)
      const numId = parseInt(searchQuery);
      if (!isNaN(numId)) {
        const data = await getRequestById(numId);
        if (data && data.requesId) {
          setRequests([data]);
        } else {
          setError(data.message || "Request not found.");
        }
      } else {
        // Search by PAN - fetch all and filter
        const all = await getAllRequests();
        if (Array.isArray(all)) {
          const filtered = all.filter(
            (r) => r.panNumber && r.panNumber.toUpperCase() === searchQuery.toUpperCase()
          );
          if (filtered.length > 0) {
            setRequests(filtered);
          } else {
            setError("No request found for this PAN.");
          }
        }
      }
    } catch (err) {
      setError("Request not found.");
    }
    setLoading(false);
  };

  const handleLogout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("userRole");
    navigate("/");
  };

  const filteredRequests = requests;

  return (
    <div className="form-page">
      <div className="admin-header">
        <h2>Admin Dashboard</h2>
        <button onClick={handleLogout} className="btn btn-back">
          Logout
        </button>
      </div>

      <button onClick={() => navigate("/")} className="btn btn-back" style={{ marginBottom: "15px" }}>
        &larr; Back to Home
      </button>

      <div className="admin-controls">
        <form onSubmit={handleSearch} style={{ display: "flex", gap: "8px", marginBottom: "10px" }}>
          <input
            type="text"
            placeholder="Search by Request ID or PAN..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            style={{
              flex: 1,
              padding: "8px",
              border: "1px solid #ccc",
              borderRadius: "4px",
              fontSize: "14px",
            }}
          />
          <button type="submit" className="btn btn-primary" disabled={loading}>
            {loading ? "Searching..." : "Search"}
          </button>
          <button
            type="button"
            className="btn btn-back"
            onClick={() => {
              setSearchQuery("");
              fetchRequests(searchMode);
            }}
          >
            Clear
          </button>
        </form>

        <div style={{ marginBottom: "15px" }}>
          <label style={{ marginRight: "10px", fontWeight: "bold" }}>View:</label>
          <button
            className={`btn ${searchMode === "all" ? "btn-primary" : "btn-back"}`}
            onClick={() => setSearchMode("all")}
          >
            All Requests
          </button>
          <button
            className={`btn ${searchMode === "pending" ? "btn-primary" : "btn-back"}`}
            onClick={() => setSearchMode("pending")}
          >
            Pending Only
          </button>
        </div>
      </div>

      {error && <div className="error">{error}</div>}

      {loading && <p>Loading...</p>}

      {!loading && filteredRequests.length === 0 && !error && <p>No requests found.</p>}

      {!loading && filteredRequests.length > 0 && (
        <table className="requests-table">
          <thead>
            <tr>
              <th>Request ID</th>
              <th>Name</th>
              <th>PAN</th>
              <th>Phone</th>
              <th>Status</th>
              <th>Action</th>
            </tr>
          </thead>
          <tbody>
            {filteredRequests.map((req) => (
              <tr key={req.requesId}>
                <td>{req.requesId}</td>
                <td>
                  {req.firstName} {req.LastName}
                </td>
                <td>{req.panNumber}</td>
                <td>{req.phoneNumber}</td>
                <td>
                  <span className={`status status-${req.verificationStatus?.toLowerCase()}`}>
                    {req.verificationStatus}
                  </span>
                </td>
                <td>
                  <button
                    className="btn btn-primary"
                    onClick={() => navigate(`/admin/request/${req.requesId}`)}
                  >
                    View
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
};

export default AdminDashboard;

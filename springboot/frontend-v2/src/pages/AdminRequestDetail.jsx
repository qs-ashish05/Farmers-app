import { useState, useEffect } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { getRequestById, adminDecision, downloadDocument } from "../services/api";

const AdminRequestDetail = () => {
  const navigate = useNavigate();
  const { id } = useParams();
  const [request, setRequest] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [remarks, setRemarks] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [hasPanDoc, setHasPanDoc] = useState(false);
  const [hasBankDoc, setHasBankDoc] = useState(false);
  const [docLoading, setDocLoading] = useState({ pan: false, bank: false });

  const handleDownload = async (type) => {
    setDocLoading((prev) => ({ ...prev, [type]: true }));
    try {
      const blob = await downloadDocument(id, type);
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `${id}_${type}.pdf`;
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
      document.body.removeChild(a);
    } catch (err) {
      alert("Document not found or could not be downloaded.");
    }
    setDocLoading((prev) => ({ ...prev, [type]: false }));
  };

  useEffect(() => {
    const fetch = async () => {
      setLoading(true);
      setError("");
      try {
        const data = await getRequestById(id);
        if (data && data.requesId) {
          setRequest(data);
          setRemarks(data.remarks || "");
          // Check which documents are available
          setHasPanDoc(!!data.panDocumentId);
          setHasBankDoc(!!data.bankDocumentId);
        } else {
          setError(data.message || "Request not found.");
        }
      } catch (err) {
        setError("Failed to fetch request details.");
      }
      setLoading(false);
    };
    fetch();
  }, [id]);

  const handleDecision = async (status) => {
    setSubmitting(true);
    setError("");
    try {
      const data = await adminDecision(id, status, remarks);
      if (data.success) {
        setRequest((prev) => ({ ...prev, verificationStatus: status, remarks }));
        alert(`Request ${status.toLowerCase()} successfully.`);
        navigate("/admin");
      } else {
        setError(data.message || "Failed to update decision.");
      }
    } catch (err) {
      setError("Failed to update decision.");
    }
    setSubmitting(false);
  };

  if (loading) return <div className="form-page"><p>Loading...</p></div>;
  if (error && !request) return (
    <div className="form-page">
      <button onClick={() => navigate("/admin")} className="btn btn-back">&larr; Back</button>
      <div className="error">{error}</div>
    </div>
  );

  if (!request) return null;

  const isFinal = request.verificationStatus === "APPROVED" || request.verificationStatus === "REJECTED";

  return (
    <div className="form-page">
      <h2>Request Details</h2>
      <button onClick={() => navigate("/admin")} className="btn btn-back">
        &larr; Back to Dashboard
      </button>

      {error && <div className="error">{error}</div>}

      <div className="result-box">
        <table>
          <tbody>
            <tr><td><strong>Request ID</strong></td><td>{request.requesId}</td></tr>
            <tr><td><strong>Role</strong></td><td>{request.role}</td></tr>
            <tr><td><strong>First Name</strong></td><td>{request.firstName}</td></tr>
            <tr><td><strong>Last Name</strong></td><td>{request.LastName}</td></tr>
            <tr><td><strong>PAN Number</strong></td><td>{request.panNumber}</td></tr>
            <tr><td><strong>Address Line 1</strong></td><td>{request.adrcLine1}</td></tr>
            <tr><td><strong>Address Line 2</strong></td><td>{request.adrcLine2 || "-"}</td></tr>
            <tr><td><strong>State</strong></td><td>{request.State}</td></tr>
            <tr><td><strong>City</strong></td><td>{request.City}</td></tr>
            <tr><td><strong>Pincode</strong></td><td>{request.Pincode}</td></tr>
            <tr><td><strong>Phone Number</strong></td><td>{request.phoneNumber}</td></tr>
            <tr><td><strong>Email</strong></td><td>{request.emailId}</td></tr>
            <tr><td><strong>Account Number</strong></td><td>{request.accountNumber}</td></tr>
            <tr><td><strong>IFSC Code</strong></td><td>{request.ifscCode}</td></tr>
            <tr>
              <td><strong>Status</strong></td>
              <td>
                <span className={`status status-${request.verificationStatus?.toLowerCase()}`}>
                  {request.verificationStatus}
                </span>
              </td>
            </tr>
            {request.remarks && (
              <tr><td><strong>Existing Remarks</strong></td><td>{request.remarks}</td></tr>
            )}
          </tbody>
        </table>
      </div>

      {/* Uploaded Documents */}
      {(hasPanDoc || hasBankDoc) && (
        <div className="result-box" style={{ marginTop: "20px" }}>
          <h3 style={{ margin: "0 0 12px 0" }}>Uploaded Documents</h3>
          <div style={{ display: "flex", gap: "15px", flexWrap: "wrap" }}>
            {hasPanDoc && (
              <button
                className="btn btn-secondary"
                onClick={() => handleDownload("PAN")}
                disabled={docLoading.pan}
              >
                {docLoading.pan ? "Downloading..." : "📄 Download PAN Document"}
              </button>
            )}
            {hasBankDoc && (
              <button
                className="btn btn-secondary"
                onClick={() => handleDownload("BANK")}
                disabled={docLoading.bank}
              >
                {docLoading.bank ? "Downloading..." : "📄 Download Bank Document"}
              </button>
            )}
          </div>
        </div>
      )}

      {!isFinal && (
        <div className="decision-section">
          <h3>Admin Decision</h3>
          <div style={{ marginBottom: "12px" }}>
            <label style={{ display: "block", marginBottom: "4px", fontWeight: "bold" }}>Remarks</label>
            <textarea
              value={remarks}
              onChange={(e) => setRemarks(e.target.value)}
              rows={4}
              style={{
                display: "block",
                width: "100%",
                padding: "8px",
                border: "1px solid #ccc",
                borderRadius: "4px",
                boxSizing: "border-box",
                fontSize: "14px",
                fontFamily: "inherit",
              }}
              placeholder="Write your remarks here..."
            />
          </div>
          <div style={{ display: "flex", gap: "10px" }}>
            <button
              className="btn btn-approve"
              onClick={() => handleDecision("APPROVED")}
              disabled={submitting}
            >
              {submitting ? "Processing..." : "Approve"}
            </button>
            <button
              className="btn btn-reject"
              onClick={() => handleDecision("REJECTED")}
              disabled={submitting}
            >
              {submitting ? "Processing..." : "Reject"}
            </button>
          </div>
        </div>
      )}

      {isFinal && (
        <div className="success-box">
          <p>This request has already been <strong>{request.verificationStatus}</strong>.</p>
        </div>
      )}
    </div>
  );
};

export default AdminRequestDetail;

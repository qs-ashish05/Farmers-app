import { useState } from "react";
import { useNavigate, useLocation } from "react-router-dom";
import { verifyOtp } from "../services/api";

const VerifyOtp = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const requestId = location.state?.requestId;
  const phoneNumber = location.state?.phoneNumber;
  const isSignup = location.state?.isSignup;
  const signupUserId = location.state?.userId;
  const temporaryPassword = location.state?.temporaryPassword;

  const [otp, setOtp] = useState("");
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [loading, setLoading] = useState(false);
  const [verifiedRequestId, setVerifiedRequestId] = useState(null);

  if (!requestId) {
    return (
      <div className="form-page">
        <h2>OTP Verification</h2>
        <div className="error">No request found. Please start a new registration.</div>
        <button onClick={() => navigate("/register")} className="btn btn-primary">
          Go to Registration
        </button>
      </div>
    );
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    setSuccess("");
    try {
      const data = await verifyOtp(requestId, otp);
      if (data.success) {
        setSuccess("OTP verified successfully!");
        setVerifiedRequestId(requestId);
      } else {
        setError(data.message || "OTP verification failed.");
      }
    } catch (err) {
      setError("Failed to verify OTP.");
    }
    setLoading(false);
  };

  return (
    <div className="form-page">
      <h2>OTP Verification</h2>
      <button onClick={() => navigate("/")} className="btn btn-back">
        &larr; Back to Home
      </button>

      <p>Enter the OTP sent to your mobile number: <strong>{phoneNumber}</strong></p>

      {error && <div className="error">{error}</div>}
      {success && <div className="success">{success}</div>}

      {!verifiedRequestId ? (
        <form onSubmit={handleSubmit} style={{ maxWidth: "300px" }}>
          <div style={{ marginBottom: "12px" }}>
            <label style={{ display: "block", marginBottom: "4px", fontWeight: "bold" }}>OTP</label>
            <input
              type="text"
              value={otp}
              onChange={(e) => setOtp(e.target.value)}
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
              maxLength={6}
            />
          </div>
          <button type="submit" className="btn btn-primary" disabled={loading}>
            {loading ? "Verifying..." : "Verify"}
          </button>
        </form>
      ) : (
        <div className="success-box">
          <h3>{isSignup ? "User signup submitted" : "Registration Submitted!"}</h3>
          <p>Your Request ID is:</p>
          <p className="request-id">{verifiedRequestId}</p>
          {isSignup ? (
            <>
              <p>Your account must be approved by an administrator before you can log in.</p>
              {signupUserId && <p><strong>Sign-in ID:</strong> {signupUserId}</p>}
              {temporaryPassword && <p><strong>Temporary password:</strong> {temporaryPassword}</p>}
            </>
          ) : (
            <p>Please save this ID to check your registration status later.</p>
          )}
          <button onClick={() => navigate("/")} className="btn btn-primary">
            Go to Home
          </button>
        </div>
      )}
    </div>
  );
};

export default VerifyOtp;

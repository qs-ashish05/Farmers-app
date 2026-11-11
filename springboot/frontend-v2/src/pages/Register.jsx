import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { submitRegistration, getRequestStatusByPan } from "../services/api";

const MAX_FILE_SIZE = 3 * 1024 * 1024; // 3 MB

const Register = () => {
  const navigate = useNavigate();
  const [form, setForm] = useState({
    role: "FARMER",
    firstName: "",
    LastName: "",
    panNumber: "",
    adrcLine1: "",
    adrcLine2: "",
    State: "",
    City: "",
    Pincode: "",
    phoneNumber: "",
    emailId: "",
    accountNumber: "",
    ifscCode: "",
  });
  const [panDocument, setPanDocument] = useState(null);
  const [bankDocument, setBankDocument] = useState(null);
  const [panDocError, setPanDocError] = useState("");
  const [bankDocError, setBankDocError] = useState("");
  const [panError, setPanError] = useState("");
  const [panChecking, setPanChecking] = useState(false);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const handleChange = (e) => {
    setForm({ ...form, [e.target.name]: e.target.value });
  };

  const handlePanBlur = async () => {
    if (!form.panNumber || form.panNumber.length < 5) return;
    setPanChecking(true);
    setPanError("");
    try {
      const data = await getRequestStatusByPan(form.panNumber);
      if (data.requestId) {
        setPanError("PAN already exists in the system.");
      }
    } catch (e) {
      // PAN not found is fine
    }
    setPanChecking(false);
  };

  const validateFile = (file, type) => {
    if (!file) return true;
    if (file.size > MAX_FILE_SIZE) {
      if (type === "PAN") setPanDocError("File size must not exceed 3 MB.");
      else setBankDocError("File size must not exceed 3 MB.");
      return false;
    }
    if (file.type !== "application/pdf") {
      if (type === "PAN") setPanDocError("Only PDF files are allowed.");
      else setBankDocError("Only PDF files are allowed.");
      return false;
    }
    return true;
  };

  const handlePanDocumentChange = (e) => {
    const file = e.target.files[0];
    setPanDocError("");
    if (file && validateFile(file, "PAN")) {
      setPanDocument(file);
    } else if (file) {
      setPanDocument(null);
    }
  };

  const handleBankDocumentChange = (e) => {
    const file = e.target.files[0];
    setBankDocError("");
    if (file && validateFile(file, "BANK")) {
      setBankDocument(file);
    } else if (file) {
      setBankDocument(null);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (panError) {
      setError("Please fix PAN error before submitting.");
      return;
    }
    if (panDocError || bankDocError) {
      setError("Please fix document errors before submitting.");
      return;
    }
    setLoading(true);
    setError("");
    try {
      const formData = new FormData();
      const registrationJson = new Blob([JSON.stringify(form)], { type: "application/json" });
      formData.append("registration", registrationJson);
      if (panDocument) {
        formData.append("panDocument", panDocument);
      }
      if (bankDocument) {
        formData.append("bankDocument", bankDocument);
      }
      const data = await submitRegistration(formData);
      if (data.requestId) {
        navigate("/verify-otp", { state: { requestId: data.requestId, phoneNumber: form.phoneNumber } });
      } else {
        setError(data.message || "Registration failed.");
      }
    } catch (err) {
      setError("Failed to submit registration.");
    }
    setLoading(false);
  };

  const inputStyle = {
    display: "block",
    width: "100%",
    padding: "8px",
    marginBottom: "2px",
    border: "1px solid #ccc",
    borderRadius: "4px",
    boxSizing: "border-box",
    fontSize: "14px",
  };

  const labelStyle = {
    display: "block",
    marginBottom: "4px",
    fontWeight: "bold",
    fontSize: "14px",
  };

  const fieldGroup = {
    marginBottom: "12px",
  };

  return (
    <div className="form-page">
      <h2>New Registration</h2>
      <button onClick={() => navigate("/")} className="btn btn-back">
        &larr; Back
      </button>

      {error && <div className="error">{error}</div>}

      <form onSubmit={handleSubmit} encType="multipart/form-data">
        <div style={fieldGroup}>
          <label style={labelStyle}>Role</label>
          <select name="role" value={form.role} onChange={handleChange} style={inputStyle}>
            <option value="FARMER">FARMER</option>
            <option value="USER">USER</option>
            <option value="DELIVERY">DELIVERY</option>
          </select>
        </div>

        <div style={fieldGroup}>
          <label style={labelStyle}>First Name</label>
          <input type="text" name="firstName" value={form.firstName} onChange={handleChange} style={inputStyle} required />
        </div>

        <div style={fieldGroup}>
          <label style={labelStyle}>Last Name</label>
          <input type="text" name="LastName" value={form.LastName} onChange={handleChange} style={inputStyle} required />
        </div>

        <div style={fieldGroup}>
          <label style={labelStyle}>PAN Number</label>
          <input
            type="text"
            name="panNumber"
            value={form.panNumber}
            onChange={handleChange}
            onBlur={handlePanBlur}
            style={{ ...inputStyle, borderColor: panError ? "red" : "#ccc" }}
            required
          />
          {panChecking && <span className="hint">Checking PAN...</span>}
          {panError && <div className="error">{panError}</div>}
        </div>

        <div style={fieldGroup}>
          <label style={labelStyle}>PAN Document (PDF, max 3 MB)</label>
          <input
            type="file"
            accept="application/pdf"
            onChange={handlePanDocumentChange}
            style={{ ...inputStyle, padding: "6px" }}
          />
          {panDocument && <span className="hint">Selected: {panDocument.name}</span>}
          {panDocError && <div className="error">{panDocError}</div>}
        </div>

        <fieldset style={{ border: "1px solid #ccc", borderRadius: "4px", padding: "10px", marginBottom: "12px" }}>
          <legend style={{ fontWeight: "bold", padding: "0 5px" }}>Address</legend>

          <div style={fieldGroup}>
            <label style={labelStyle}>Address Line 1</label>
            <input type="text" name="adrcLine1" value={form.adrcLine1} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>Address Line 2</label>
            <input type="text" name="adrcLine2" value={form.adrcLine2} onChange={handleChange} style={inputStyle} />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>State</label>
            <input type="text" name="State" value={form.State} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>City</label>
            <input type="text" name="City" value={form.City} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>Pincode</label>
            <input type="text" name="Pincode" value={form.Pincode} onChange={handleChange} style={inputStyle} required />
          </div>
        </fieldset>

        <fieldset style={{ border: "1px solid #ccc", borderRadius: "4px", padding: "10px", marginBottom: "12px" }}>
          <legend style={{ fontWeight: "bold", padding: "0 5px" }}>Contact</legend>

          <div style={fieldGroup}>
            <label style={labelStyle}>Phone Number</label>
            <input type="text" name="phoneNumber" value={form.phoneNumber} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>Email</label>
            <input type="email" name="emailId" value={form.emailId} onChange={handleChange} style={inputStyle} required />
          </div>
        </fieldset>

        <fieldset style={{ border: "1px solid #ccc", borderRadius: "4px", padding: "10px", marginBottom: "12px" }}>
          <legend style={{ fontWeight: "bold", padding: "0 5px" }}>Bank Details</legend>

          <div style={fieldGroup}>
            <label style={labelStyle}>Account Number</label>
            <input type="text" name="accountNumber" value={form.accountNumber} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>IFSC Code</label>
            <input type="text" name="ifscCode" value={form.ifscCode} onChange={handleChange} style={inputStyle} required />
          </div>

          <div style={fieldGroup}>
            <label style={labelStyle}>Bank Document (PDF, max 3 MB)</label>
            <input
              type="file"
              accept="application/pdf"
              onChange={handleBankDocumentChange}
              style={{ ...inputStyle, padding: "6px" }}
            />
            {bankDocument && <span className="hint">Selected: {bankDocument.name}</span>}
            {bankDocError && <div className="error">{bankDocError}</div>}
          </div>
        </fieldset>

        <button type="submit" className="btn btn-primary" disabled={loading || panError || panDocError || bankDocError}>
          {loading ? "Submitting..." : "Submit"}
        </button>
      </form>
    </div>
  );
};

export default Register;

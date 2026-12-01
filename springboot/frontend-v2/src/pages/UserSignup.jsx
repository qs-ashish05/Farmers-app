import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { submitRegistration } from "../services/api";

const UserSignup = () => {
  const navigate = useNavigate();
  const [form, setForm] = useState({
    fullName: "",
    emailId: "",
    phoneNumber: "",
    adrcLine1: "",
    adrcLine2: "",
    city: "",
    state: "",
    pincode: "",
  });
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  const handleChange = (event) => {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setLoading(true);

    try {
      const formData = new FormData();
      formData.append("registration", new Blob([
        JSON.stringify({ ...form, role: "USER" }),
      ], { type: "application/json" }));
      const data = await submitRegistration(formData);

      if (!data.requestId) {
        setError(data.message || "Could not submit signup. Please check your details and try again.");
        return;
      }

      navigate("/verify-otp", {
        state: {
          requestId: data.requestId,
          phoneNumber: form.phoneNumber,
          isSignup: true,
          userId: data.userId || form.emailId.trim(),
          temporaryPassword: data.temporaryPassword,
        },
      });
    } catch {
      setError("Could not connect to the signup service. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="form-page user-signup-page">
      <h2>Create a user account</h2>
      <button onClick={() => navigate("/")} className="btn btn-back" type="button">
        &larr; Back to Home
      </button>
      <p className="user-signup-note">
        Verify your phone number to submit your signup request. An administrator must approve it before you can log in.
      </p>

      {error && <div className="error" role="alert">{error}</div>}

      <form className="user-signup-form" onSubmit={handleSubmit}>
        <label className="user-signup-field">
          Full name
          <input name="fullName" value={form.fullName} onChange={handleChange} autoComplete="name" maxLength={120} required />
        </label>
        <label className="user-signup-field">
          Email address
          <input type="email" name="emailId" value={form.emailId} onChange={handleChange} autoComplete="email" maxLength={254} required />
        </label>
        <label className="user-signup-field">
          Mobile number
          <input type="tel" name="phoneNumber" value={form.phoneNumber} onChange={handleChange} autoComplete="tel" placeholder="Include country code, e.g. +15551234567" required />
          <small className="hint">An OTP will be sent to this number.</small>
        </label>
        <label className="user-signup-field user-signup-wide">
          Address line 1
          <input name="adrcLine1" value={form.adrcLine1} onChange={handleChange} autoComplete="address-line1" maxLength={200} required />
        </label>
        <label className="user-signup-field user-signup-wide">
          Address line 2 <span className="hint">(optional)</span>
          <input name="adrcLine2" value={form.adrcLine2} onChange={handleChange} autoComplete="address-line2" maxLength={200} />
        </label>
        <label className="user-signup-field">
          City
          <input name="city" value={form.city} onChange={handleChange} autoComplete="address-level2" maxLength={100} required />
        </label>
        <label className="user-signup-field">
          State
          <input name="state" value={form.state} onChange={handleChange} autoComplete="address-level1" maxLength={100} required />
        </label>
        <label className="user-signup-field">
          Pincode
          <input name="pincode" value={form.pincode} onChange={handleChange} autoComplete="postal-code" maxLength={20} required />
        </label>
        <div className="user-signup-actions">
          <button type="submit" className="btn btn-primary" disabled={loading}>
            {loading ? "Submitting..." : "Sign up"}
          </button>
          <span>Already registered? <Link to="/login">Log in</Link></span>
        </div>
      </form>
    </div>
  );
};

export default UserSignup;
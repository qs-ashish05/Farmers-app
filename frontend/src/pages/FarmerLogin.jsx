import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function FarmerLogin() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [farmerId, setFarmerId] = useState("");
  const [password, setPassword] = useState("");
  const [captcha, setCaptcha] = useState("");
  const [captchaId, setCaptchaId] = useState("");
  const [image, setImage] = useState("");
  const [error, setError] = useState("");

  async function loadCaptcha() {
    const data = await api("/captcha");
    setCaptchaId(data.captchaId);
    setImage(data.image);
    setCaptcha("");
  }

  useEffect(() => {
    loadCaptcha();
  }, []);

  async function onSubmit(e) {
    e.preventDefault();
    setError("");
    try {
      const data = await api("/auth/farmer/login", {
        method: "POST",
        body: JSON.stringify({ farmerId, password, captchaId, captcha }),
      });
      login(data.token, data.user);
      navigate("/farmer");
    } catch (err) {
      setError(err.message);
      loadCaptcha();
    }
  }

  return (
    <div className="card form-card" style={{ maxWidth: 480 }}>
      <div className="kicker">Farmer login</div>
      <h2>Enter the mandi</h2>
      {error ? <div className="alert error">{error}</div> : null}
      <form onSubmit={onSubmit} className="form-grid" style={{ gridTemplateColumns: "1fr" }}>
        <div>
          <label>Farmer ID</label>
          <input value={farmerId} onChange={(e) => setFarmerId(e.target.value.toUpperCase())} placeholder="FRM-MH-000000" required />
        </div>
        <div>
          <label>Password</label>
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </div>
        <div>
          <label>Captcha</label>
          <div className="captcha-row">
            <div dangerouslySetInnerHTML={{ __html: image }} />
            <button type="button" className="btn ghost" onClick={loadCaptcha}>
              Refresh
            </button>
          </div>
          <input value={captcha} onChange={(e) => setCaptcha(e.target.value)} required />
        </div>
        <button className="btn primary">Log in</button>
      </form>
      <p className="hint">
        Waiting on admin? <Link to="/status/lookup">Track your registration ID</Link>
      </p>
    </div>
  );
}

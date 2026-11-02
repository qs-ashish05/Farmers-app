import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api";
import { useAuth } from "../auth.jsx";

export default function AdminLogin() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState("admin@kisanhaat.in");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  async function onSubmit(e) {
    e.preventDefault();
    try {
      const data = await api("/auth/login", {
        method: "POST",
        body: JSON.stringify({ email, password }),
      });
      if (data.user.role !== "admin") {
        setError("This login is for the verification desk only");
        return;
      }
      login(data.token, data.user);
      navigate("/admin");
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="card form-card" style={{ maxWidth: 460 }}>
      <div className="kicker">Admin</div>
      <h2>Verification desk</h2>
      {error ? <div className="alert error">{error}</div> : null}
      <form onSubmit={onSubmit} className="form-grid" style={{ gridTemplateColumns: "1fr" }}>
        <div>
          <label>Email</label>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div>
          <label>Password</label>
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </div>
        <button className="btn primary">Enter desk</button>
      </form>
    </div>
  );
}

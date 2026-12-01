import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { login } from "../services/api";

const Login = () => {
  const navigate = useNavigate();
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [usernameError, setUsernameError] = useState("");
  const [passwordError, setPasswordError] = useState("");

  const validateFields = () => {
    let valid = true;
    setUsernameError("");
    setPasswordError("");

    const trimmedUsername = username.trim();
    if (!trimmedUsername) {
      setUsernameError("Username is required.");
      valid = false;
    }

    if (!password) {
      setPasswordError("Password is required.");
      valid = false;
    } else if (password.length < 3) {
      setPasswordError("Password must be at least 3 characters.");
      valid = false;
    }

    return valid;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!validateFields()) return;

    setLoading(true);
    setError("");
    try {
      const data = await login(username.trim(), password);
      if (data.success) {
        localStorage.setItem("token", data.token);
        localStorage.setItem("userRole", data.role || "");
        localStorage.setItem("userId", data.userId || username.trim());
        if (data.role === "ADMIN") {
          navigate("/admin");
        } else {
          navigate("/dashboard");
        }
      } else {
        setError(data.message || "Login failed.");
      }
    } catch (err) {
      setError("Login failed. Please check your credentials and try again.");
    }
    setLoading(false);
  };

  return (
    <div className="form-page">
      <h2>Login</h2>
      <button onClick={() => navigate("/")} className="btn btn-back">
        &larr; Back to Home
      </button>

      <form onSubmit={handleSubmit} style={{ maxWidth: "350px" }}>
        {error && <div className="error">{error}</div>}

        <div style={{ marginBottom: "12px" }}>
          <label style={{ display: "block", marginBottom: "4px", fontWeight: "bold" }}>Username</label>
          <input
            type="text"
            value={username}
            onChange={(e) => { setUsername(e.target.value); setUsernameError(""); }}
            style={{
              display: "block",
              width: "100%",
              padding: "8px",
              border: usernameError ? "1px solid #e74c3c" : "1px solid #ccc",
              borderRadius: "4px",
              boxSizing: "border-box",
              fontSize: "14px",
            }}
            required
          />
          {usernameError && <span style={{ color: "#e74c3c", fontSize: "12px" }}>{usernameError}</span>}
        </div>

        <div style={{ marginBottom: "12px" }}>
          <label style={{ display: "block", marginBottom: "4px", fontWeight: "bold" }}>Password</label>
          <input
            type="password"
            value={password}
            onChange={(e) => { setPassword(e.target.value); setPasswordError(""); }}
            style={{
              display: "block",
              width: "100%",
              padding: "8px",
              border: passwordError ? "1px solid #e74c3c" : "1px solid #ccc",
              borderRadius: "4px",
              boxSizing: "border-box",
              fontSize: "14px",
            }}
            required
          />
          {passwordError && <span style={{ color: "#e74c3c", fontSize: "12px" }}>{passwordError}</span>}
        </div>

        <button type="submit" className="btn btn-secondary" disabled={loading}>
          {loading ? "Logging in..." : "Login"}
        </button>
      </form>
      <p className="login-signup-link">
        New user? <Link to="/signup">Create an account</Link>
      </p>
    </div>
  );
};

export default Login;

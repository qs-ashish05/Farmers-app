import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { login } from "../services/api";

const Login = ({ isHome = false }) => {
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
        } else if (data.role === "USER") {
          navigate("/shop");
        } else {
          navigate("/dashboard");
        }
      } else {
        setError(data.message || "Login failed.");
      }
    } catch {
      setError("Login failed. Please check your credentials and try again.");
    }
    setLoading(false);
  };

  const loginForm = (
    <form className="login-form" onSubmit={handleSubmit}>
      {error && <div className="error">{error}</div>}

      <div className="login-field">
        <label htmlFor="login-username">Username</label>
        <input
          id="login-username"
          name="username"
          type="text"
          autoComplete="username"
          value={username}
          onChange={(e) => { setUsername(e.target.value); setUsernameError(""); }}
          aria-invalid={Boolean(usernameError)}
          aria-describedby={usernameError ? "login-username-error" : undefined}
          required
        />
        {usernameError && <span id="login-username-error" className="login-field-error">{usernameError}</span>}
      </div>

      <div className="login-field">
        <label htmlFor="login-password">Password</label>
        <input
          id="login-password"
          name="password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => { setPassword(e.target.value); setPasswordError(""); }}
          aria-invalid={Boolean(passwordError)}
          aria-describedby={passwordError ? "login-password-error" : undefined}
          required
        />
        {passwordError && <span id="login-password-error" className="login-field-error">{passwordError}</span>}
      </div>

      <button type="submit" className="btn btn-secondary login-submit" disabled={loading}>
        {loading ? "Logging in..." : "Login"}
        <span aria-hidden="true">&rarr;</span>
      </button>
    </form>
  );

  if (isHome) {
    return (
      <main className="home-shell">
        <section className="home-intro" aria-labelledby="home-title">
          <svg className="home-map-animation" viewBox="0 0 600 460" aria-hidden="true" focusable="false">
            <path className="map-contour" d="M74 46c72 29 142 30 205 4s132-18 205 15M28 105c76 37 143 37 212 8s139-19 218 16M50 170c69 37 132 38 203 9s141-20 216 15M92 235c58 31 110 31 170 6s118-17 183 12M130 300c44 23 85 23 132 4s93-13 144 9" />
            <path className="map-route-base" d="M102 354c66-95 112-124 169-95s71 37 116-1 48-86 111-113" />
            <path className="map-route-flow" d="M102 354c66-95 112-124 169-95s71 37 116-1 48-86 111-113" />
            <g className="map-location map-farm" transform="translate(102 354)">
              <circle className="map-location-pulse" r="18" />
              <circle className="map-location-ring" r="9" />
              <circle className="map-location-dot" r="3.5" />
              <text x="-8" y="29">FARM</text>
            </g>
            <g className="map-location map-buyer" transform="translate(498 145)">
              <circle className="map-location-pulse" r="18" />
              <circle className="map-location-ring" r="9" />
              <circle className="map-location-dot" r="3.5" />
              <text x="-14" y="29">BUYER</text>
            </g>
            <circle className="map-traveler" r="4">
              <animateMotion dur="2.8s" repeatCount="indefinite" path="M102 354c66-95 112-124 169-95s71 37 116-1 48-86 111-113" />
            </circle>
          </svg>

          <div className="home-brand">
            <span className="home-brand-mark" aria-hidden="true">
              <svg viewBox="0 0 32 32" focusable="false">
                <path d="M16 26V15m0 5c-5 0-8-3-8-8 5 0 8 3 8 8Zm0-4c0-5 3-8 8-8 0 5-3 8-8 8Z" />
              </svg>
            </span>
            <span>HarvestLink</span>
          </div>

          <div className="home-intro-copy">
            <p className="home-eyebrow">A marketplace for local harvests</p>
            <h1 id="home-title">Where every harvest finds its market.</h1>
            <p className="home-description">
              Bring what you grow to buyers looking for it, and move fresh produce from your fields to their tables.
            </p>
            <div className="home-community-tags" aria-label="Marketplace highlights">
              <span>Fresh produce</span>
              <span>Local buyers</span>
              <span>Farm to table</span>
            </div>
          </div>

          <div className="home-illustration" aria-hidden="true">
            <div className="illustration-glow" />
            <svg className="farm-illustration" viewBox="0 0 600 390" focusable="false">
              <circle className="illustration-sun" cx="462" cy="82" r="34" />
              <path className="illustration-hill illustration-hill-back" d="M0 226c97-62 180-58 275-7 87 47 195 39 325-27v198H0Z" />
              <path className="illustration-hill illustration-hill-front" d="M0 278c111-51 206-42 306 12s197 35 294-5v105H0Z" />
              <path className="illustration-field" d="M77 390c37-49 90-82 155-99m-87 99c30-43 72-76 126-98m-33 98c23-40 54-71 91-93m0 93c-7-35-19-65-37-91m92 91c-18-43-42-76-71-102m148 102c-30-51-72-87-125-112" />
              <path className="illustration-stem" d="M303 305c4-48 5-91 1-139" />
              <path className="illustration-leaf" d="M303 218c-44-1-67-26-66-66 42 1 66 25 66 66Z" />
              <path className="illustration-leaf" d="M305 188c4-42 30-63 69-58-4 40-28 61-69 58Z" />
              <path className="illustration-leaf illustration-leaf-small" d="M304 250c-31-1-48-19-47-48 30 1 47 18 47 48Z" />
              <path className="illustration-leaf illustration-leaf-small" d="M306 232c4-30 22-46 51-42-3 29-21 45-51 42Z" />
              <path className="illustration-ground" d="M221 308c53 12 111 12 165 0" />
            </svg>
            <div className="illustration-note illustration-note-top">
              <span className="note-icon" aria-hidden="true">✦</span>
              <span><strong>Fresh from the farm</strong><small>Ready for market</small></span>
            </div>
            <div className="illustration-note illustration-note-bottom">
              <span className="note-status-dot" />
              <span><strong>Harvest meets demand</strong><small>Find your next buyer</small></span>
            </div>
          </div>

          <p className="home-footer-note">A clearer path from your fields to the market.</p>
        </section>

        <section className="home-login-panel" aria-labelledby="login-title">
          <div className="home-login-card">
            <p className="home-login-eyebrow">WELCOME BACK</p>
            <h2 id="login-title">Sign in to your account</h2>
            <p className="home-login-description">Enter your details to continue to your space.</p>
            {loginForm}
            <div className="home-register-links">
              <p>New to HarvestLink? <Link to="/register">Start registration</Link></p>
              <p>Looking to create an account? <Link to="/signup">Sign up</Link></p>
            </div>
            <Link to="/registration-status" className="home-status-link">
              <span className="status-link-icon" aria-hidden="true">✓</span>
              Check registration status
              <span className="status-link-arrow" aria-hidden="true">&rarr;</span>
            </Link>
          </div>
          <p className="home-secure-note"><span aria-hidden="true">●</span> Your information is kept secure</p>
        </section>
      </main>
    );
  }

  return (
    <div className="form-page">
      <h2>Login</h2>
      <button onClick={() => navigate("/")} className="btn btn-back">
        &larr; Back to Home
      </button>
      {loginForm}
      <p className="login-signup-link">
        New user? <Link to="/signup">Create an account</Link>
      </p>
    </div>
  );
};

export default Login;

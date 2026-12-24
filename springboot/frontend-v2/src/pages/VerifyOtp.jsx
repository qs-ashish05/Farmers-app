import { useEffect, useRef, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { regenerateFarmerOtp, verifyOtp } from "../services/api";

export const OtpVerificationPanel = ({ requestId, emailId, isSignup, isFarmer = !isSignup, userId, temporaryPassword, submissionDetails }) => {
  const navigate = useNavigate();
  const inputRefs = useRef([]);
  const [digits, setDigits] = useState(["", "", "", ""]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(false);
  const [regenerating, setRegenerating] = useState(false);
  const [secondsRemaining, setSecondsRemaining] = useState(60);
  const [verifiedRequestId, setVerifiedRequestId] = useState(null);

  const otp = digits.join("");

  useEffect(() => {
    if (verifiedRequestId || secondsRemaining <= 0) return undefined;
    const timer = window.setTimeout(() => {
      setSecondsRemaining((remaining) => Math.max(remaining - 1, 0));
    }, 1000);
    return () => window.clearTimeout(timer);
  }, [secondsRemaining, verifiedRequestId]);

  const updateDigitsFromValue = (index, value) => {
    const enteredDigits = value.replace(/\D/g, "").slice(0, 4 - index);
    if (!enteredDigits) {
      setDigits((current) => current.map((digit, digitIndex) => digitIndex === index ? "" : digit));
      setError("");
      return;
    }

    const nextDigits = [...digits];
    enteredDigits.split("").forEach((digit, offset) => {
      nextDigits[index + offset] = digit;
    });
    setDigits(nextDigits);
    setError("");
    inputRefs.current[Math.min(index + enteredDigits.length, 3)]?.focus();
  };

  const handlePaste = (event) => {
    event.preventDefault();
    const pastedDigits = event.clipboardData.getData("text").replace(/\D/g, "").slice(0, 4);
    if (!pastedDigits) return;
    setDigits([...pastedDigits, ...Array(4 - pastedDigits.length).fill("")]);
    setError("");
    inputRefs.current[Math.min(pastedDigits.length - 1, 3)]?.focus();
  };

  const handleKeyDown = (event, index) => {
    if (event.key === "Backspace" && !digits[index] && index > 0) {
      inputRefs.current[index - 1]?.focus();
    } else if (event.key === "ArrowLeft" && index > 0) {
      inputRefs.current[index - 1]?.focus();
    } else if (event.key === "ArrowRight" && index < 3) {
      inputRefs.current[index + 1]?.focus();
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    setNotice("");
    try {
      const data = await verifyOtp(requestId, otp);
      if (data.success) {
        setVerifiedRequestId(requestId);
      } else {
        setError(data.message || "OTP verification failed.");
      }
    } catch {
      setError("Failed to verify OTP.");
    } finally {
      setLoading(false);
    }
  };

  const handleRegenerate = async () => {
    if (!isFarmer || secondsRemaining > 0 || regenerating) return;
    setRegenerating(true);
    setError("");
    setNotice("");
    try {
      const data = await regenerateFarmerOtp(requestId);
      setDigits(["", "", "", ""]);
      setSecondsRemaining(60);
      setNotice(data.message || "A new OTP was generated. It expires in 1 minute.");
      inputRefs.current[0]?.focus();
    } catch (requestError) {
      setError(requestError.message || "Could not regenerate the OTP.");
    } finally {
      setRegenerating(false);
    }
  };

  return (
    <section className="registration-card registration-otp-card" aria-labelledby="otp-title">
      <header className="registration-card-header">
        <div>
          <span className="registration-step-label">{verifiedRequestId ? "STEP 2 COMPLETE · EMAIL CONFIRMED" : "GET STARTED · STEP 2 OF 2"}</span>
          <h2 id="otp-title">{verifiedRequestId ? "You’re officially on your way!" : "Verify your email"}</h2>
          <p>{verifiedRequestId ? "Your details are safely with us. Here’s a little recap of what happens next." : "One quick check, then your AMKURA registration is on its way."}</p>
        </div>
        <span className="registration-secure-badge"><span aria-hidden="true">●</span> {verifiedRequestId ? "Request received" : "Secure check"}</span>
      </header>

      {!verifiedRequestId ? (
        <>
          <div className="otp-delivery-note" role="status">
            <span aria-hidden="true">✉</span>
            <p>We sent a 4-digit code to <strong>{emailId || "your email address"}</strong>. Check your inbox and spam folder.</p>
          </div>

          <form className="otp-verification-form" onSubmit={handleSubmit}>
            <p className="otp-code-label" id="otp-code-label">Your verification code</p>
            <div className="otp-code-inputs" role="group" aria-labelledby="otp-code-label">
              {digits.map((digit, index) => (
                <input
                  key={index}
                  ref={(element) => { inputRefs.current[index] = element; }}
                  type="text"
                  inputMode="numeric"
                  pattern="[0-9]*"
                  autoComplete={index === 0 ? "one-time-code" : "off"}
                  aria-label={`Digit ${index + 1} of 4`}
                  aria-invalid={Boolean(error)}
                  value={digit}
                  maxLength={4}
                  onChange={(event) => updateDigitsFromValue(index, event.target.value)}
                  onKeyDown={(event) => handleKeyDown(event, index)}
                  onPaste={handlePaste}
                  disabled={loading || regenerating}
                />
              ))}
            </div>
            <p className="otp-code-hint">Enter the four digits from the email. You can paste the whole code into any box.</p>
            {error && <div className="registration-error otp-error" role="alert">{error}</div>}
            {notice && <p className="otp-code-hint" role="status">{notice}</p>}
            <button type="submit" className="registration-submit otp-verification-submit" disabled={loading || regenerating || otp.length !== 4}>
              {loading ? "Checking code…" : "Verify email & finish"}
              {!loading && <span aria-hidden="true">&rarr;</span>}
            </button>
          </form>
          {isFarmer && (
            <div className="otp-regenerate" aria-live="polite">
              {secondsRemaining > 0 ? (
                <p className="otp-code-hint">You can regenerate the OTP in {secondsRemaining} second{secondsRemaining === 1 ? "" : "s"}.</p>
              ) : (
                <button type="button" className="registration-submit otp-regenerate-button" onClick={handleRegenerate} disabled={regenerating || loading}>
                  {regenerating ? "Sending new OTP…" : "Regenerate OTP"}
                </button>
              )}
            </div>
          )}
          <p className="otp-security-note"><span aria-hidden="true">✦</span> Your code is private and can only be used once.</p>
        </>
      ) : (
        <div className="otp-success" role="status">
          <div className="otp-success-hero">
            <span className="otp-success-sparkle otp-success-sparkle-one" aria-hidden="true">✦</span>
            <span className="otp-success-sparkle otp-success-sparkle-two" aria-hidden="true">✧</span>
            <span className="otp-success-mark" aria-hidden="true">✓</span>
            <div className="otp-success-message">
              <span className="registration-step-label">EMAIL VERIFIED · REQUEST RECEIVED</span>
              <h3>{isSignup ? "Welcome to AMKURA!" : "Your next market starts here."}</h3>
              <p>{isSignup ? "Your buyer profile is in review. Once approved, you’ll be ready to explore fresh harvests." : "Your farmer application is ready for review. We’re one step closer to bringing your harvest to its next buyer."}</p>
            </div>
          </div>

          <div className="otp-request-id">
            <div>
              <span>YOUR REQUEST REFERENCE</span>
              <p>Keep this handy to follow your application.</p>
            </div>
            <strong>{verifiedRequestId}</strong>
          </div>

          <section className="otp-submission-summary" aria-labelledby="otp-summary-title">
            <div className="otp-summary-heading">
              <div>
                <span className="registration-step-label">SUBMISSION SNAPSHOT</span>
                <h4 id="otp-summary-title">Your details</h4>
              </div>
              <span className="otp-role-chip">{submissionDetails?.role || (isSignup ? "Buyer" : "Farmer")}</span>
            </div>
            <dl className="otp-submission-details">
              <div>
                <dt>Applicant</dt>
                <dd>{submissionDetails?.name || "—"}</dd>
              </div>
              <div>
                <dt>Email</dt>
                <dd>{emailId || submissionDetails?.email || "—"}</dd>
              </div>
              {submissionDetails?.phone && (
                <div>
                  <dt>Phone</dt>
                  <dd>{submissionDetails.phone}</dd>
                </div>
              )}
              {submissionDetails?.location && (
                <div>
                  <dt>Location</dt>
                  <dd>{submissionDetails.location}</dd>
                </div>
              )}
            </dl>
          </section>

          {isSignup && (userId || temporaryPassword) && (
            <section className="otp-account-access" aria-label="Buyer account details">
              <span className="registration-step-label">ACCOUNT DETAILS</span>
              <dl>
                {userId && <div><dt>Sign-in ID</dt><dd>{userId}</dd></div>}
                {temporaryPassword && <div><dt>Temporary password</dt><dd>{temporaryPassword}</dd></div>}
              </dl>
              <p>Keep these sign-in details somewhere private. Your account can be used after approval.</p>
            </section>
          )}

          <div className="otp-next-step">
            <span aria-hidden="true">↗</span>
            <p><strong>What happens next</strong>{isSignup ? "Your buyer profile will be available after administrator approval." : "The team will review your farmer application. Keep your request reference nearby for updates."}</p>
          </div>

          <button type="button" className="registration-submit otp-verification-submit" onClick={() => navigate("/")}>
            Go to AMKURA <span aria-hidden="true">&rarr;</span>
          </button>
        </div>
      )}
    </section>
  );
};

const VerifyOtp = () => {
  const location = useLocation();
  const otpDetails = location.state;

  return (
    <main className="registration-page">
      <header className="registration-topbar">
        <Link to="/" className="registration-brand" aria-label="AMKURA home">
          <img className="amkura-brand-logo" src="/Icon.jpeg" alt="" />
          <span>AMKURA</span>
        </Link>
        <Link to="/register" className="registration-back">&larr; Back to registration</Link>
      </header>

      <div className="registration-layout registration-otp-layout">
        <aside className="registration-intro">
          <span className="registration-eyebrow">ONE LAST STEP</span>
          <h1>Almost ready to meet your next market.</h1>
          <p>Confirm your email and we’ll take it from here. Your registration details stay connected to this request.</p>
          <div className="registration-points">
            <div><span>01</span><p><strong>Check your inbox</strong><small>Your four-digit code was sent by email.</small></p></div>
            <div><span>02</span><p><strong>Enter your code</strong><small>One digit in each of the four boxes.</small></p></div>
            <div><span>03</span><p><strong>Keep your request ID</strong><small>Use it to follow your application.</small></p></div>
          </div>
          <div className="registration-orbit registration-orbit-one" aria-hidden="true" />
          <div className="registration-orbit registration-orbit-two" aria-hidden="true" />
        </aside>

        {otpDetails?.requestId ? (
          <OtpVerificationPanel {...otpDetails} />
        ) : (
          <section className="registration-card registration-otp-card" aria-labelledby="otp-missing-title">
            <span className="registration-step-label">VERIFICATION UNAVAILABLE</span>
            <h2 id="otp-missing-title">Start with a registration request</h2>
            <p className="otp-missing-copy">There isn’t an active email verification request in this session. Begin registration to receive a new code.</p>
            <Link to="/register" className="registration-submit otp-restart-link">Go to registration <span aria-hidden="true">&rarr;</span></Link>
          </section>
        )}
      </div>
    </main>
  );
};

export default VerifyOtp;

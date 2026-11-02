import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api } from "../api";

const empty = {
  panNumber: "",
  name: "",
  line1: "",
  line2: "",
  state: "",
  city: "",
  pincode: "",
  postOffice: "",
  district: "",
  phone: "",
  email: "",
  accountNumber: "",
  ifsc: "",
  bankName: "",
  bankCity: "",
  branch: "",
  bankState: "",
};

export default function FarmerRegister() {
  const { requestId } = useParams();
  const navigate = useNavigate();
  const [form, setForm] = useState(empty);
  const [states, setStates] = useState([]);
  const [cities, setCities] = useState([]);
  const [offices, setOffices] = useState([]);
  const [pincodes, setPincodes] = useState([]);
  const [panFile, setPanFile] = useState(null);
  const [chequeFile, setChequeFile] = useState(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [otpSent, setOtpSent] = useState("");
  const [otp, setOtp] = useState("");
  const [emailVerified, setEmailVerified] = useState(false);

  function patch(partial) {
    setForm((prev) => ({ ...prev, ...partial }));
  }

  useEffect(() => {
    api("/locations/states").then((d) => setStates(d.states));
  }, []);

  useEffect(() => {
    if (!requestId) return;
    api(`/farmers/registration/${requestId}`).then((d) => {
      const f = d.farmer;
      setForm({
        panNumber: f.panNumber || "",
        name: f.name || "",
        line1: f.address?.line1 || "",
        line2: f.address?.line2 || "",
        state: f.address?.state || "",
        city: f.address?.city || "",
        pincode: f.address?.pincode || "",
        postOffice: f.address?.postOffice || "",
        district: f.address?.district || "",
        phone: f.phone || "",
        email: f.email || "",
        accountNumber: "",
        ifsc: f.bank?.ifsc || "",
        bankName: f.bank?.bankName || "",
        bankCity: f.bank?.bankCity || "",
        branch: f.bank?.branch || "",
        bankState: "",
      });
    }).catch((e) => setError(e.message));
  }, [requestId]);

  useEffect(() => {
    if (!form.state) {
      setCities([]);
      return;
    }
    api(`/locations/cities?state=${encodeURIComponent(form.state)}`).then((d) => setCities(d.cities));
  }, [form.state]);

  useEffect(() => {
    if (!form.state || !form.city) {
      setPincodes([]);
      setOffices([]);
      return;
    }
    api(
      `/locations/pincodes?state=${encodeURIComponent(form.state)}&city=${encodeURIComponent(form.city)}`
    )
      .then((d) => {
        setPincodes(d.pincodes);
        setOffices(d.offices || []);
      })
      .catch(() => {
        setPincodes([]);
        setOffices([]);
      });
  }, [form.state, form.city]);

  useEffect(() => {
    const code = form.ifsc.trim().toUpperCase();
    if (code.length !== 11) {
      return;
    }
    const t = setTimeout(() => {
      api(`/ifsc/${code}`)
        .then((d) => {
          patch({
            ifsc: d.ifsc,
            bankName: d.bank,
            bankCity: d.city,
            branch: d.branch,
            bankState: d.state,
          });
          setError("");
        })
        .catch((e) => {
          patch({ bankName: "", bankCity: "", branch: "" });
          setError(e.message);
        });
    }, 400);
    return () => clearTimeout(t);
  }, [form.ifsc]);

  async function sendOtp() {
    try {
      const data = await api("/otp/send", {
        method: "POST",
        body: JSON.stringify({ channel: "email", email: form.email }),
      });
      setOtpSent(data.sandboxOtp ? `Sandbox OTP: ${data.sandboxOtp}` : data.message);
    } catch (e) {
      setError(e.message);
    }
  }

  async function verifyOtp() {
    try {
      await api("/otp/verify", {
        method: "POST",
        body: JSON.stringify({ channel: "email", email: form.email, code: otp }),
      });
      setEmailVerified(true);
      setOtpSent("Email verified");
    } catch (e) {
      setError(e.message);
    }
  }

  async function onSubmit(e) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      const fd = new FormData();
      Object.entries(form).forEach(([k, v]) => fd.append(k, v ?? ""));
      if (panFile) fd.append("panDocument", panFile);
      if (chequeFile) fd.append("cancelledCheque", chequeFile);
      const path = requestId ? `/farmers/registration/${requestId}` : "/farmers/register";
      const data = await api(path, { method: requestId ? "PUT" : "POST", body: fd });
      navigate(`/status/${data.registrationRequestId}`);
    } catch (err) {
      setError(err.message + (err.details ? `: ${err.details.map((d) => d.message).join(", ")}` : ""));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card form-card">
      <div className="kicker">Farmer registration</div>
      <h2>{requestId ? "Edit and resubmit" : "Join the mandi"}</h2>
      <p className="hint">
        All fields are India-specific. PIN codes come from India Post. Bank name and city fill in from the
        Razorpay IFSC directory the moment you type a valid code.
      </p>
      {error ? <div className="alert error">{error}</div> : null}
      <form onSubmit={onSubmit}>
        <h3 className="section-title">Identity</h3>
        <div className="form-grid">
          <div>
            <label>PAN number</label>
            <input
              value={form.panNumber}
              onChange={(e) => patch({ panNumber: e.target.value.toUpperCase() })}
              placeholder="ABCDE1234F"
              maxLength={10}
              required
            />
          </div>
          <div>
            <label>PAN PDF / image</label>
            <input type="file" accept=".pdf,image/*" onChange={(e) => setPanFile(e.target.files[0])} required={!requestId} />
          </div>
          <div className="span-2">
            <label>Supplier / farmer name</label>
            <input value={form.name} onChange={(e) => patch({ name: e.target.value })} required />
          </div>
        </div>

        <h3 className="section-title">Address (India)</h3>
        <div className="form-grid">
          <div className="span-2">
            <label>Line 1</label>
            <input value={form.line1} onChange={(e) => patch({ line1: e.target.value })} required />
          </div>
          <div className="span-2">
            <label>Line 2</label>
            <input value={form.line2} onChange={(e) => patch({ line2: e.target.value })} />
          </div>
          <div>
            <label>State</label>
            <select
              value={form.state}
              onChange={(e) => patch({ state: e.target.value, city: "", pincode: "", postOffice: "" })}
              required
            >
              <option value="">Select state / UT</option>
              {states.map((s) => (
                <option key={s}>{s}</option>
              ))}
            </select>
          </div>
          <div>
            <label>City</label>
            <select
              value={form.city}
              onChange={(e) => patch({ city: e.target.value, pincode: "", postOffice: "" })}
              required
            >
              <option value="">Select city</option>
              {cities.map((c) => (
                <option key={c}>{c}</option>
              ))}
            </select>
          </div>
          <div>
            <label>PIN code (India Post)</label>
            <select
              value={form.pincode}
              onChange={(e) => {
                const pin = e.target.value;
                const office = offices.find((o) => o.pincode === pin);
                patch({
                  pincode: pin,
                  postOffice: office?.name || "",
                  district: office?.district || "",
                });
              }}
              required
            >
              <option value="">{pincodes.length ? "Select PIN" : "Choose city first"}</option>
              {pincodes.map((p) => (
                <option key={p}>{p}</option>
              ))}
            </select>
            <p className="hint">
              {form.district ? `District: ${form.district}` : "PIN list is fetched from India Post for the selected city."}
            </p>
          </div>
          <div>
            <label>Post office</label>
            <select
              value={form.postOffice}
              onChange={(e) => {
                const office = offices.find((o) => o.name === e.target.value);
                patch({
                  postOffice: e.target.value,
                  pincode: office?.pincode || form.pincode,
                  district: office?.district || form.district,
                });
              }}
            >
              <option value="">Optional — pick branch</option>
              {offices
                .filter((o) => !form.pincode || o.pincode === form.pincode)
                .map((o) => (
                  <option key={`${o.pincode}-${o.name}`}>{o.name}</option>
                ))}
            </select>
          </div>
        </div>

        <h3 className="section-title">Contact</h3>
        <div className="form-grid">
          <div>
            <label>Mobile (10-digit Indian)</label>
            <input
              value={form.phone}
              onChange={(e) => patch({ phone: e.target.value.replace(/\D/g, "").slice(0, 10) })}
              placeholder="9876543210"
              required
            />
          </div>
          <div>
            <label>Email</label>
            <input
              type="email"
              value={form.email}
              onChange={(e) => {
                setEmailVerified(false);
                patch({ email: e.target.value });
              }}
              required
            />
            <p className="hint">Saved to MongoDB and, when configured, to your Google Sheet.</p>
          </div>
          <div className="span-2 split">
            <button type="button" className="btn ghost" onClick={sendOtp} disabled={!form.email}>
              Send email OTP (optional)
            </button>
            <input
              style={{ maxWidth: 160 }}
              placeholder="OTP"
              value={otp}
              onChange={(e) => setOtp(e.target.value)}
            />
            <button type="button" className="btn ghost" onClick={verifyOtp}>
              Verify
            </button>
            {emailVerified ? <span className="badge approved">Verified</span> : null}
          </div>
          {otpSent ? <p className="hint span-2">{otpSent}</p> : null}
        </div>

        <h3 className="section-title">Bank for e-payment</h3>
        <div className="form-grid">
          <div>
            <label>Account number</label>
            <input
              value={form.accountNumber}
              onChange={(e) => patch({ accountNumber: e.target.value.replace(/\D/g, "") })}
              required
            />
          </div>
          <div>
            <label>IFSC</label>
            <input
              value={form.ifsc}
              onChange={(e) => patch({ ifsc: e.target.value.toUpperCase() })}
              placeholder="HDFC0001234"
              maxLength={11}
              required
            />
          </div>
          <div className="span-2">
            {form.bankName ? (
              <div className="ifsc-box">
                <div>
                  <div className="kicker">Bank name</div>
                  <strong>{form.bankName}</strong>
                </div>
                <div>
                  <div className="kicker">City</div>
                  <strong>{form.bankCity}</strong>
                </div>
                <div>
                  <div className="kicker">Branch</div>
                  <span>{form.branch}</span>
                </div>
              </div>
            ) : (
              <p className="hint">Type the 11-character IFSC to pull bank name and city from ifsc.razorpay.com.</p>
            )}
          </div>
          <div className="span-2">
            <label>Cancelled cheque / e-payment proof</label>
            <input type="file" accept=".pdf,image/*" onChange={(e) => setChequeFile(e.target.files[0])} required={!requestId} />
          </div>
        </div>

        <div className="split" style={{ marginTop: 18 }}>
          <button className="btn primary" disabled={busy}>
            {busy ? "Submitting…" : requestId ? "Resubmit for verification" : "Submit registration"}
          </button>
          <Link className="btn ghost" to="/status/lookup">
            Already have a request ID?
          </Link>
        </div>
      </form>
    </div>
  );
}

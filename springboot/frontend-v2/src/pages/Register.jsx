import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { getRequestStatusByPan, submitRegistration } from "../services/api";
import { lookupIfsc } from "../services/ifsc";
import { getLocationCities, getLocationDistricts, getLocationPincodes, getLocationStates } from "../services/location";
import { OtpVerificationPanel } from "./VerifyOtp";

const MAX_FILE_SIZE = 3 * 1024 * 1024;
const IFSC_PATTERN = /^[A-Z]{4}0[A-Z0-9]{6}$/;

const createInitialForm = (role) => ({
  role,
  firstName: "",
  LastName: "",
  fullName: "",
  panNumber: "",
  adrcLine1: "",
  adrcLine2: "",
  state: "",
  city: "",
  pincode: "",
  phoneNumber: "",
  emailId: "",
  accountNumber: "",
  ifscCode: "",
});

const RegistrationField = ({ label, required = false, className = "", children, ...inputProps }) => (
  <label className={`registration-field ${className}`.trim()}>
    <span className="registration-field-label">
      {label}{required && <i aria-hidden="true">*</i>}
    </span>
    <input {...inputProps} required={required} />
    {children}
  </label>
);

const LocationAddressFields = ({
  form,
  states,
  districts,
  cities,
  pincodes,
  selectedDistrict,
  selectedCity,
  isOtherCity,
  isOtherPincode,
  locationLoading,
  locationErrors,
  handleStateChange,
  handleDistrictChange,
  handleCityChange,
  handlePincodeChange,
  handleChange,
  retryLocations,
}) => {
  const hasLocationError = Object.values(locationErrors).some(Boolean);

  return (
    <div className="registration-fields registration-location-fields">
      <label className="registration-field">
        <span className="registration-field-label">State<i aria-hidden="true">*</i></span>
        <select name="state" value={form.state} onChange={handleStateChange} autoComplete="address-level1" required disabled={locationLoading.states}>
          <option value=""></option>
          {states.map((state) => <option key={state} value={state}>{state}</option>)}
        </select>
        {locationErrors.states && <small className="registration-field-error" role="alert">{locationErrors.states}</small>}
      </label>

      <label className="registration-field">
        <span className="registration-field-label">District<i aria-hidden="true">*</i></span>
        <select value={selectedDistrict} onChange={handleDistrictChange} autoComplete="address-level2" required disabled={!form.state || locationLoading.districts}>
          <option value=""></option>
          {districts.map((district) => <option key={district} value={district}>{district}</option>)}
        </select>
        {locationErrors.districts && <small className="registration-field-error" role="alert">{locationErrors.districts}</small>}
      </label>

      <label className="registration-field">
        <span className="registration-field-label">City<i aria-hidden="true">*</i></span>
        {isOtherCity ? (
          <input name="city" value={form.city} onChange={handleChange} autoComplete="address-level2" maxLength={100} placeholder="Enter city name" required />
        ) : (
          <select value={selectedCity} onChange={handleCityChange} autoComplete="address-level2" required disabled={!selectedDistrict || locationLoading.cities}>
            <option value=""></option>
            {cities.map((city) => <option key={city} value={city}>{city}</option>)}
            <option value="OTHER">Other</option>
          </select>
        )}
        {locationErrors.cities && <small className="registration-field-error" role="alert">{locationErrors.cities}</small>}
      </label>

      <label className="registration-field">
        <span className="registration-field-label">Pincode<i aria-hidden="true">*</i></span>
        {isOtherCity || isOtherPincode ? (
          <input name="pincode" value={form.pincode} onChange={handleChange} inputMode="numeric" autoComplete="postal-code" maxLength={20} placeholder="Enter pincode" required />
        ) : (
          <select name="pincode" value={form.pincode} onChange={handlePincodeChange} autoComplete="postal-code" required disabled={!selectedCity || locationLoading.pincodes}>
            <option value=""></option>
            {pincodes.map((pincode) => <option key={pincode} value={pincode}>{pincode}</option>)}
            <option value="OTHER">Other</option>
          </select>
        )}
        {locationErrors.pincodes && <small className="registration-field-error" role="alert">{locationErrors.pincodes}</small>}
      </label>

      {hasLocationError && (
        <div className="registration-location-error" role="alert">
          <span>Some location options could not be loaded.</span>
          <button type="button" onClick={retryLocations}>Retry</button>
        </div>
      )}
    </div>
  );
};

const Register = ({ initialRole = "FARMER" }) => {
  const [form, setForm] = useState(() => createInitialForm(initialRole));
  const [states, setStates] = useState([]);
  const [districts, setDistricts] = useState([]);
  const [cities, setCities] = useState([]);
  const [pincodes, setPincodes] = useState([]);
  const [selectedDistrict, setSelectedDistrict] = useState("");
  const [selectedCity, setSelectedCity] = useState("");
  const [isOtherCity, setIsOtherCity] = useState(false);
  const [isOtherPincode, setIsOtherPincode] = useState(false);
  const [locationRetry, setLocationRetry] = useState(0);
  const [locationLoading, setLocationLoading] = useState({ states: true, districts: false, cities: false, pincodes: false });
  const [locationErrors, setLocationErrors] = useState({ states: "", districts: "", cities: "", pincodes: "" });
  const [panDocument, setPanDocument] = useState(null);
  const [bankDocument, setBankDocument] = useState(null);
  const [panDocError, setPanDocError] = useState("");
  const [bankDocError, setBankDocError] = useState("");
  const [panError, setPanError] = useState("");
  const [panChecking, setPanChecking] = useState(false);
  const [ifscStatus, setIfscStatus] = useState("idle");
  const [ifscError, setIfscError] = useState("");
  const [verifiedIfscCode, setVerifiedIfscCode] = useState("");
  const [bankDetails, setBankDetails] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [otpDetails, setOtpDetails] = useState(null);
  const ifscRequestId = useRef(0);
  const isFarmer = form.role === "FARMER";

  useEffect(() => {
    const controller = new AbortController();
    getLocationStates(controller.signal)
      .then(setStates)
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setStates([]);
          setLocationErrors((current) => ({ ...current, states: locationError.message || "Could not load states." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLocationLoading((current) => ({ ...current, states: false }));
      });
    return () => controller.abort();
  }, [locationRetry]);

  useEffect(() => {
    if (!form.state) return undefined;
    const controller = new AbortController();
    getLocationDistricts(form.state, controller.signal)
      .then(setDistricts)
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setDistricts([]);
          setLocationErrors((current) => ({ ...current, districts: locationError.message || "Could not load districts." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLocationLoading((current) => ({ ...current, districts: false }));
      });
    return () => controller.abort();
  }, [form.state, locationRetry]);

  useEffect(() => {
    if (!selectedDistrict) return undefined;
    const controller = new AbortController();
    getLocationCities(selectedDistrict, controller.signal)
      .then(setCities)
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setCities([]);
          setLocationErrors((current) => ({ ...current, cities: locationError.message || "Could not load cities." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLocationLoading((current) => ({ ...current, cities: false }));
      });
    return () => controller.abort();
  }, [selectedDistrict, locationRetry]);

  useEffect(() => {
    if (!selectedCity || isOtherCity) return undefined;
    const controller = new AbortController();
    getLocationPincodes(selectedCity, controller.signal)
      .then(setPincodes)
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setPincodes([]);
          setLocationErrors((current) => ({ ...current, pincodes: locationError.message || "Could not load pincodes." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLocationLoading((current) => ({ ...current, pincodes: false }));
      });
    return () => controller.abort();
  }, [selectedCity, isOtherCity, locationRetry]);

  const handleRoleChange = (event) => {
    const role = event.target.value;
    ifscRequestId.current += 1;
    setForm(createInitialForm(role));
    setSelectedDistrict("");
    setSelectedCity("");
    setIsOtherCity(false);
    setIsOtherPincode(false);
    setDistricts([]);
    setCities([]);
    setPincodes([]);
    setLocationLoading((current) => ({ ...current, districts: false, cities: false, pincodes: false }));
    setLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
    setPanDocument(null);
    setBankDocument(null);
    setPanDocError("");
    setBankDocError("");
    setPanError("");
    setPanChecking(false);
    setIfscStatus("idle");
    setIfscError("");
    setVerifiedIfscCode("");
    setBankDetails(null);
    setError("");
  };

  const handleChange = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: name === "ifscCode" ? value.toUpperCase() : value }));
    if (name === "ifscCode") {
      ifscRequestId.current += 1;
      setIfscStatus("idle");
      setIfscError("");
      setVerifiedIfscCode("");
      setBankDetails(null);
    }
    if (name === "panNumber") setPanError("");
  };

  const handleStateChange = (event) => {
    const state = event.target.value;
    setForm((current) => ({ ...current, state, city: "", pincode: "" }));
    setSelectedDistrict("");
    setSelectedCity("");
    setIsOtherCity(false);
    setIsOtherPincode(false);
    setDistricts([]);
    setCities([]);
    setPincodes([]);
    setLocationLoading((current) => ({ ...current, districts: Boolean(state), cities: false, pincodes: false }));
    setLocationErrors((current) => ({ ...current, districts: "", cities: "", pincodes: "" }));
  };

  const handleDistrictChange = (event) => {
    setSelectedDistrict(event.target.value);
    setSelectedCity("");
    setIsOtherCity(false);
    setIsOtherPincode(false);
    setForm((current) => ({ ...current, city: "", pincode: "" }));
    setCities([]);
    setPincodes([]);
    setLocationLoading((current) => ({ ...current, cities: Boolean(event.target.value), pincodes: false }));
    setLocationErrors((current) => ({ ...current, cities: "", pincodes: "" }));
  };

  const handleCityChange = (event) => {
    const city = event.target.value;
    const otherCity = city === "OTHER";
    setSelectedCity(otherCity ? "" : city);
    setIsOtherCity(otherCity);
    setIsOtherPincode(otherCity);
    setForm((current) => ({ ...current, city: otherCity ? "" : city, pincode: "" }));
    setPincodes([]);
    setLocationLoading((current) => ({ ...current, pincodes: Boolean(city) && !otherCity }));
    setLocationErrors((current) => ({ ...current, pincodes: "" }));
  };

  const handlePincodeChange = (event) => {
    const pincode = event.target.value;
    const otherPincode = pincode === "OTHER";
    setIsOtherPincode(otherPincode);
    setForm((current) => ({ ...current, pincode: otherPincode ? "" : pincode }));
  };

  const retryLocations = () => {
    setLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
    setLocationLoading({
      states: true,
      districts: Boolean(form.state),
      cities: Boolean(selectedDistrict),
      pincodes: Boolean(selectedCity) && !isOtherCity,
    });
    setLocationRetry((current) => current + 1);
  };

  const handlePanBlur = async () => {
    const panNumber = form.panNumber.trim();
    if (!isFarmer || panNumber.length < 5) return;
    setPanChecking(true);
    setPanError("");
    try {
      const data = await getRequestStatusByPan(panNumber);
      if (data.requestId) setPanError("This PAN is already registered.");
    } catch {
      // A PAN with no existing request is valid.
    } finally {
      setPanChecking(false);
    }
  };

  const verifyIfsc = async () => {
    const code = form.ifscCode.trim().toUpperCase();
    if (!IFSC_PATTERN.test(code)) {
      setIfscStatus("invalid");
      setIfscError("Enter a valid 11-character IFSC code.");
      setVerifiedIfscCode("");
      setBankDetails(null);
      return false;
    }
    if (verifiedIfscCode === code && bankDetails) return true;

    const requestId = ++ifscRequestId.current;
    setIfscStatus("checking");
    setIfscError("");
    setVerifiedIfscCode("");
    setBankDetails(null);
    try {
      const details = await lookupIfsc(code);
      if (requestId !== ifscRequestId.current) return false;
      setForm((current) => ({ ...current, ifscCode: code }));
      setBankDetails(details);
      setVerifiedIfscCode(code);
      setIfscStatus("valid");
      return true;
    } catch (lookupError) {
      if (requestId !== ifscRequestId.current) return false;
      setIfscError(lookupError.message || "Could not verify this IFSC code.");
      setIfscStatus("invalid");
      return false;
    }
  };

  const handleIfscBlur = () => {
    if (form.ifscCode.trim()) verifyIfsc();
  };

  const handleDocumentChange = (event, type) => {
    const file = event.target.files?.[0] || null;
    const setDocument = type === "PAN" ? setPanDocument : setBankDocument;
    const setDocumentError = type === "PAN" ? setPanDocError : setBankDocError;
    setDocumentError("");
    if (!file) {
      setDocument(null);
      return;
    }
    if (file.size > MAX_FILE_SIZE) {
      setDocumentError("Choose a PDF smaller than 3 MB.");
      setDocument(null);
      event.target.value = "";
      return;
    }
    if (file.type !== "application/pdf") {
      setDocumentError("Only PDF files are accepted.");
      setDocument(null);
      event.target.value = "";
      return;
    }
    setDocument(file);
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    if (!form.state || !selectedDistrict || !form.city.trim() || !form.pincode.trim()) {
      setError("Please complete your address details before continuing.");
      return;
    }
    if (isFarmer) {
      if (panError) {
        setError("Please correct the PAN details before continuing.");
        return;
      }
      if (panDocError || bankDocError) {
        setError("Please fix the document errors before continuing.");
        return;
      }
      if (!(await verifyIfsc())) {
        setError("A valid bank IFSC code is required before registration.");
        return;
      }
    }

    setLoading(true);
    try {
      const registration = isFarmer
        ? { ...form, role: "FARMER" }
        : {
            role: "USER",
            fullName: form.fullName.trim(),
            emailId: form.emailId.trim(),
            phoneNumber: form.phoneNumber.trim(),
            adrcLine1: form.adrcLine1.trim(),
            adrcLine2: form.adrcLine2.trim(),
            city: form.city.trim(),
            state: form.state.trim(),
            pincode: form.pincode.trim(),
          };
      const formData = new FormData();
      formData.append("registration", new Blob([JSON.stringify(registration)], { type: "application/json" }));
      if (isFarmer && panDocument) formData.append("panDocument", panDocument);
      if (isFarmer && bankDocument) formData.append("bankDocument", bankDocument);

      const data = await submitRegistration(formData);
      if (!data.requestId) {
        setError(data.message || "Registration could not be submitted. Please check your details.");
        return;
      }
      setOtpDetails({
        requestId: data.requestId,
        emailId: form.emailId.trim(),
        isFarmer,
        isSignup: !isFarmer,
        userId: data.userId || form.emailId.trim(),
        temporaryPassword: data.temporaryPassword,
        submissionDetails: {
          role: isFarmer ? "Farmer" : "Buyer",
          name: isFarmer
            ? `${form.firstName.trim()} ${form.LastName.trim()}`.trim()
            : form.fullName.trim(),
          email: form.emailId.trim(),
          phone: form.phoneNumber.trim(),
          location: [form.city.trim(), form.state.trim()].filter(Boolean).join(", "),
        },
      });
    } catch {
      setError("Could not connect to the registration service. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  const ifscIsVerified = ifscStatus === "valid" && verifiedIfscCode === form.ifscCode.trim().toUpperCase();
  const submitDisabled = loading || panChecking || Boolean(panError || panDocError || bankDocError) || (isFarmer && !ifscIsVerified);

  return (
    <main className="registration-page">
      <header className="registration-topbar">
        <Link to="/" className="registration-brand" aria-label="AMKURA home">
          <img className="amkura-brand-logo" src="/Icon.jpeg" alt="" />
          <span>AMKURA</span>
        </Link>
        <Link to="/" className="registration-back">&larr; Back to home</Link>
      </header>

      <div className="registration-layout">
        <aside className="registration-intro">
          <span className="registration-eyebrow">A MARKETPLACE THAT STARTS WITH YOU</span>
          <h1>{isFarmer ? "Bring your harvest closer to its next buyer." : "Find fresh harvests, direct from the farm."}</h1>
          <p>
            {isFarmer
              ? "Set up your farm profile once, then put your produce in front of people ready to buy."
              : "Create a buyer profile to discover local produce and connect with the people who grow it."}
          </p>
          <div className="registration-points">
            <div><span>01</span><p><strong>Choose your account type</strong><small>Select Farmer or User / Buyer in the form.</small></p></div>
            <div><span>02</span><p><strong>{isFarmer ? "Keep your details ready" : "Add your delivery area"}</strong><small>{isFarmer ? "Have your PAN, bank account and IFSC handy." : "Enter the contact and address buyers use."}</small></p></div>
            <div><span>03</span><p><strong>Verify your email</strong><small>We’ll send a four-digit code after you submit.</small></p></div>
          </div>
          <div className="registration-orbit registration-orbit-one" aria-hidden="true" />
          <div className="registration-orbit registration-orbit-two" aria-hidden="true" />
        </aside>

        {otpDetails ? (
          <OtpVerificationPanel {...otpDetails} />
        ) : (
        <section className="registration-card" aria-labelledby="registration-title">
          <div className="registration-card-header">
            <div>
              <span className="registration-step-label">GET STARTED · STEP 1 OF 2</span>
              <h2 id="registration-title">Create your account</h2>
              <p>Choose your role to see the details needed for your registration.</p>
            </div>
            <span className="registration-secure-badge"><span aria-hidden="true">●</span> Secure setup</span>
          </div>

          {error && <div className="registration-error" role="alert">{error}</div>}

          <form className="registration-form" onSubmit={handleSubmit} encType="multipart/form-data">
            <div className="registration-role-control">
              <label htmlFor="registration-role">I’m joining as</label>
              <select id="registration-role" name="role" value={form.role} onChange={handleRoleChange}>
                <option value="FARMER">Farmer</option>
                <option value="USER">User / Buyer</option>
              </select>
              <p>{isFarmer ? "Share your farm details and verified bank information." : "Set up a profile to browse and buy fresh produce."}</p>
            </div>

            {isFarmer ? (
              <>
                <section className="registration-section" aria-labelledby="farmer-identity-title">
                  <div className="registration-section-heading"><span>01</span><div><h3 id="farmer-identity-title">Your details</h3><p>Tell us who is bringing the harvest to market.</p></div></div>
                  <div className="registration-fields">
                    <RegistrationField label="First name" name="firstName" value={form.firstName} onChange={handleChange} autoComplete="given-name" maxLength={100} required />
                    <RegistrationField label="Last name" name="LastName" value={form.LastName} onChange={handleChange} autoComplete="family-name" maxLength={100} required />
                    <RegistrationField label="PAN number" name="panNumber" value={form.panNumber} onChange={handleChange} onBlur={handlePanBlur} autoComplete="off" maxLength={10} aria-invalid={Boolean(panError)} required>
                      {panChecking && <small className="registration-hint">Checking PAN…</small>}
                      {panError && <small className="registration-field-error" role="alert">{panError}</small>}
                    </RegistrationField>
                    <label className="registration-field">
                      <span className="registration-field-label">PAN document <small>(optional · PDF up to 3 MB)</small></span>
                      <input type="file" accept="application/pdf" onChange={(event) => handleDocumentChange(event, "PAN")} />
                      {panDocument && <small className="registration-hint">Selected: {panDocument.name}</small>}
                      {panDocError && <small className="registration-field-error" role="alert">{panDocError}</small>}
                    </label>
                  </div>
                </section>

                <section className="registration-section" aria-labelledby="farmer-contact-title">
                  <div className="registration-section-heading"><span>02</span><div><h3 id="farmer-contact-title">Contact information</h3><p>Your OTP will be sent to your email address.</p></div></div>
                  <div className="registration-fields">
                    <RegistrationField label="Mobile number" name="phoneNumber" type="tel" value={form.phoneNumber} onChange={handleChange} autoComplete="tel" placeholder="Include country code, e.g. +15551234567" required />
                    <RegistrationField label="Email address" name="emailId" type="email" value={form.emailId} onChange={handleChange} autoComplete="email" maxLength={254} required />
                  </div>
                </section>

                <section className="registration-section" aria-labelledby="farmer-address-title">
                  <div className="registration-section-heading"><span>03</span><div><h3 id="farmer-address-title">Farm address</h3><p>Where your produce begins its journey.</p></div></div>
                  <div className="registration-fields registration-address-lines">
                    <RegistrationField label="Address line 1" name="adrcLine1" value={form.adrcLine1} onChange={handleChange} autoComplete="address-line1" maxLength={200} required />
                    <RegistrationField label="Address line 2" name="adrcLine2" value={form.adrcLine2} onChange={handleChange} autoComplete="address-line2" maxLength={200} />
                  </div>
                  <LocationAddressFields
                    form={form}
                    states={states}
                    districts={districts}
                    cities={cities}
                    pincodes={pincodes}
                    selectedDistrict={selectedDistrict}
                    selectedCity={selectedCity}
                    isOtherCity={isOtherCity}
                    isOtherPincode={isOtherPincode}
                    locationLoading={locationLoading}
                    locationErrors={locationErrors}
                    handleStateChange={handleStateChange}
                    handleDistrictChange={handleDistrictChange}
                    handleCityChange={handleCityChange}
                    handlePincodeChange={handlePincodeChange}
                    handleChange={handleChange}
                    retryLocations={retryLocations}
                  />
                </section>

                <section className="registration-section" aria-labelledby="farmer-bank-title">
                  <div className="registration-section-heading"><span>04</span><div><h3 id="farmer-bank-title">Bank details</h3><p>Verify the bank branch linked to your account.</p></div></div>
                  <div className="registration-fields">
                    <RegistrationField label="Account number" name="accountNumber" value={form.accountNumber} onChange={handleChange} inputMode="numeric" autoComplete="off" required />
                    <RegistrationField label="IFSC code" name="ifscCode" value={form.ifscCode} onChange={handleChange} onBlur={handleIfscBlur} autoComplete="off" placeholder="e.g. HDFC0CAGSBK" maxLength={11} aria-invalid={ifscStatus === "invalid"} aria-describedby="ifsc-feedback" required>
                      <small id="ifsc-feedback" className={ifscStatus === "invalid" ? "registration-field-error" : "registration-hint"} role={ifscStatus === "invalid" ? "alert" : "status"}>
                        {ifscStatus === "checking" && "Verifying IFSC with Razorpay…"}
                        {ifscStatus === "valid" && "Bank branch verified."}
                        {ifscStatus === "invalid" && ifscError}
                        {ifscStatus === "idle" && "We’ll verify this code before your registration can be submitted."}
                      </small>
                    </RegistrationField>
                  </div>
                  {bankDetails && ifscIsVerified && (
                    <div className="registration-bank-results" aria-label="Verified bank details">
                      <div><span>Bank</span><strong>{bankDetails.BANK}</strong></div>
                      <div><span>City</span><strong>{bankDetails.CITY}</strong></div>
                    </div>
                  )}
                  <label className="registration-field registration-bank-document">
                    <span className="registration-field-label">Bank document <small>(optional · PDF up to 3 MB)</small></span>
                    <input type="file" accept="application/pdf" onChange={(event) => handleDocumentChange(event, "BANK")} />
                    {bankDocument && <small className="registration-hint">Selected: {bankDocument.name}</small>}
                    {bankDocError && <small className="registration-field-error" role="alert">{bankDocError}</small>}
                  </label>
                </section>
              </>
            ) : (
              <>
                <section className="registration-section" aria-labelledby="buyer-profile-title">
                  <div className="registration-section-heading"><span>01</span><div><h3 id="buyer-profile-title">Your details</h3><p>How growers and sellers can identify you.</p></div></div>
                  <div className="registration-fields">
                    <RegistrationField label="Full name" name="fullName" value={form.fullName} onChange={handleChange} autoComplete="name" maxLength={120} required />
                    <RegistrationField label="Email address" name="emailId" type="email" value={form.emailId} onChange={handleChange} autoComplete="email" maxLength={254} required />
                    <RegistrationField label="Mobile number" name="phoneNumber" type="tel" value={form.phoneNumber} onChange={handleChange} autoComplete="tel" placeholder="Include country code, e.g. +15551234567" required />
                  </div>
                </section>

                <section className="registration-section" aria-labelledby="buyer-address-title">
                  <div className="registration-section-heading"><span>02</span><div><h3 id="buyer-address-title">Delivery area</h3><p>Let us know where you’re looking for fresh produce.</p></div></div>
                  <div className="registration-fields registration-address-lines">
                    <RegistrationField label="Address line 1" name="adrcLine1" value={form.adrcLine1} onChange={handleChange} autoComplete="address-line1" maxLength={200} required />
                    <RegistrationField label="Address line 2" name="adrcLine2" value={form.adrcLine2} onChange={handleChange} autoComplete="address-line2" maxLength={200} />
                  </div>
                  <LocationAddressFields
                    form={form}
                    states={states}
                    districts={districts}
                    cities={cities}
                    pincodes={pincodes}
                    selectedDistrict={selectedDistrict}
                    selectedCity={selectedCity}
                    isOtherCity={isOtherCity}
                    isOtherPincode={isOtherPincode}
                    locationLoading={locationLoading}
                    locationErrors={locationErrors}
                    handleStateChange={handleStateChange}
                    handleDistrictChange={handleDistrictChange}
                    handleCityChange={handleCityChange}
                    handlePincodeChange={handlePincodeChange}
                    handleChange={handleChange}
                    retryLocations={retryLocations}
                  />
                </section>
              </>
            )}

            <div className="registration-form-footer">
              <p><span aria-hidden="true">✉</span> Your verification code will be sent to your email.</p>
              <button type="submit" className="registration-submit" disabled={submitDisabled}>
                {loading ? "Submitting request…" : "Continue to email verification"}
                <span aria-hidden="true">&rarr;</span>
              </button>
              {isFarmer && !ifscIsVerified && <small className="registration-submit-hint">Verify a valid IFSC code to continue.</small>}
            </div>
          </form>

          <p className="registration-card-footer">Already registered? <Link to="/">Sign in to AMKURA</Link></p>
        </section>
        )}
      </div>
    </main>
  );
};

export default Register;

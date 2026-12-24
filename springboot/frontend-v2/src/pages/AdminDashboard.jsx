import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { adminDecision, downloadDocument, getAllRequests, getPendingRequests, getRequestById } from "../services/api";
import "../css/Admindashbaord.css";

const TABS = [
  { id: "all", label: "All requests" },
  { id: "pending", label: "Pending only" },
  { id: "users", label: "Create a user" },
  { id: "rules", label: "Approval rules" },
];

const REVIEW_GROUPS = [
  { label: "Identity", title: "Statutory details", description: "Match the applicant’s identity with their PAN card." },
  { label: "Address", title: "Address details", description: "Review the farmer’s registered address." },
  { label: "Contact", title: "Contact details", description: "Check the phone and email information provided." },
  { label: "Bank", title: "Bank verification", description: "Confirm the account and supporting bank document." },
];

const getRequestId = (request) => request?.requesId ?? request?.requestId;
const getStatus = (request) => request?.verificationStatus ?? request?.status ?? "PENDING";
const isPendingReviewRequest = (request) => ["pending", "verified"].includes(String(getStatus(request)).toLowerCase());
const isEmailOtpVerified = (request) => ["verified", "approved", "rejected"].includes(String(getStatus(request)).toLowerCase());
const getApplicantName = (request) => [request?.firstName, request?.LastName ?? request?.lastName]
  .filter(Boolean)
  .join(" ") || request?.fullName || "Unnamed applicant";

const ReviewField = ({ label, value }) => (
  <div className="admin-review-field">
    <dt>{label}</dt>
    <dd>{value || "—"}</dd>
  </div>
);

const PanReviewField = ({ request, onView, loading }) => {
  const available = Boolean(request.panDocumentId);

  return (
    <div className="admin-review-field admin-review-field-pan">
      <dt>PAN number</dt>
      <dd>
        <span>{request.panNumber || "—"}</span>
        <button
          type="button"
          className="admin-pan-view-button"
          onClick={onView}
          disabled={!available || loading}
          aria-label={available ? "View PAN card document" : "PAN card document unavailable"}
          title={available ? "View PAN card document" : "PAN card document unavailable"}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
            <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
            <circle cx="12" cy="12" r="3" />
          </svg>
        </button>
      </dd>
    </div>
  );
};

const EmailReviewField = ({ request }) => {
  const verified = isEmailOtpVerified(request);

  return (
    <div className="admin-review-field admin-review-field-email">
      <dt>Email address</dt>
      <dd>
        {request.emailId || "—"}
        <span className={`admin-email-verification${verified ? " is-verified" : " is-pending"}`}>
          <span aria-hidden="true">{verified ? "✓" : "!"}</span>
          {verified ? "Email ID OTP verified" : "Email ID OTP not verified"}
        </span>
      </dd>
    </div>
  );
};

const AdminDashboard = () => {
  const navigate = useNavigate();
  const { id: routeRequestId } = useParams();
  const [activeTab, setActiveTab] = useState("all");
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [reloadKey, setReloadKey] = useState(0);
  const [selectedId, setSelectedId] = useState(() => routeRequestId || "");
  const [selectedRequest, setSelectedRequest] = useState(null);
  const [inlineApprovedSelection, setInlineApprovedSelection] = useState(false);
  const [detailLoading, setDetailLoading] = useState(Boolean(routeRequestId));
  const [reviewError, setReviewError] = useState("");
  const [decisionMessage, setDecisionMessage] = useState("");
  const [step, setStep] = useState(0);
  const [remarks, setRemarks] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [docLoading, setDocLoading] = useState({ PAN: false, BANK: false });
  const [documentPreview, setDocumentPreview] = useState(null);
  const reviewDialogRef = useRef(null);
  const documentDialogRef = useRef(null);
  const focusReturnRef = useRef(null);
  const documentPreviewRef = useRef(documentPreview);

  const handleCloseReview = useCallback(() => {
    setSelectedId("");
    setSelectedRequest(null);
    setInlineApprovedSelection(false);
    setDetailLoading(false);
    setReviewError("");
    setDecisionMessage("");
    setRemarks("");
    setStep(0);
    setDocumentPreview(null);
    if (routeRequestId) navigate("/admin", { replace: true });
    window.requestAnimationFrame(() => focusReturnRef.current?.focus());
  }, [navigate, routeRequestId]);

  useEffect(() => {
    if (activeTab !== "all" && activeTab !== "pending") return undefined;
    let active = true;

    const fetchRequests = async () => {
      setLoading(true);
      setListError("");
      try {
        const data = activeTab === "pending" ? await getPendingRequests() : await getAllRequests();
        if (!Array.isArray(data)) {
          if (active) {
            setRequests([]);
            setListError(data?.message || "Could not load requests. Please try again.");
          }
          return;
        }
        if (active) setRequests(data);
      } catch (error) {
        if (!active) return;
        if (error.status === 401) {
          localStorage.removeItem("token");
          navigate("/login");
          return;
        }
        setListError("Could not load requests. Please try again.");
      } finally {
        if (active) setLoading(false);
      }
    };

    fetchRequests();
    return () => { active = false; };
  }, [activeTab, reloadKey, navigate]);

  useEffect(() => {
    if (!selectedId) return undefined;
    let active = true;

    const fetchRequest = async () => {
      try {
        const data = await getRequestById(selectedId);
        if (!data || getRequestId(data) == null) {
          throw new Error(data?.message || "Request not found.");
        }
        if (active) setSelectedRequest(data);
      } catch (error) {
        if (active) setReviewError(error.message || "Could not load this request.");
      } finally {
        if (active) setDetailLoading(false);
      }
    };

    fetchRequest();
    return () => { active = false; };
  }, [selectedId]);

  useEffect(() => {
    documentPreviewRef.current = documentPreview;
  }, [documentPreview]);

  useEffect(() => {
    if (!selectedId || (inlineApprovedSelection && !documentPreview)) return undefined;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const focusFrame = window.requestAnimationFrame(() => reviewDialogRef.current?.focus());

    const handleDialogKeyDown = (event) => {
      if (event.key === "Escape") {
        event.preventDefault();
        if (documentPreviewRef.current) setDocumentPreview(null);
        else handleCloseReview();
        return;
      }
      if (event.key !== "Tab") return;

      const dialog = documentPreviewRef.current ? documentDialogRef.current : reviewDialogRef.current;
      const focusableElements = dialog?.querySelectorAll(
        'button:not(:disabled), a[href], input:not(:disabled), textarea:not(:disabled), select:not(:disabled), [tabindex]:not([tabindex="-1"])',
      );
      if (!focusableElements?.length) {
        event.preventDefault();
        return;
      }
      const firstElement = focusableElements[0];
      const lastElement = focusableElements[focusableElements.length - 1];
      if (!dialog.contains(document.activeElement)) {
        event.preventDefault();
        (event.shiftKey ? lastElement : firstElement).focus();
      } else if (event.shiftKey && document.activeElement === firstElement) {
        event.preventDefault();
        lastElement.focus();
      } else if (!event.shiftKey && document.activeElement === lastElement) {
        event.preventDefault();
        firstElement.focus();
      }
    };

    document.addEventListener("keydown", handleDialogKeyDown);
    return () => {
      window.cancelAnimationFrame(focusFrame);
      document.removeEventListener("keydown", handleDialogKeyDown);
      document.body.style.overflow = previousOverflow;
    };
  }, [selectedId, inlineApprovedSelection, documentPreview, handleCloseReview]);

  useEffect(() => {
    if (documentPreview) documentDialogRef.current?.focus();
    else if (selectedId && !inlineApprovedSelection) reviewDialogRef.current?.focus();
  }, [documentPreview, selectedId, inlineApprovedSelection]);

  useEffect(() => () => {
    if (documentPreview?.url) window.URL.revokeObjectURL(documentPreview.url);
  }, [documentPreview]);

  const filteredRequests = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    if (!query) return requests;
    return requests.filter((request) => (
      String(getRequestId(request) ?? "").toLowerCase().includes(query)
      || String(request.panNumber ?? "").toLowerCase().includes(query)
    ));
  }, [requests, searchQuery]);

  const pendingCount = requests.filter(isPendingReviewRequest).length;
  const isFinal = ["approved", "rejected"].includes(String(getStatus(selectedRequest)).toLowerCase());

  const handleTabChange = (tabId) => {
    setActiveTab(tabId);
    if (tabId === "all" || tabId === "pending") setSearchQuery("");
    if (inlineApprovedSelection) {
      setSelectedId("");
      setSelectedRequest(null);
      setInlineApprovedSelection(false);
      setDetailLoading(false);
    }
  };

  const handleRequestSelect = (request, event) => {
    const requestId = getRequestId(request);
    if (requestId == null) return;
    focusReturnRef.current = event?.currentTarget;
    const showApprovedInline = activeTab === "all" && String(getStatus(request)).toLowerCase() === "approved";
    setInlineApprovedSelection(showApprovedInline);
    if (String(requestId) !== selectedId) {
      setDetailLoading(true);
      setSelectedRequest(showApprovedInline ? request : null);
    }
    setSelectedId(String(requestId));
    setStep(0);
    setRemarks("");
    setReviewError("");
    setDecisionMessage("");
  };

  const handleDocumentView = async (type) => {
    setDocLoading((current) => ({ ...current, [type]: true }));
    setReviewError("");
    try {
      const file = await downloadDocument(getRequestId(selectedRequest), type);
      const url = window.URL.createObjectURL(file);
      setDocumentPreview({ url, type });
    } catch {
      setReviewError(`The ${type === "PAN" ? "PAN" : "bank"} document could not be opened.`);
    } finally {
      setDocLoading((current) => ({ ...current, [type]: false }));
    }
  };

  const handleDecision = async (status) => {
    const cleanRemark = remarks.trim();
    if (!cleanRemark) {
      setReviewError("Remark field can not be empty.");
      setDecisionMessage("");
      return;
    }
    if (cleanRemark.length < 4) {
      setReviewError("Remark must be at least 4 characters long.");
      setDecisionMessage("");
      return;
    }
    if (status === "APPROVED" && step !== REVIEW_GROUPS.length - 1) {
      setReviewError("Approval is available only in the final bank verification step.");
      return;
    }

    setSubmitting(true);
    setReviewError("");
    setDecisionMessage("");
    try {
      const data = await adminDecision(selectedId, status, cleanRemark);
      if (!data.success) {
        setReviewError(data.message || "The decision could not be saved.");
        return;
      }
      setSelectedRequest((current) => ({ ...current, verificationStatus: status, remarks: cleanRemark }));
      setDecisionMessage(`Request ${status.toLowerCase()} successfully.`);
      setReloadKey((current) => current + 1);
    } catch {
      setReviewError("The decision could not be saved. Please try again.");
    } finally {
      setSubmitting(false);
    }
  };

  const renderDocumentAction = (type, label, available) => (
    <div className="admin-document-card">
      <span className="admin-document-icon" aria-hidden="true">PDF</span>
      <div className="admin-document-copy">
        <strong>{label}</strong>
        <small>{available ? "Uploaded document" : "No document uploaded"}</small>
      </div>
      {available ? (
        <button type="button" className="admin-document-button" onClick={() => handleDocumentView(type)} disabled={docLoading[type]}>
          {docLoading[type] ? "Opening…" : "View"}
        </button>
      ) : <span className="admin-document-missing">Missing</span>}
    </div>
  );

  const renderReviewGroup = () => {
    if (!selectedRequest) return null;

    if (step === 0) {
      return (
        <dl className="admin-review-fields">
          <ReviewField label="First name" value={selectedRequest.firstName} />
          <ReviewField label="Last name" value={selectedRequest.LastName ?? selectedRequest.lastName} />
          <PanReviewField request={selectedRequest} onView={() => handleDocumentView("PAN")} loading={docLoading.PAN} />
        </dl>
      );
    }

    if (step === 1) {
      return (
        <dl className="admin-review-fields">
          <ReviewField label="Address line 1" value={selectedRequest.adrcLine1} />
          <ReviewField label="Address line 2" value={selectedRequest.adrcLine2} />
          <ReviewField label="State" value={selectedRequest.State ?? selectedRequest.state} />
          <ReviewField label="City" value={selectedRequest.City ?? selectedRequest.city} />
          <ReviewField label="Pincode" value={selectedRequest.Pincode ?? selectedRequest.pincode} />
        </dl>
      );
    }

    if (step === 2) {
      return (
        <dl className="admin-review-fields">
          <ReviewField label="Phone number" value={selectedRequest.phoneNumber} />
          <EmailReviewField request={selectedRequest} />
        </dl>
      );
    }

    return (
      <dl className="admin-review-fields">
        <ReviewField label="Account number" value={selectedRequest.accountNumber} />
        <ReviewField label="IFSC code" value={selectedRequest.ifscCode} />
        <div className="admin-review-field admin-review-field-document">
          <dt>Bank proof</dt>
          <dd>{renderDocumentAction("BANK", "Cancelled cheque / bank proof", Boolean(selectedRequest.bankDocumentId))}</dd>
        </div>
      </dl>
    );
  };

  const renderApprovedDetails = () => {
    if (!selectedRequest) {
      return (
        <aside className="admin-approved-panel admin-approved-placeholder" aria-live="polite">
          {detailLoading ? <span className="admin-loader" aria-hidden="true" /> : <span className="admin-placeholder-mark" aria-hidden="true">✓</span>}
          <span className="admin-section-kicker">APPROVED REQUEST</span>
          <h2>{detailLoading ? "Loading request details" : "Select an approved request"}</h2>
          <p>Choose an approved farmer registration from the queue to view its information here.</p>
          {reviewError && <p className="admin-inline-error" role="alert">{reviewError}</p>}
        </aside>
      );
    }

    return (
      <aside className="admin-approved-panel" aria-labelledby="admin-approved-title" aria-busy={detailLoading}>
        <header className="admin-approved-header">
          <div className="admin-review-person">
            <span className="admin-request-avatar admin-request-avatar-large" aria-hidden="true">{getApplicantName(selectedRequest).charAt(0).toUpperCase()}</span>
            <div>
              <span className="admin-section-kicker">REQUEST #{getRequestId(selectedRequest)}</span>
              <h2 id="admin-approved-title">{getApplicantName(selectedRequest)}</h2>
              <p>{selectedRequest.panNumber || "PAN unavailable"} <i aria-hidden="true">·</i> {selectedRequest.phoneNumber || "Phone unavailable"}</p>
            </div>
          </div>
          <span className="admin-status-pill admin-status-approved">APPROVED</span>
        </header>
        {reviewError && <p className="admin-inline-error" role="alert">{reviewError}</p>}
        <section className="admin-approved-group">
          <h3><span>01</span> Identity details</h3>
          <dl className="admin-review-fields">
            <ReviewField label="First name" value={selectedRequest.firstName} />
            <ReviewField label="Last name" value={selectedRequest.LastName ?? selectedRequest.lastName} />
            <PanReviewField request={selectedRequest} onView={() => handleDocumentView("PAN")} loading={docLoading.PAN} />
          </dl>
        </section>
        <section className="admin-approved-group">
          <h3><span>02</span> Address</h3>
          <dl className="admin-review-fields">
            <ReviewField label="Address line 1" value={selectedRequest.adrcLine1} />
            <ReviewField label="Address line 2" value={selectedRequest.adrcLine2} />
            <ReviewField label="State" value={selectedRequest.State ?? selectedRequest.state} />
            <ReviewField label="City" value={selectedRequest.City ?? selectedRequest.city} />
            <ReviewField label="Pincode" value={selectedRequest.Pincode ?? selectedRequest.pincode} />
          </dl>
        </section>
        <section className="admin-approved-group">
          <h3><span>03</span> Contact details</h3>
          <dl className="admin-review-fields">
            <ReviewField label="Phone number" value={selectedRequest.phoneNumber} />
            <EmailReviewField request={selectedRequest} />
          </dl>
        </section>
        <section className="admin-approved-group">
          <h3><span>04</span> Bank details</h3>
          <dl className="admin-review-fields">
            <ReviewField label="Account number" value={selectedRequest.accountNumber} />
            <ReviewField label="IFSC code" value={selectedRequest.ifscCode} />
            <div className="admin-review-field admin-review-field-document"><dt>Bank proof</dt><dd>{renderDocumentAction("BANK", "Cancelled cheque / bank proof", Boolean(selectedRequest.bankDocumentId))}</dd></div>
          </dl>
        </section>
        {selectedRequest.remarks && <p className="admin-approved-remark"><strong>Decision remark</strong>{selectedRequest.remarks}</p>}
      </aside>
    );
  };

  const renderRequestWorkspace = () => (
    <div className={`admin-workspace${activeTab === "all" ? " is-all-requests" : " is-pending-requests"}`}>
      <section className="admin-queue-card" aria-labelledby="admin-queue-title">
        <header className="admin-section-heading">
          <div>
            <span className="admin-section-kicker">REVIEW QUEUE</span>
            <h2 id="admin-queue-title">{activeTab === "pending" ? "Needs your attention" : "Registration requests"}</h2>
          </div>
          <span className="admin-queue-count">{loading ? "…" : filteredRequests.length}</span>
        </header>

        <label className="admin-search-label" htmlFor="admin-request-search">Search by request ID or PAN</label>
        <div className="admin-search-wrap">
          <span aria-hidden="true" className="admin-search-icon">⌕</span>
          <input
            id="admin-request-search"
            type="search"
            value={searchQuery}
            onChange={(event) => setSearchQuery(event.target.value)}
            placeholder="Enter a request ID or PAN number"
            autoComplete="off"
          />
          {searchQuery && <button type="button" onClick={() => setSearchQuery("")} aria-label="Clear search">×</button>}
        </div>

        <div className="admin-queue-list" aria-live="polite">
          {loading && <p className="admin-empty-state">Loading requests…</p>}
          {!loading && listError && <p className="admin-inline-error" role="alert">{listError}</p>}
          {!loading && !listError && filteredRequests.length === 0 && (
            <p className="admin-empty-state">{searchQuery ? "No requests match that ID or PAN." : "There are no requests in this view."}</p>
          )}
          {!loading && !listError && filteredRequests.map((request) => {
            const requestId = getRequestId(request);
            const status = getStatus(request);
            const statusClass = String(status).toLowerCase().replace(/[^a-z0-9-]/g, "-");
            return (
              <button
                type="button"
                className={`admin-request-item${String(requestId) === selectedId ? " is-selected" : ""}`}
                key={requestId}
                onClick={(event) => handleRequestSelect(request, event)}
                aria-pressed={String(requestId) === selectedId}
              >
                <span className="admin-request-avatar" aria-hidden="true">{getApplicantName(request).charAt(0).toUpperCase()}</span>
                <span className="admin-request-summary">
                  <strong>{getApplicantName(request)}</strong>
                  <span>Request #{requestId} <i aria-hidden="true">·</i> {request.panNumber || "PAN unavailable"}</span>
                </span>
                <span className={`admin-status-pill admin-status-${statusClass}`}>{status}</span>
                <span className="admin-request-arrow" aria-hidden="true">›</span>
              </button>
            );
          })}
        </div>
        {!loading && !listError && activeTab === "all" && (
          <footer className="admin-queue-footer">{pendingCount} request{pendingCount === 1 ? "" : "s"} awaiting review</footer>
        )}
      </section>

      {activeTab === "all" && inlineApprovedSelection && renderApprovedDetails()}

      {selectedId && !inlineApprovedSelection && (
        <div
          className="admin-review-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) handleCloseReview();
          }}
        >
      <section
        className="admin-review-card admin-review-dialog"
        ref={reviewDialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={selectedRequest ? "admin-review-title" : undefined}
        aria-label={selectedRequest ? undefined : "Request details"}
        aria-busy={detailLoading || submitting}
        aria-live="polite"
        tabIndex={-1}
      >
        <button type="button" className="admin-review-close" onClick={handleCloseReview} aria-label="Close request details">×</button>
        {detailLoading ? (
          <div className="admin-review-placeholder"><span className="admin-loader" aria-hidden="true" /><p>Loading applicant details…</p></div>
        ) : reviewError && !selectedRequest ? (
          <div className="admin-review-placeholder"><p className="admin-inline-error" role="alert">{reviewError}</p></div>
        ) : !selectedRequest ? (
          <div className="admin-review-placeholder">
            <span className="admin-placeholder-mark" aria-hidden="true">↗</span>
            <span className="admin-section-kicker">FOUR-STEP REVIEW</span>
            <h2 id="admin-review-title">Choose a request to begin</h2>
            <p>Farmer details and supporting documents will appear here, organized into clear review stages.</p>
          </div>
        ) : String(getStatus(selectedRequest)).toLowerCase() === "rejected" ? (
          <div id="admin-review-title" className="admin-decision-complete" role="status">Request rejected.</div>
        ) : (
          <>
            <header className="admin-review-header">
              <div className="admin-review-person">
                <span className="admin-request-avatar admin-request-avatar-large" aria-hidden="true">{getApplicantName(selectedRequest).charAt(0).toUpperCase()}</span>
                <div>
                  <span className="admin-section-kicker">REQUEST #{getRequestId(selectedRequest)}</span>
                  <h2 id="admin-review-title">{getApplicantName(selectedRequest)}</h2>
                  <p>{selectedRequest.panNumber || "PAN unavailable"} <i aria-hidden="true">·</i> {selectedRequest.phoneNumber || "Phone unavailable"}</p>
                </div>
              </div>
              <span className={`admin-status-pill admin-status-${String(getStatus(selectedRequest)).toLowerCase().replace(/[^a-z0-9-]/g, "-")}`}>
                {getStatus(selectedRequest)}
              </span>
            </header>

            <nav className="admin-stepper" aria-label="Applicant review groups">
              {REVIEW_GROUPS.map((group, index) => (
                <button
                  type="button"
                  key={group.label}
                  className={`admin-step${step === index ? " is-current" : ""}${step > index ? " is-complete" : ""}`}
                  onClick={() => { setStep(index); setReviewError(""); setDecisionMessage(""); }}
                  aria-current={step === index ? "step" : undefined}
                >
                  <span className="admin-step-number">{step > index ? "✓" : `0${index + 1}`}</span>
                  <span>{group.label}</span>
                </button>
              ))}
            </nav>

            <div className={`admin-group-heading${step === 0 ? " is-identity" : ""}`}>
              <div>
                <h3>{REVIEW_GROUPS[step].title}</h3>
              </div>
              <p>{REVIEW_GROUPS[step].description}</p>
            </div>

            <div className="admin-group-content">{renderReviewGroup()}</div>

            {isFinal ? (
              <div className="admin-decision-complete" role="status">
                <span aria-hidden="true">✓</span>
                This request has already been {String(getStatus(selectedRequest)).toLowerCase()}.
                {selectedRequest.remarks && <strong> Remark: {selectedRequest.remarks}</strong>}
              </div>
            ) : (
              <div className="admin-decision-area">
                <label htmlFor="admin-review-remark">Decision remark <span>Required · at least 4 characters</span></label>
                <textarea
                  id="admin-review-remark"
                  rows="2"
                  maxLength={1000}
                  value={remarks}
                  onChange={(event) => { setRemarks(event.target.value); setReviewError(""); setDecisionMessage(""); }}
                  placeholder="Add a remark (at least 4 characters)"
                  aria-describedby="admin-remark-hint"
                />
                <div className="admin-remark-meta" id="admin-remark-hint">
                  <span>Enter at least 4 characters to reject or approve.</span>
                  <span>{remarks.length}/1000</span>
                </div>
                {reviewError && selectedRequest && <p className="admin-inline-error" role="alert">{reviewError}</p>}
                {decisionMessage && <p className="admin-success-message" role="status">{decisionMessage}</p>}
                <div className="admin-review-actions">
                  <button type="button" className="admin-button admin-button-reject" onClick={() => handleDecision("REJECTED")} disabled={submitting}>
                    {submitting ? "Saving…" : "Reject request"}
                  </button>
                  <div className="admin-step-actions">
                    {step > 0 && <button type="button" className="admin-button admin-button-quiet" onClick={() => { setStep(step - 1); setReviewError(""); setDecisionMessage(""); }}>Back</button>}
                    {step < REVIEW_GROUPS.length - 1 ? (
                      <button type="button" className="admin-button admin-button-next" onClick={() => { setStep(step + 1); setReviewError(""); setDecisionMessage(""); }}>
                        Next details <span aria-hidden="true">→</span>
                      </button>
                    ) : (
                      <button type="button" className="admin-button admin-button-approve" onClick={() => handleDecision("APPROVED")} disabled={submitting}>
                        {submitting ? "Saving…" : "Approve request"}
                        <span aria-hidden="true">✓</span>
                      </button>
                    )}
                  </div>
                </div>
              </div>
            )}
          </>
        )}
      </section>
        </div>
      )}
    </div>
  );

  const renderUserCreation = () => (
    <section className="admin-feature-panel admin-user-panel" aria-labelledby="admin-user-title">
      <div className="admin-feature-illustration" aria-hidden="true"><span>＋</span><i /><i /><i /></div>
      <div className="admin-feature-copy">
        <span className="admin-section-kicker">ACCOUNT ONBOARDING</span>
        <h2 id="admin-user-title">Create an AMKURA user</h2>
        <p>Start the secure buyer signup flow. The new user enters their profile details and verifies their contact with an OTP before account credentials are issued.</p>
        <ul className="admin-onboarding-list">
          <li><span>01</span> Collect user and contact details</li>
          <li><span>02</span> Verify the contact with a one-time code</li>
          <li><span>03</span> Activate the account through the existing signup process</li>
        </ul>
        <Link className="admin-button admin-button-next admin-create-user-link" to="/signup">
          Open user creation <span aria-hidden="true">→</span>
        </Link>
        <small className="admin-feature-note">Account creation completes only after successful OTP verification.</small>
      </div>
    </section>
  );

  const renderApprovalRules = () => (
    <section className="admin-rules-panel" aria-labelledby="admin-rules-title">
      <header className="admin-rules-heading">
        <div>
          <span className="admin-section-kicker">A CONSISTENT REVIEW STANDARD</span>
          <h2 id="admin-rules-title">Before you approve</h2>
          <p>Use these checks for every farmer registration. If any requirement is unclear, reject with a short remark so the applicant knows what to fix.</p>
        </div>
        <span className="admin-rules-emblem" aria-hidden="true">✓</span>
      </header>
      <ol className="admin-rule-list">
        <li><span className="admin-rule-number">01</span><div><h3>Confirm the farmer’s identity</h3><p>The name of the farmer should match the name on their PAN card.</p></div><span className="admin-rule-tag">Identity</span></li>
        <li><span className="admin-rule-number">02</span><div><h3>Validate the PAN</h3><p>The PAN number must be valid and active.</p></div><span className="admin-rule-tag">PAN</span></li>
        <li><span className="admin-rule-number">03</span><div><h3>Verify communication details</h3><p>Communication details must be valid and verified using OTP.</p></div><span className="admin-rule-tag">Contact</span></li>
        <li><span className="admin-rule-number">04</span><div><h3>Match the bank information</h3><p>Active bank details must match the cancelled cheque or other supporting bank document.</p></div><span className="admin-rule-tag">Bank</span></li>
      </ol>
      <footer className="admin-rules-footer"><span aria-hidden="true">✦</span> A careful review protects both farmers and the marketplace.</footer>
    </section>
  );

  const handleLogout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("userRole");
    navigate("/");
  };

  return (
    <div className="admin-dashboard">
      <header className="admin-topbar">
        <Link to="/" className="admin-brand" aria-label="AMKURA home"><img className="amkura-brand-logo" src="/Icon.jpeg" alt="" /><span>AMKURA</span></Link>
        <div className="admin-topbar-actions">
          <span className="admin-session-label"><i aria-hidden="true" /> Admin workspace</span>
          <button type="button" className="admin-logout-button" onClick={handleLogout}>Log out</button>
        </div>
      </header>

      <main className="admin-main">
        {(activeTab === "all" || activeTab === "pending") && (
          <section className="admin-metrics" aria-label="Request queue summary">
            <div className="admin-metric-card"><span className="admin-metric-icon admin-metric-icon-total">▤</span><div><strong>{loading ? "—" : requests.length}</strong><span>Requests in view</span></div></div>
            <div className="admin-metric-card"><span className="admin-metric-icon admin-metric-icon-pending">◷</span><div><strong>{loading ? "—" : pendingCount}</strong><span>Awaiting review</span></div></div>
            <div className="admin-metric-note"><span aria-hidden="true">✦</span><p>Every request is reviewed in four clear groups, with supporting documents close at hand.</p></div>
          </section>
        )}

        <nav className="admin-tabs" role="tablist" aria-label="Admin dashboard sections">
          {TABS.map((tab) => (
            <button
              type="button"
              role="tab"
              id={`admin-tab-${tab.id}`}
              aria-controls="admin-tab-panel"
              aria-selected={activeTab === tab.id}
              className={`admin-tab${activeTab === tab.id ? " is-active" : ""}`}
              key={tab.id}
              onClick={() => handleTabChange(tab.id)}
            >
              {tab.id === "all" ? <span className="admin-tab-icon" aria-hidden="true">▤</span> : null}
              {tab.id === "pending" ? <span className="admin-tab-icon" aria-hidden="true">◷</span> : null}
              {tab.id === "users" ? <span className="admin-tab-icon" aria-hidden="true">＋</span> : null}
              {tab.id === "rules" ? <span className="admin-tab-icon" aria-hidden="true">✓</span> : null}
              {tab.label}
              {tab.id === "pending" && !loading && <span className="admin-tab-count">{pendingCount}</span>}
            </button>
          ))}
        </nav>

        <div className="admin-tab-panel" id="admin-tab-panel" role="tabpanel" aria-labelledby={`admin-tab-${activeTab}`}>
          {(activeTab === "all" || activeTab === "pending") && renderRequestWorkspace()}
          {activeTab === "users" && renderUserCreation()}
          {activeTab === "rules" && renderApprovalRules()}
        </div>
      </main>

      {documentPreview && (
        <div className="admin-document-modal" role="presentation" onMouseDown={(event) => {
          if (event.target === event.currentTarget) setDocumentPreview(null);
        }}>
          <section className="admin-document-dialog" ref={documentDialogRef} role="dialog" aria-modal="true" aria-labelledby="admin-document-title" tabIndex={-1}>
            <header><div><span className="admin-section-kicker">REQUEST #{getRequestId(selectedRequest)}</span><h2 id="admin-document-title">{documentPreview.type === "PAN" ? "PAN document" : "Bank document"}</h2></div><button type="button" onClick={() => setDocumentPreview(null)} aria-label="Close document preview">×</button></header>
            <iframe title={documentPreview.type === "PAN" ? "PAN document preview" : "Bank document preview"} src={documentPreview.url} />
            <footer><a href={documentPreview.url} target="_blank" rel="noreferrer">Open in new tab</a><button type="button" onClick={() => setDocumentPreview(null)}>Close preview</button></footer>
          </section>
        </div>
      )}
    </div>
  );
};

export default AdminDashboard;

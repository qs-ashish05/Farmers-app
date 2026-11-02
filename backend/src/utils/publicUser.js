function publicUser(user) {
  if (!user) return null;
  return {
    id: user._id,
    role: user.role,
    farmerId: user.farmerId || null,
    name: user.name,
    email: user.email,
    phone: user.phone,
    panNumber: user.panNumber,
    panDocumentUrl: user.panDocumentUrl,
    address: user.address,
    bank: user.bank
      ? {
          accountNumber: user.bank.accountNumber
            ? `XXXXXX${String(user.bank.accountNumber).slice(-4)}`
            : undefined,
          ifsc: user.bank.ifsc,
          bankName: user.bank.bankName,
          bankCity: user.bank.bankCity,
          branch: user.bank.branch,
          cancelledChequeUrl: user.bank.cancelledChequeUrl,
        }
      : undefined,
    registrationRequestId: user.registrationRequestId,
    registrationStatus: user.registrationStatus,
    rejectionReason: user.rejectionReason,
    emailVerified: user.emailVerified,
    phoneVerified: user.phoneVerified,
    gstin: user.gstin,
    createdAt: user.createdAt,
  };
}

function fileUrl(filename) {
  if (!filename) return "";
  const base = process.env.API_URL || "http://localhost:5000";
  return `${base}/uploads/${filename}`;
}

export { publicUser, fileUrl };

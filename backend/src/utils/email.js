import nodemailer from "nodemailer";

function getTransport() {
  if (!process.env.SMTP_HOST || !process.env.SMTP_USER) {
    return null;
  }
  return nodemailer.createTransport({
    host: process.env.SMTP_HOST,
    port: Number(process.env.SMTP_PORT || 587),
    secure: Number(process.env.SMTP_PORT) === 465,
    auth: {
      user: process.env.SMTP_USER,
      pass: process.env.SMTP_PASS,
    },
  });
}

async function sendMail({ to, subject, html, text }) {
  const from = process.env.MAIL_FROM || "Kisan Haat <noreply@kisanhaat.in>";
  const transport = getTransport();
  if (!transport) {
    console.log("[sandbox email]", { to, subject, text: text || html });
    return { sandbox: true };
  }
  await transport.sendMail({ from, to, subject, html, text });
  return { sandbox: false };
}

async function sendRejectionEmail(user, reason) {
  return sendMail({
    to: user.email,
    subject: `Kisan Haat — registration ${user.registrationRequestId} needs changes`,
    text: `Namaste ${user.name},\n\nYour farmer registration (${user.registrationRequestId}) was not approved.\nReason: ${reason || "Documents or details need correction."}\n\nPlease edit and resubmit the form using the same registration request ID.\n\nKisan Haat`,
  });
}

async function sendApprovalEmail(user, tempPassword) {
  return sendMail({
    to: user.email,
    subject: `Kisan Haat — Farmer ID ${user.farmerId} is ready`,
    text: `Namaste ${user.name},\n\nYour registration is approved.\n\nFarmer ID: ${user.farmerId}\nTemporary password: ${tempPassword}\n\nLog in at ${process.env.CLIENT_URL || "http://localhost:5173"}/login and change this password after first login.\n\nKisan Haat`,
  });
}

async function sendOtpEmail(email, code) {
  return sendMail({
    to: email,
    subject: "Kisan Haat — email OTP",
    text: `Your Kisan Haat verification OTP is ${code}. It is valid for 5 minutes.`,
  });
}

export {
  sendMail,
  sendRejectionEmail,
  sendApprovalEmail,
  sendOtpEmail,
};

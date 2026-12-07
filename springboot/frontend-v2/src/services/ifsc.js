const IFSC_PATTERN = /^[A-Z]{4}0[A-Z0-9]{6}$/;

export const lookupIfsc = async (ifscCode, fetcher = fetch) => {
  const normalizedCode = ifscCode.trim().toUpperCase();
  if (!IFSC_PATTERN.test(normalizedCode)) {
    throw new Error("Enter a valid 11-character IFSC code.");
  }

  let response;
  try {
    response = await fetcher(`https://ifsc.razorpay.com/${encodeURIComponent(normalizedCode)}`);
  } catch {
    throw new Error("Could not reach IFSC verification. Try again before submitting.");
  }

  if (response.status === 404) {
    throw new Error("This IFSC code was not found. Check the code and try again.");
  }
  if (!response.ok) {
    throw new Error("IFSC verification is temporarily unavailable. Try again shortly.");
  }

  let details;
  try {
    details = await response.json();
  } catch {
    throw new Error("The IFSC service returned an unreadable response.");
  }

  if (
    !details ||
    typeof details.IFSC !== "string" ||
    details.IFSC.toUpperCase() !== normalizedCode ||
    typeof details.BANK !== "string" ||
    typeof details.CITY !== "string" ||
    !details.BANK.trim() ||
    !details.CITY.trim()
  ) {
    throw new Error("The IFSC service could not confirm the bank and city for this code.");
  }

  return {
    IFSC: normalizedCode,
    BANK: details.BANK,
    CITY: details.CITY,
  };
};
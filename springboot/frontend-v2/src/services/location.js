const LOCATION_API_BASE = "/location-api";

const getLocationList = async (path, signal) => {
  const response = await fetch(`${LOCATION_API_BASE}${path}`, { signal });
  if (!response.ok) {
    throw new Error(`Could not load location options (HTTP ${response.status}).`);
  }

  const items = await response.json();
  if (!Array.isArray(items)) {
    throw new Error("The location service returned an invalid response.");
  }

  return items;
};

export const getLocationStates = (signal) => getLocationList("/api/v1/stateList", signal);

export const getLocationDistricts = (state, signal) => (
  getLocationList(`/api/v1/district/${encodeURIComponent(state)}`, signal)
);

export const getLocationCities = (district, signal) => (
  getLocationList(`/api/v1/city/${encodeURIComponent(district)}`, signal)
);

export const getLocationPincodes = (city, signal) => (
  getLocationList(`/api/v1/pincode/${encodeURIComponent(city)}`, signal)
);
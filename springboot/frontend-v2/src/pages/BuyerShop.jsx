import { useCallback, useEffect, useRef, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
// import "../css/BuyerShop.css";
import "../css/BuyerShop.css"
import {
  cancelBuyerOrder,
  changePassword,
  checkoutShoppingCart,
  getBuyerOrders,
  getBuyerProfile,
  getBuyerCatalogProducts,
  getCatalogFilters,
  getProductImage,
  getProductImages,
  getShoppingCart,
  removeShoppingCartItem,
  searchProductCatalog,
  setShoppingCartQuantity,
  updateBuyerAddress,
  verifyBuyerCheckoutPayment,
} from "../services/api";
import { searchBuyerCatalog } from "../services/BuyerShop";
import { getLocationCities, getLocationDistricts, getLocationPincodes, getLocationStates } from "../services/location";

const PAGE_SIZE = 20;
const RAZORPAY_CHECKOUT_SCRIPT = "https://checkout.razorpay.com/v1/checkout.js";
const EMPTY_FILTERS = {
  search: "",
  category: "",
  type: "",
  city: "",
  state: "",
  pincode: "",
  minPrice: "",
  maxPrice: "",
  inStock: false,
  nearMe: false,
  sortBy: "updatedAt",
  sortDirection: "desc",
};

const money = (amount) => `₹${Number(amount || 0).toFixed(2)}`;
const hasCompleteDeliveryAddress = (address) => [
  address?.addressLine1,
  address?.city,
  address?.state,
  address?.pincode,
].every((value) => String(value || "").trim());

const toAddressForm = (address = {}) => ({
  addressLine1: address.addressLine1 || "",
  addressLine2: address.addressLine2 || "",
  city: address.city || "",
  state: address.state || "",
  pincode: address.pincode || "",
});

const ClearFiltersButton = ({ onClick, showLabel = false, className = "" }) => (
  <button
    type="button"
    className={`buyer-clear-filter-button${className ? ` ${className}` : ""}`}
    onClick={onClick}
    aria-label="Clear all filters"
    title="Clear all filters"
  >
    <span className="buyer-clear-filter-icon" aria-hidden="true">×</span>
    {showLabel && <span>Clear filters</span>}
  </button>
);

const BuyerShop = () => {
  const navigate = useNavigate();
  const role = localStorage.getItem("userRole");
  const userId = localStorage.getItem("userId") || "Customer";
  const pendingCheckoutStorageKey = `buyer-pending-checkout:${userId}`;
  const [activeView, setActiveView] = useState("shop");
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const [filterOptions, setFilterOptions] = useState({ categories: [], productTypes: [], cities: [], states: [] });
  const [catalog, setCatalog] = useState({ products: [], page: 0, totalPages: 0, totalElements: 0, hasNext: false });
  const [cart, setCart] = useState({ items: [], totalAmount: 0 });
  const [orders, setOrders] = useState([]);
  const [productImages, setProductImages] = useState({});
  const [imageViewer, setImageViewer] = useState(null);
  const [quantityInputs, setQuantityInputs] = useState({});
  const [loading, setLoading] = useState(false);
  const [checkoutLoading, setCheckoutLoading] = useState(false);
  const [busyProduct, setBusyProduct] = useState(null);
  const [busyOrder, setBusyOrder] = useState(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [filtersOpen, setFiltersOpen] = useState(true);
  const [profileOpen, setProfileOpen] = useState(false);
  const [profile, setProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(false);
  const [profileError, setProfileError] = useState("");
  const [profileAction, setProfileAction] = useState("");
  const [passwordForm, setPasswordForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [passwordLoading, setPasswordLoading] = useState(false);
  const [passwordError, setPasswordError] = useState("");
  const [passwordNotice, setPasswordNotice] = useState("");
  const [addressForm, setAddressForm] = useState({ addressLine1: "", addressLine2: "", city: "", state: "", pincode: "" });
  const [addressLoading, setAddressLoading] = useState(false);
  const [addressError, setAddressError] = useState("");
  const [addressNotice, setAddressNotice] = useState("");
  const [addressLocationOptions, setAddressLocationOptions] = useState({ states: [], districts: [], cities: [], pincodes: [] });
  const [addressSelectedDistrict, setAddressSelectedDistrict] = useState("");
  const [addressSelectedCity, setAddressSelectedCity] = useState("");
  const [addressIsOtherCity, setAddressIsOtherCity] = useState(false);
  const [addressIsOtherPincode, setAddressIsOtherPincode] = useState(false);
  const [addressLocationLoading, setAddressLocationLoading] = useState({ states: false, districts: false, cities: false, pincodes: false });
  const [addressLocationErrors, setAddressLocationErrors] = useState({ states: "", districts: "", cities: "", pincodes: "" });
  const [addressLocationRetry, setAddressLocationRetry] = useState(0);
  const [pendingCheckout, setPendingCheckout] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem(pendingCheckoutStorageKey) || "null");
    } catch {
      return null;
    }
  });
  const [checkoutDialogOpen, setCheckoutDialogOpen] = useState(false);
  const [checkoutProfileLoading, setCheckoutProfileLoading] = useState(false);
  const [checkoutAddressMode, setCheckoutAddressMode] = useState(false);
  const [checkoutError, setCheckoutError] = useState("");
  const imageUrls = useRef(new Set());
  const filterUpdateTimer = useRef(null);
  const paymentVerificationInProgress = useRef(false);
  const isImageViewerOpen = imageViewer !== null;
  const isAddressEditorActive = profileAction === "address" || (checkoutDialogOpen && checkoutAddressMode);

  const loadRazorpayCheckout = () => {
    if (window.Razorpay) return Promise.resolve();
    return new Promise((resolve, reject) => {
      const existingScript = document.querySelector(`script[src="${RAZORPAY_CHECKOUT_SCRIPT}"]`);
      if (existingScript) {
        if (existingScript.dataset.loaded === "true") {
          resolve();
          return;
        }
        existingScript.addEventListener("load", resolve, { once: true });
        existingScript.addEventListener("error", () => reject(new Error("Could not load Razorpay Checkout.")), { once: true });
        return;
      }
      const script = document.createElement("script");
      script.src = RAZORPAY_CHECKOUT_SCRIPT;
      script.async = true;
      script.onload = () => {
        script.dataset.loaded = "true";
        resolve();
      };
      script.onerror = () => reject(new Error("Could not load Razorpay Checkout. Check your internet connection."));
      document.body.appendChild(script);
    });
  };

  const loadCatalog = useCallback(async (nextFilters, page = 0, useSearch = true) => {
    setLoading(true);
    setError("");
    try {
      const result = useSearch
        ? await searchBuyerCatalog(nextFilters, page, PAGE_SIZE, searchProductCatalog)
        : await getBuyerCatalogProducts();
      const products = Array.isArray(result) ? result : result.products || result.content || [];
      setCatalog({
        products,
        page: Number(result.page ?? page),
        totalPages: Number(result.totalPages ?? (products.length ? 1 : 0)),
        totalElements: Number(result.totalElements ?? products.length),
        hasNext: Boolean(result.hasNext),
      });
    } catch (requestError) {
      setError(requestError.message || "Could not load products.");
    } finally {
      setLoading(false);
    }
  }, [setCatalog, setError, setLoading]);

  const loadCart = useCallback(async () => {
    const result = await getShoppingCart();
    setCart(result);
  }, [setCart]);

  const loadOrders = useCallback(async () => {
    const result = await getBuyerOrders();
    setOrders(result);
  }, []);

  useEffect(() => {
    let active = true;
    const loadInitialData = async () => {
      await loadCatalog(EMPTY_FILTERS, 0, false);
      try {
        const [options, cartResult, orderResult] = await Promise.all([
          getCatalogFilters(),
          getShoppingCart(),
          getBuyerOrders(),
        ]);
        if (active) {
          setFilterOptions(options);
          setCart(cartResult);
          setOrders(orderResult);
        }
      } catch (requestError) {
        if (active) setError(requestError.message || "Could not load your shopping account.");
      }
    };
    loadInitialData();
    return () => {
      active = false;
    };
  }, [loadCatalog]);

  useEffect(() => {
    if (!profileOpen) return undefined;
    let active = true;
    getBuyerProfile(userId)
      .then((result) => {
        if (active) {
          setProfile(result);
          setAddressForm({
            addressLine1: result.addressLine1 || "",
            addressLine2: result.addressLine2 || "",
            city: result.city || "",
            state: result.state || "",
            pincode: result.pincode || "",
          });
        }
      })
      .catch((requestError) => {
        if (active) setProfileError(requestError.message || "Could not load your account information.");
      })
      .finally(() => {
        if (active) setProfileLoading(false);
      });
    return () => {
      active = false;
    };
  }, [profileOpen, userId]);

  useEffect(() => {
    if (!isAddressEditorActive) return undefined;
    const controller = new AbortController();
    getLocationStates(controller.signal)
      .then((states) => {
        setAddressLocationOptions((current) => ({ ...current, states }));
        const matchingState = states.find((state) => state.toLowerCase() === String(profile?.state || "").trim().toLowerCase());
        if (matchingState) {
          setAddressForm((current) => ({ ...current, state: matchingState }));
        }
      })
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setAddressLocationOptions((current) => ({ ...current, states: [] }));
          setAddressLocationErrors((current) => ({ ...current, states: locationError.message || "Could not load states." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setAddressLocationLoading((current) => ({ ...current, states: false }));
      });
    return () => controller.abort();
  }, [profile?.state, isAddressEditorActive, addressLocationRetry]);

  useEffect(() => {
    if (!isAddressEditorActive || !addressForm.state) return undefined;
    const controller = new AbortController();
    getLocationDistricts(addressForm.state, controller.signal)
      .then((districts) => setAddressLocationOptions((current) => ({ ...current, districts })))
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setAddressLocationOptions((current) => ({ ...current, districts: [] }));
          setAddressLocationErrors((current) => ({ ...current, districts: locationError.message || "Could not load districts." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setAddressLocationLoading((current) => ({ ...current, districts: false }));
      });
    return () => controller.abort();
  }, [addressForm.state, isAddressEditorActive, addressLocationRetry]);

  useEffect(() => {
    if (!isAddressEditorActive || !addressSelectedDistrict) return undefined;
    const controller = new AbortController();
    getLocationCities(addressSelectedDistrict, controller.signal)
      .then((cities) => setAddressLocationOptions((current) => ({ ...current, cities })))
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setAddressLocationOptions((current) => ({ ...current, cities: [] }));
          setAddressLocationErrors((current) => ({ ...current, cities: locationError.message || "Could not load cities." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setAddressLocationLoading((current) => ({ ...current, cities: false }));
      });
    return () => controller.abort();
  }, [addressSelectedDistrict, isAddressEditorActive, addressLocationRetry]);

  useEffect(() => {
    if (!isAddressEditorActive || !addressSelectedCity || addressIsOtherCity) return undefined;
    const controller = new AbortController();
    getLocationPincodes(addressSelectedCity, controller.signal)
      .then((pincodes) => setAddressLocationOptions((current) => ({ ...current, pincodes })))
      .catch((locationError) => {
        if (!controller.signal.aborted) {
          setAddressLocationOptions((current) => ({ ...current, pincodes: [] }));
          setAddressLocationErrors((current) => ({ ...current, pincodes: locationError.message || "Could not load pincodes." }));
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setAddressLocationLoading((current) => ({ ...current, pincodes: false }));
      });
    return () => controller.abort();
  }, [addressSelectedCity, addressIsOtherCity, isAddressEditorActive, addressLocationRetry]);

  useEffect(() => {
    let active = true;
    const urls = [];
    const currentImageUrls = imageUrls.current;
    const productIds = [...new Set([
      ...catalog.products.map((product) => product.productId),
      ...cart.items.map((item) => item.productId),
    ])];
    const loadImages = async () => {
      const entries = await Promise.all(productIds.map(async (productId) => {
        const createLocalImage = async (imageId) => {
          const imageBlob = await getProductImage(productId, imageId);
          const imageUrl = URL.createObjectURL(imageBlob);
          urls.push(imageUrl);
          return imageUrl;
        };

        try {
          let images;
          try {
            images = await getProductImages(productId);
          } catch {
            // Older products may only have the single-image endpoint.
          }

          if (Array.isArray(images) && images.length > 0) {
            const loadedImages = await Promise.all(images.map(async (image, index) => {
              try {
                return {
                  imageId: image.imageId ?? index,
                  imageUrl: await createLocalImage(image.imageId),
                };
              } catch {
                return null;
              }
            }));
            const availableImages = loadedImages.filter(Boolean);
            if (availableImages.length > 0) return [productId, availableImages];
          }

          return [productId, [{ imageId: "primary", imageUrl: await createLocalImage() }]];
        } catch {
          return [productId, []];
        }
      }));
      if (active) {
        urls.forEach((url) => currentImageUrls.add(url));
        setProductImages(Object.fromEntries(entries));
      } else {
        urls.forEach((url) => URL.revokeObjectURL(url));
      }
    };
    loadImages();
    return () => {
      active = false;
      urls.forEach((url) => {
        URL.revokeObjectURL(url);
        currentImageUrls.delete(url);
      });
    };
  }, [catalog.products, cart.items]);

  useEffect(() => () => {
    imageUrls.current.forEach((url) => URL.revokeObjectURL(url));
    imageUrls.current.clear();
  }, []);

  useEffect(() => () => clearTimeout(filterUpdateTimer.current), []);

  useEffect(() => {
    if (!isImageViewerOpen && !checkoutDialogOpen) return undefined;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, [isImageViewerOpen, checkoutDialogOpen]);

  useEffect(() => {
    if (!checkoutDialogOpen) return undefined;
    const handleCheckoutKeyDown = (event) => {
      if (event.key === "Escape" && !checkoutLoading && !checkoutProfileLoading && !addressLoading) {
        setCheckoutDialogOpen(false);
        setCheckoutAddressMode(false);
        setCheckoutError("");
      }
    };
    document.addEventListener("keydown", handleCheckoutKeyDown);
    return () => document.removeEventListener("keydown", handleCheckoutKeyDown);
  }, [checkoutDialogOpen, checkoutLoading, checkoutProfileLoading, addressLoading]);

  useEffect(() => {
    if (!imageViewer) return undefined;
    const imageCount = productImages[imageViewer.productId]?.length || 0;
    const handleViewerKeyDown = (event) => {
      if (event.key === "Escape") setImageViewer(null);
      if ((event.key === "ArrowRight" || event.key === "ArrowLeft") && imageCount > 1) {
        const direction = event.key === "ArrowRight" ? 1 : -1;
        setImageViewer((current) => current && ({
          ...current,
          imageIndex: (current.imageIndex + direction + imageCount) % imageCount,
        }));
      }
    };
    window.addEventListener("keydown", handleViewerKeyDown);
    return () => window.removeEventListener("keydown", handleViewerKeyDown);
  }, [imageViewer, productImages]);

  if (!localStorage.getItem("token") || role !== "USER") {
    return <Navigate to="/login" replace />;
  }

  const updateFilter = (event) => {
    const { name, value, checked, type } = event.target;
    const updatedFilters = { ...filters, [name]: type === "checkbox" ? checked : value };
    if (name === "nearMe" && checked) {
      updatedFilters.city = "";
      updatedFilters.state = "";
      updatedFilters.pincode = "";
    }
    setFilters(updatedFilters);
    clearTimeout(filterUpdateTimer.current);
    filterUpdateTimer.current = setTimeout(() => {
      loadCatalog(updatedFilters, 0);
      filterUpdateTimer.current = null;
    }, 350);
  };

  const applyFilters = (event) => {
    event.preventDefault();
    const query = { ...filters };
    if (query.nearMe) {
      query.city = "";
      query.state = "";
      query.pincode = "";
    }
    clearTimeout(filterUpdateTimer.current);
    filterUpdateTimer.current = null;
    setFilters(query);
    loadCatalog(query, 0);
  };

  const clearFilters = () => {
    clearTimeout(filterUpdateTimer.current);
    filterUpdateTimer.current = null;
    setFilters(EMPTY_FILTERS);
    loadCatalog(EMPTY_FILTERS, 0, false);
  };

  const changeCartQuantity = async (productId, quantity) => {
    const nextQuantity = Number(quantity);
    if (!Number.isFinite(nextQuantity) || nextQuantity <= 0) {
      setError("Enter a quantity greater than zero.");
      await loadCart();
      return;
    }
    setBusyProduct(productId);
    setError("");
    try {
      setCart(await setShoppingCartQuantity(productId, nextQuantity));
    } catch (requestError) {
      setError(requestError.message || "Could not update the cart.");
      await loadCart();
      return false;
    } finally {
      setBusyProduct(null);
    }
    return true;
  };

  const addToCart = async (product) => {
    const quantity = Number(quantityInputs[product.productId] || 1);
    if (!Number.isFinite(quantity) || quantity <= 0) {
      setError("Enter a quantity greater than zero.");
      return;
    }
    const currentQuantity = Number(cart.items.find((item) => item.productId === product.productId)?.quantity || 0);
    const added = await changeCartQuantity(product.productId, currentQuantity + quantity);
    if (added) setNotice(`${product.name} added to your cart.`);
  };

  const removeFromCart = async (productId) => {
    setBusyProduct(productId);
    setError("");
    try {
      setCart(await removeShoppingCartItem(productId));
    } catch (requestError) {
      setError(requestError.message || "Could not remove this item.");
    } finally {
      setBusyProduct(null);
    }
  };

  const storePendingCheckout = (checkout) => {
    setPendingCheckout(checkout);
    try {
      if (checkout) localStorage.setItem(pendingCheckoutStorageKey, JSON.stringify(checkout));
      else localStorage.removeItem(pendingCheckoutStorageKey);
    } catch {
      // Payment can still complete when browser storage is unavailable.
    }
  };

  const openRazorpayCheckout = async (checkout) => {
    const expiresAt = new Date(checkout.expiresAt).getTime();
    if (Number.isFinite(expiresAt) && expiresAt <= Date.now()) {
      storePendingCheckout(null);
      setCheckoutLoading(false);
      setError("This payment reservation expired. Your cart has been restored; refresh it and try checkout again.");
      loadOrders().catch(() => {});
      loadCart().catch(() => {});
      return;
    }
    await loadRazorpayCheckout();
    if (!window.Razorpay) throw new Error("Razorpay Checkout did not initialize.");
    const razorpayCheckout = new window.Razorpay({
      key: checkout.razorpayKey,
      amount: checkout.amount,
      currency: checkout.currency,
      name: "AMKURA",
      description: "Cart checkout",
      order_id: checkout.razorpayOrderId,
      handler: async (payment) => {
        if (paymentVerificationInProgress.current) return;
        paymentVerificationInProgress.current = true;
        setCheckoutLoading(true);
        setError("");
        try {
          const result = await verifyBuyerCheckoutPayment(checkout.paymentAttemptId, payment);
          storePendingCheckout(null);
          setNotice(result.message || "Payment verified. Your order is confirmed.");
          loadOrders().catch(() => {});
          loadCart().catch(() => {});
        } catch (requestError) {
          setError(requestError.message || "Payment was received but could not be verified. Please refresh your orders before retrying.");
          await loadOrders().catch(() => {});
        } finally {
          paymentVerificationInProgress.current = false;
          setCheckoutLoading(false);
        }
      },
      modal: {
        ondismiss: () => {
          setCheckoutLoading(false);
          setNotice(`Checkout closed. Stock is reserved for up to ${Math.max(1, Math.ceil((new Date(checkout.expiresAt) - Date.now()) / 60000))} more minute(s); unpaid reservations are released automatically.`);
        },
      },
      theme: { color: "#155c4b" },
    });
    razorpayCheckout.on("payment.failed", (event) => {
      setCheckoutLoading(false);
      setError(event.error?.description || "Payment failed. Your reserved stock will be released automatically after the reservation expires.");
      loadOrders().catch(() => {});
    });
    razorpayCheckout.open();
  };

  const openCheckoutDialog = async () => {
    if (!cart.items.length) return;
    setCheckoutDialogOpen(true);
    setCheckoutProfileLoading(true);
    setCheckoutAddressMode(false);
    setCheckoutError("");
    setProfile(null);
    try {
      const currentProfile = await getBuyerProfile(userId);
      setProfile(currentProfile);
      setAddressForm(toAddressForm(currentProfile));
      const needsAddress = !hasCompleteDeliveryAddress(currentProfile);
      if (needsAddress) {
        setAddressLocationOptions({ states: [], districts: [], cities: [], pincodes: [] });
        setAddressSelectedDistrict("");
        setAddressSelectedCity("");
        setAddressIsOtherCity(false);
        setAddressIsOtherPincode(false);
        setAddressLocationLoading({ states: true, districts: Boolean(currentProfile.state), cities: false, pincodes: false });
        setAddressLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
      }
      setCheckoutAddressMode(needsAddress);
    } catch (requestError) {
      setCheckoutError(requestError.message || "Could not load your saved delivery address.");
    } finally {
      setCheckoutProfileLoading(false);
    }
  };

  const beginCheckoutPayment = async (deliveryAddress = profile) => {
    if (!cart.items.length) return;
    if (!hasCompleteDeliveryAddress(deliveryAddress)) {
      setCheckoutAddressMode(true);
      setCheckoutError("Add a complete delivery address before continuing to payment.");
      return;
    }
    setCheckoutLoading(true);
    setCheckoutError("");
    setError("");
    setNotice("");
    try {
      await loadRazorpayCheckout();
      if (!window.Razorpay) throw new Error("Razorpay Checkout did not initialize.");
      const checkout = await checkoutShoppingCart();
      storePendingCheckout(checkout);
      setCheckoutDialogOpen(false);
      setCheckoutAddressMode(false);
      setActiveView("orders");
      getShoppingCart().then(setCart).catch(() => {});
      loadOrders().catch(() => {});
      setNotice("Your cart stock is reserved while you complete payment.");
      await openRazorpayCheckout(checkout);
    } catch (requestError) {
      setCheckoutError(requestError.message || "Could not place your order.");
      setCheckoutLoading(false);
    }
  };

  const openCheckoutAddressForm = () => {
    setCheckoutAddressMode(true);
    setAddressError("");
    setAddressNotice("");
    setAddressSelectedDistrict("");
    setAddressSelectedCity("");
    setAddressIsOtherCity(false);
    setAddressIsOtherPincode(false);
    setAddressLocationOptions({ states: [], districts: [], cities: [], pincodes: [] });
    setAddressLocationLoading({ states: true, districts: Boolean(addressForm.state), cities: false, pincodes: false });
    setAddressLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
  };

  const submitCheckoutAddress = async (event) => {
    event.preventDefault();
    setAddressLoading(true);
    setAddressError("");
    setCheckoutError("");
    try {
      const updatedProfile = await updateBuyerAddress(addressForm);
      const savedProfile = { ...profile, ...addressForm, ...updatedProfile };
      setProfile(savedProfile);
      setAddressForm(toAddressForm(savedProfile));
      setAddressNotice("Delivery address saved. Opening secure payment…");
      setCheckoutAddressMode(false);
      await beginCheckoutPayment(savedProfile);
    } catch (requestError) {
      setAddressError(requestError.message || "Could not update your delivery address.");
    } finally {
      setAddressLoading(false);
    }
  };

  const closeCheckoutDialog = () => {
    if (checkoutLoading || checkoutProfileLoading || addressLoading) return;
    setCheckoutDialogOpen(false);
    setCheckoutAddressMode(false);
    setCheckoutError("");
  };

  const resumePayment = async () => {
    if (!pendingCheckout) return;
    setCheckoutLoading(true);
    setError("");
    try {
      await openRazorpayCheckout(pendingCheckout);
    } catch (requestError) {
      setError(requestError.message || "Could not reopen Razorpay Checkout.");
      setCheckoutLoading(false);
    }
  };

  const cancelOrder = async (orderId) => {
    if (!window.confirm("Cancel this order?")) return;
    setBusyOrder(orderId);
    setError("");
    try {
      await cancelBuyerOrder(orderId);
      await loadOrders();
      await loadCart();
      setNotice(`Order #${orderId} cancelled.`);
    } catch (requestError) {
      setError(requestError.message || "Could not cancel this order.");
    } finally {
      setBusyOrder(null);
    }
  };

  const logout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("userRole");
    localStorage.removeItem("userId");
    navigate("/", { replace: true });
  };

  const submitPasswordChange = async (event) => {
    event.preventDefault();
    setPasswordError("");
    setPasswordNotice("");
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordError("The new passwords do not match.");
      return;
    }
    setPasswordLoading(true);
    try {
      const result = await changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      setPasswordNotice(result.message || "Password changed successfully.");
      setPasswordForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
    } catch (requestError) {
      setPasswordError(requestError.message || "Could not change your password.");
    } finally {
      setPasswordLoading(false);
    }
  };

  const updatePasswordField = (event) => {
    const { name, value } = event.target;
    setPasswordForm((current) => ({ ...current, [name]: value }));
  };

  const openProfileAction = (action) => {
    setProfileAction(action);
    setPasswordError("");
    setPasswordNotice("");
    setAddressError("");
    setAddressNotice("");
    setAddressLocationLoading({
      states: action === "address",
      districts: action === "address" && Boolean(addressForm.state),
      cities: false,
      pincodes: false,
    });
    if (action === "address") {
      setAddressSelectedDistrict("");
      setAddressSelectedCity("");
      setAddressIsOtherCity(false);
      setAddressIsOtherPincode(false);
      setAddressLocationOptions((current) => ({ ...current, districts: [], cities: [], pincodes: [] }));
      setAddressLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
    }
  };

  const updateAddressField = (event) => {
    const { name, value } = event.target;
    setAddressForm((current) => ({ ...current, [name]: value }));
  };

  const handleAddressStateChange = (event) => {
    const { value } = event.target;
    setAddressForm((current) => ({ ...current, state: value, city: "", pincode: "" }));
    setAddressSelectedDistrict("");
    setAddressSelectedCity("");
    setAddressIsOtherCity(false);
    setAddressIsOtherPincode(false);
    setAddressLocationOptions((current) => ({ ...current, districts: [], cities: [], pincodes: [] }));
    setAddressLocationLoading((current) => ({ ...current, districts: Boolean(value), cities: false, pincodes: false }));
    setAddressLocationErrors((current) => ({ ...current, districts: "", cities: "", pincodes: "" }));
  };

  const handleAddressDistrictChange = (event) => {
    setAddressSelectedDistrict(event.target.value);
    setAddressSelectedCity("");
    setAddressIsOtherCity(false);
    setAddressIsOtherPincode(false);
    setAddressForm((current) => ({ ...current, city: "", pincode: "" }));
    setAddressLocationOptions((current) => ({ ...current, cities: [], pincodes: [] }));
    setAddressLocationLoading((current) => ({ ...current, cities: Boolean(event.target.value), pincodes: false }));
    setAddressLocationErrors((current) => ({ ...current, cities: "", pincodes: "" }));
  };

  const handleAddressCityChange = (event) => {
    const { value } = event.target;
    const isOther = value === "OTHER";
    setAddressSelectedCity(isOther ? "" : value);
    setAddressIsOtherCity(isOther);
    setAddressIsOtherPincode(isOther);
    setAddressForm((current) => ({ ...current, city: isOther ? "" : value, pincode: "" }));
    setAddressLocationOptions((current) => ({ ...current, pincodes: [] }));
    setAddressLocationLoading((current) => ({ ...current, pincodes: Boolean(value && !isOther) }));
    setAddressLocationErrors((current) => ({ ...current, pincodes: "" }));
  };

  const handleAddressPincodeChange = (event) => {
    const { value } = event.target;
    const isOther = value === "OTHER";
    setAddressIsOtherPincode(isOther);
    setAddressForm((current) => ({ ...current, pincode: isOther ? "" : value }));
  };

  const retryAddressLocationOptions = () => {
    setAddressLocationErrors({ states: "", districts: "", cities: "", pincodes: "" });
    setAddressLocationLoading({
      states: true,
      districts: Boolean(addressForm.state),
      cities: Boolean(addressSelectedDistrict),
      pincodes: Boolean(addressSelectedCity && !addressIsOtherCity),
    });
    setAddressLocationRetry((current) => current + 1);
  };

  const renderAddressFields = () => (
    <>
      <label>Address line 1
        <input name="addressLine1" autoComplete="address-line1" required value={addressForm.addressLine1} onChange={updateAddressField} />
      </label>
      <label>Address line 2
        <input name="addressLine2" autoComplete="address-line2" value={addressForm.addressLine2} onChange={updateAddressField} />
      </label>
      <label>State
        <select name="state" autoComplete="address-level1" required value={addressForm.state} onChange={handleAddressStateChange} disabled={addressLocationLoading.states}>
          <option value=""></option>
          {!addressLocationOptions.states.some((state) => state.toLowerCase() === addressForm.state.toLowerCase()) && addressForm.state && (
            <option value={addressForm.state}>{addressForm.state}</option>
          )}
          {addressLocationOptions.states.map((state) => <option key={state} value={state}>{state}</option>)}
        </select>
        {addressLocationErrors.states && <small className="buyer-profile-error" role="alert">{addressLocationErrors.states}</small>}
      </label>
      <label>District
        <select autoComplete="address-level2" required value={addressSelectedDistrict} onChange={handleAddressDistrictChange} disabled={!addressForm.state || addressLocationLoading.districts}>
          <option value=""></option>
          {addressLocationOptions.districts.map((district) => <option key={district} value={district}>{district}</option>)}
        </select>
        {addressLocationErrors.districts && <small className="buyer-profile-error" role="alert">{addressLocationErrors.districts}</small>}
      </label>
      <label>City
        {addressIsOtherCity ? (
          <input name="city" autoComplete="address-level2" maxLength={100} placeholder="Enter city name" required value={addressForm.city} onChange={updateAddressField} />
        ) : (
          <select autoComplete="address-level2" required value={addressSelectedCity} onChange={handleAddressCityChange} disabled={!addressSelectedDistrict || addressLocationLoading.cities}>
            <option value=""></option>
            {addressLocationOptions.cities.map((city) => <option key={city} value={city}>{city}</option>)}
            <option value="OTHER">Other</option>
          </select>
        )}
        {addressLocationErrors.cities && <small className="buyer-profile-error" role="alert">{addressLocationErrors.cities}</small>}
      </label>
      <label>Pincode
        {addressIsOtherCity || addressIsOtherPincode ? (
          <input name="pincode" inputMode="numeric" autoComplete="postal-code" maxLength={20} placeholder="Enter pincode" required value={addressForm.pincode} onChange={updateAddressField} />
        ) : (
          <select name="pincode" autoComplete="postal-code" required value={addressForm.pincode} onChange={handleAddressPincodeChange} disabled={!addressSelectedCity || addressLocationLoading.pincodes}>
            <option value=""></option>
            {addressLocationOptions.pincodes.map((pincode) => <option key={pincode} value={pincode}>{pincode}</option>)}
            <option value="OTHER">Other</option>
          </select>
        )}
        {addressLocationErrors.pincodes && <small className="buyer-profile-error" role="alert">{addressLocationErrors.pincodes}</small>}
      </label>
      {Object.values(addressLocationErrors).some(Boolean) && (
        <button type="button" className="buyer-link-button" onClick={retryAddressLocationOptions}>Retry location options</button>
      )}
    </>
  );

  const submitAddressEdit = async (event) => {
    event.preventDefault();
    setAddressLoading(true);
    setAddressError("");
    setAddressNotice("");
    try {
      const updatedProfile = await updateBuyerAddress(addressForm);
      setProfile((current) => ({ ...current, ...updatedProfile }));
      setAddressForm({
        addressLine1: updatedProfile.addressLine1 || "",
        addressLine2: updatedProfile.addressLine2 || "",
        city: updatedProfile.city || "",
        state: updatedProfile.state || "",
        pincode: updatedProfile.pincode || "",
      });
      setAddressNotice("Delivery address updated successfully.");
      setProfileAction("");
    } catch (requestError) {
      setAddressError(requestError.message || "Could not update your delivery address.");
    } finally {
      setAddressLoading(false);
    }
  };

  const toggleProfile = () => {
    const shouldOpen = !profileOpen;
    setProfileOpen(shouldOpen);
    if (shouldOpen) {
      setProfileLoading(true);
      setProfileError("");
    }
  };

  const profileAddress = profile
    ? [profile.addressLine1, profile.addressLine2, profile.city, profile.state, profile.pincode].filter(Boolean).join(", ")
    : "";

  return (
    <main className="buyer-shop">
      <header className="buyer-header">
        <Link to="/" className="buyer-brand" aria-label="AMKURA home">
          <img className="amkura-brand-logo" src="/Icon.jpeg" alt="" />
          <span>AMKURA</span>
        </Link>
        <div className="buyer-account">
          <span className="buyer-session-label"><i aria-hidden="true" /> Buyer workspace</span>
          <button
            type="button"
            className="buyer-account-avatar"
            aria-label="View account information"
            aria-expanded={profileOpen}
            onClick={toggleProfile}
          >
            {userId.slice(0, 1).toUpperCase()}
          </button>
          <button type="button" className="buyer-link-button" onClick={logout}>Log out</button>
          {profileOpen && (
            <section className="buyer-profile-popover" aria-label="Account information">
              <div className="buyer-profile-heading">
                <h2>My account</h2>
                <button type="button" className="buyer-link-button" onClick={() => setProfileOpen(false)}>Close</button>
              </div>
              {profileLoading ? <p className="buyer-profile-message">Loading account information…</p> : (
                <>
                  {profileError && <p className="buyer-profile-error" role="alert">{profileError}</p>}
                  {profile && !profileAction && (
                    <>
                      <dl className="buyer-profile-details">
                        <div><dt>Full name</dt><dd>{profile.fullName || "Not provided"}</dd></div>
                        <div><dt>Email</dt><dd>{profile.emailId || userId}</dd></div>
                        <div><dt>Phone</dt><dd>{profile.phoneNumber || "Not provided"}</dd></div>
                        <div className="buyer-profile-address-row">
                          <div className="buyer-profile-address-copy">
                            <dt>Address</dt>
                            <dd>{profileAddress || "Not provided"}</dd>
                          </div>
                          <button
                            type="button"
                            className="buyer-button buyer-button-light buyer-profile-edit-button"
                            onClick={() => openProfileAction("address")}
                          >
                            <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
                              <path d="m14.5 5.5 4 4M4 20l4.4-.9L19 8.5a2.1 2.1 0 0 0-3-3L5.4 16.1 4 20Z" />
                            </svg>
                            Edit address
                          </button>
                        </div>
                      </dl>
                      <div className="buyer-profile-actions">
                        <button
                          type="button"
                          className="buyer-button buyer-button-light"
                          onClick={() => openProfileAction("password")}
                        >
                          Change password
                        </button>
                      </div>
                      {addressNotice && <p className="buyer-profile-success" role="status">{addressNotice}</p>}
                    </>
                  )}
                  {profile && profileAction === "password" && (
                    <form className="buyer-password-form" onSubmit={submitPasswordChange}>
                      <div className="buyer-profile-form-heading">
                        <div>
                          <h3>Change password</h3>
                          <p>Choose a new password to keep your account secure.</p>
                        </div>
                        <button type="button" className="buyer-link-button" onClick={() => setProfileAction("")}>Back to account</button>
                      </div>
                      <label>Current password
                        <input type="password" name="currentPassword" autoComplete="current-password" required value={passwordForm.currentPassword} onChange={updatePasswordField} />
                      </label>
                      <label>New password
                        <input type="password" name="newPassword" autoComplete="new-password" required value={passwordForm.newPassword} onChange={updatePasswordField} />
                      </label>
                      <label>Confirm new password
                        <input type="password" name="confirmPassword" autoComplete="new-password" required value={passwordForm.confirmPassword} onChange={updatePasswordField} />
                      </label>
                      {passwordError && <p className="buyer-profile-error" role="alert">{passwordError}</p>}
                      {passwordNotice && <p className="buyer-profile-success" role="status">{passwordNotice}</p>}
                      <button type="submit" className="buyer-button buyer-button-primary" disabled={passwordLoading}>
                        {passwordLoading ? "Updating…" : "Update password"}
                      </button>
                    </form>
                  )}
                  {profile && profileAction === "address" && (
                    <form className="buyer-password-form buyer-address-form" onSubmit={submitAddressEdit}>
                      <div className="buyer-profile-form-heading">
                        <div>
                          <h3>Edit delivery address</h3>
                          <p>Update where your orders should be delivered.</p>
                        </div>
                        <button type="button" className="buyer-link-button" onClick={() => setProfileAction("")}>Back to account</button>
                      </div>
                      {renderAddressFields()}
                      {addressError && <p className="buyer-profile-error" role="alert">{addressError}</p>}
                      <button type="submit" className="buyer-button buyer-button-primary" disabled={addressLoading}>
                        {addressLoading ? "Saving…" : "Save address"}
                      </button>
                      {addressNotice && <p className="buyer-profile-success" role="status">{addressNotice}</p>}
                    </form>
                  )}
                </>
              )}
            </section>
          )}
        </div>
      </header>

      <section className="buyer-dashboard-toolbar" aria-label="Shop tools">
        <h1>Shop fresh, shop local</h1>
        {activeView === "shop" && (
          <div className="buyer-search-stack">
            {filters.search.trim() && <ClearFiltersButton onClick={clearFilters} className="buyer-search-clear" />}
            <form className="buyer-header-search" onSubmit={applyFilters} role="search">
              <label className="buyer-sr-only" htmlFor="buyer-header-search-input">Search products</label>
              <input
                id="buyer-header-search-input"
                name="search"
                value={filters.search}
                onChange={updateFilter}
                placeholder="Search fresh products..."
              />
              <button type="submit" aria-label="Search products" title="Search products">
                <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
                  <circle cx="10.8" cy="10.8" r="6.8" />
                  <path d="m16 16 4.5 4.5" />
                </svg>
                <span>Search</span>
              </button>
            </form>
          </div>
        )}
      </section>

      <nav className="buyer-nav" aria-label="Shopping sections">
        <button type="button" className={activeView === "shop" ? "is-active" : ""} onClick={() => setActiveView("shop")}>Shop</button>
        <button type="button" className={activeView === "cart" ? "is-active" : ""} onClick={() => {
          setActiveView("cart");
          loadCart().catch((requestError) => setError(requestError.message));
        }}>
          Cart <span className="buyer-count">{cart.items.length}</span>
        </button>
        <button type="button" className={activeView === "orders" ? "is-active" : ""} onClick={() => {
          setActiveView("orders");
          loadOrders().catch((requestError) => setError(requestError.message));
        }}>My orders</button>
      </nav>

      {error && <div className="buyer-alert buyer-alert-error" role="alert">{error}</div>}
      {notice && <div className="buyer-alert buyer-alert-success" role="status">{notice}</div>}

      {activeView === "shop" && (
        <div className={`buyer-market-layout${filtersOpen ? "" : " buyer-market-layout-collapsed"}`}>
          {filtersOpen && (
            <aside className="buyer-filter-sidebar">
              <div className="buyer-filter-heading">
                <h2>Filters</h2>
                <div className="buyer-filter-heading-actions">
                  <ClearFiltersButton onClick={clearFilters} showLabel />
                  <button type="button" className="buyer-link-button" onClick={() => setFiltersOpen(false)}>Hide</button>
                </div>
              </div>
              <form className="buyer-filters" onSubmit={applyFilters}>
                <label>Category
                  <select name="category" value={filters.category} onChange={updateFilter}>
                    <option value="">All categories</option>
                    {filterOptions.categories.map((category) => <option key={category} value={category}>{category}</option>)}
                  </select>
                </label>
                <label>Type
                  <select name="type" value={filters.type} onChange={updateFilter}>
                    <option value="">All types</option>
                    {filterOptions.productTypes.map((type) => <option key={type} value={type}>{type}</option>)}
                  </select>
                </label>
                <label>City
                  <select name="city" value={filters.city} onChange={updateFilter} disabled={filters.nearMe}>
                    <option value="">Any city</option>
                    {filterOptions.cities.map((city) => <option key={city} value={city}>{city}</option>)}
                  </select>
                </label>
                <label>State
                  <select name="state" value={filters.state} onChange={updateFilter} disabled={filters.nearMe}>
                    <option value="">Any state</option>
                    {filterOptions.states.map((state) => <option key={state} value={state}>{state}</option>)}
                  </select>
                </label>
                <label>Pincode
                  <input name="pincode" value={filters.pincode} onChange={updateFilter} placeholder="Optional" disabled={filters.nearMe} />
                </label>
                <label>Min price
                  <input name="minPrice" type="number" min="0" step="0.01" value={filters.minPrice} onChange={updateFilter} placeholder="₹0" />
                </label>
                <label>Max price
                  <input name="maxPrice" type="number" min="0" step="0.01" value={filters.maxPrice} onChange={updateFilter} placeholder="No limit" />
                </label>
                <label>Sort by
                  <select name="sortBy" value={filters.sortBy} onChange={updateFilter}>
                    <option value="updatedAt">Recently updated</option>
                    <option value="name">Name</option>
                    <option value="price">Price</option>
                    <option value="category">Category</option>
                    <option value="type">Type</option>
                    <option value="createdAt">Date added</option>
                  </select>
                </label>
                <label>Order
                  <select name="sortDirection" value={filters.sortDirection} onChange={updateFilter}>
                    <option value="desc">Newest / high to low</option>
                    <option value="asc">Oldest / low to high</option>
                  </select>
                </label>
                <label className="buyer-checkbox"><input type="checkbox" name="inStock" checked={filters.inStock} onChange={updateFilter} /> In stock only</label>
                <label className="buyer-checkbox buyer-nearby"><input type="checkbox" name="nearMe" checked={filters.nearMe} onChange={updateFilter} /> Near my saved address <span>(city and state)</span></label>
              </form>
            </aside>
          )}

          <div className="buyer-market-main">
            {!filtersOpen && <button type="button" className="buyer-button buyer-button-light buyer-show-filters" onClick={() => setFiltersOpen(true)}>Show filters</button>}
            <section className="buyer-catalog" aria-live="polite">
              <div className="buyer-section-heading">
                <div><h2>Products</h2><p>{catalog.totalElements || 0} items available</p></div>
              </div>
              {loading ? <p className="buyer-empty">Loading products…</p> : catalog.products.length === 0 ? (
                <p className="buyer-empty">No products match these filters. Try changing your search.</p>
              ) : (
                <div className="buyer-product-grid">
                  {catalog.products.map((product) => {
                    const isOwnProduct = product.ownerUserId === userId;
                    return (
                      <article className="buyer-product-card" key={product.productId}>
                        <div className={`buyer-product-photo${productImages[product.productId]?.length ? " buyer-product-gallery" : ""}`}>
                          {productImages[product.productId]?.length ? productImages[product.productId].map((image, index, images) => {
                            const photoOffset = index - (images.length - 1) / 2;
                            return (
                              <button
                                type="button"
                                className="buyer-product-image-button"
                                key={image.imageId}
                                style={{
                                  "--photo-offset": photoOffset,
                                  zIndex: Math.round(20 - Math.abs(photoOffset)),
                                }}
                                onClick={() => setImageViewer({
                                  productId: product.productId,
                                  productName: product.name,
                                  imageIndex: index,
                                })}
                                aria-label={`View photo ${index + 1} of ${product.name}`}
                              >
                                <img src={image.imageUrl} alt={`${product.name}, photo ${index + 1}`} />
                              </button>
                            );
                          }) : <span>No photo</span>}
                        </div>
                        <div className="buyer-product-content">
                          <div className="buyer-product-kicker">{product.category || "Farm product"}{product.productType ? ` · ${product.productType}` : ""}</div>
                          <h3>{product.name}</h3>
                          <p className="buyer-product-description">{product.description || "Freshly listed by a local farmer."}</p>
                          <p className="buyer-product-place">{[product.sellerCity, product.sellerState].filter(Boolean).join(", ") || "Local seller"}</p>
                          <div className="buyer-product-price-row">
                            <strong>{money(product.price)} <small>/ {product.unit || "unit"}</small></strong>
                            <span>{Number(product.quantity)} {product.unit || "available"}</span>
                          </div>
                          <div className="buyer-add-row">
                            <input
                              type="number"
                              min="0.001"
                              step="0.001"
                              aria-label={`Quantity of ${product.name}`}
                              value={quantityInputs[product.productId] ?? "1"}
                              onChange={(event) => setQuantityInputs((current) => ({ ...current, [product.productId]: event.target.value }))}
                            />
                            <button
                              type="button"
                              className="buyer-button buyer-button-primary"
                              disabled={isOwnProduct || Number(product.quantity) <= 0 || busyProduct === product.productId}
                              onClick={() => addToCart(product)}
                            >
                              {isOwnProduct ? "Your listing" : busyProduct === product.productId ? "Adding…" : "Add to cart"}
                            </button>
                          </div>
                        </div>
                      </article>
                    );
                  })}
                </div>
              )}
              {catalog.totalPages > 1 && (
                <div className="buyer-pagination">
                  <button className="buyer-button buyer-button-light" type="button" disabled={loading || catalog.page <= 0} onClick={() => loadCatalog(filters, catalog.page - 1)}>Previous</button>
                  <span>Page {catalog.page + 1} of {catalog.totalPages}</span>
                  <button className="buyer-button buyer-button-light" type="button" disabled={loading || !catalog.hasNext} onClick={() => loadCatalog(filters, catalog.page + 1)}>Next</button>
                </div>
              )}
            </section>
          </div>
        </div>
      )}

      {activeView === "cart" && (
        <section className="buyer-panel">
          <div className="buyer-section-heading"><div><h2>Your cart</h2><p>Items are grouped into separate orders by seller at checkout.</p></div></div>
          {cart.items.length === 0 ? <p className="buyer-empty">Your cart is empty. Browse the marketplace to find something fresh.</p> : (
            <>
              <div className="buyer-cart-list">
                {cart.items.map((item) => (
                  <article className="buyer-cart-item" key={item.productId}>
                    <div className="buyer-cart-item-photo">{productImages[item.productId]?.[0]?.imageUrl ? <img src={productImages[item.productId][0].imageUrl} alt="" /> : <span>Farm</span>}</div>
                    <div className="buyer-cart-item-info"><h3>{item.productName}</h3><p>{money(item.unitPrice)} / {item.unit || "unit"}</p></div>
                    <label className="buyer-cart-quantity">Quantity
                      <input type="number" min="0.001" step="0.001" value={item.quantity} disabled={busyProduct === item.productId} onChange={(event) => {
                        const value = event.target.value;
                        setCart((current) => ({ ...current, items: current.items.map((line) => line.productId === item.productId ? { ...line, quantity: value } : line) }));
                      }} onBlur={(event) => changeCartQuantity(item.productId, event.target.value)} />
                    </label>
                    <strong className="buyer-cart-line-total">{money(item.lineTotal)}</strong>
                    <button className="buyer-link-button buyer-remove" type="button" disabled={busyProduct === item.productId} onClick={() => removeFromCart(item.productId)}>Remove</button>
                  </article>
                ))}
              </div>
              <div className="buyer-cart-summary">
                <p><span>Subtotal</span><strong>{money(cart.totalAmount)}</strong></p>
                <p className="buyer-payment-note">Stock is reserved for 10 minutes during Razorpay test-mode checkout. Payment is verified by the backend.</p>
                <button type="button" className="buyer-button buyer-button-primary" disabled={checkoutLoading || checkoutProfileLoading} onClick={openCheckoutDialog}>{checkoutLoading ? "Opening secure checkout…" : "Continue to checkout"}</button>
              </div>
            </>
          )}
        </section>
      )}

      {activeView === "orders" && (
        <section className="buyer-panel">
          <div className="buyer-section-heading"><div><h2>My orders</h2><p>Track fulfillment and review your order details.</p></div><button type="button" className="buyer-button buyer-button-light" onClick={() => loadOrders().catch((requestError) => setError(requestError.message))}>Refresh</button></div>
          <p className="buyer-payment-note buyer-orders-note">Only verified payments are sent to sellers. Pending reservations expire automatically if payment is not completed.</p>
          {pendingCheckout && <div className="buyer-payment-note buyer-orders-note"><p>Payment is still pending for this checkout.</p><button type="button" className="buyer-button buyer-button-primary" disabled={checkoutLoading} onClick={resumePayment}>{checkoutLoading ? "Opening secure checkout…" : "Resume Razorpay checkout"}</button></div>}
          {orders.length === 0 ? <p className="buyer-empty">No orders yet. Your placed orders will show here.</p> : (
            <div className="buyer-orders-list">
              {orders.map((order) => (
                <article className="buyer-order-card" key={order.orderId}>
                  <header className="buyer-order-header">
                    <div><h3>Order #{order.orderId}</h3><p>{order.createdAt ? new Date(order.createdAt).toLocaleString() : ""}</p></div>
                    <div className="buyer-order-status"><span className={`buyer-status buyer-status-${String(order.status).toLowerCase()}`}>{order.status}</span><span className="buyer-payment-status">{order.paymentStatus}</span></div>
                  </header>
                  <div className="buyer-order-items">
                    {(order.items || []).map((item) => <p key={`${order.orderId}-${item.productId}`}><span>{item.productName} · {item.quantity} {item.unit}</span><strong>{money(item.lineTotal)}</strong></p>)}
                  </div>
                  <div className="buyer-order-footer">
                    <span>Deliver to: {[order.shippingLine1, order.shippingLine2, order.shippingCity, order.shippingState, order.shippingPincode].filter(Boolean).join(", ")}</span>
                    <strong>Total {money(order.totalAmount)}</strong>
                  </div>
                  {order.status === "PLACED" && order.paymentStatus === "PENDING_MANUAL" && <button type="button" className="buyer-button buyer-button-danger" disabled={busyOrder === order.orderId} onClick={() => cancelOrder(order.orderId)}>{busyOrder === order.orderId ? "Cancelling…" : "Cancel order"}</button>}
                  {order.paymentStatus === "PAID" && order.status === "PLACED" && <p className="buyer-payment-note">Paid; waiting for the farmer to confirm this order.</p>}
                </article>
              ))}
            </div>
          )}
        </section>
      )}

      {checkoutDialogOpen && (
        <div
          className="buyer-checkout-backdrop"
          onClick={(event) => {
            if (event.target === event.currentTarget) closeCheckoutDialog();
          }}
        >
          <section
            className="buyer-checkout-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="buyer-checkout-title"
            onClick={(event) => event.stopPropagation()}
          >
            <header className="buyer-checkout-header">
              <div>
                <span className="buyer-checkout-kicker">Before you pay</span>
                <h2 id="buyer-checkout-title">Where should we deliver?</h2>
                <p>Choose your saved address or update it for this delivery.</p>
              </div>
              <button type="button" className="buyer-button buyer-button-light" onClick={closeCheckoutDialog} disabled={checkoutLoading || checkoutProfileLoading || addressLoading}>Close</button>
            </header>

            {checkoutProfileLoading ? (
              <p className="buyer-checkout-message" role="status">Loading your saved address…</p>
            ) : checkoutError && !profile ? (
              <>
                <p className="buyer-profile-error" role="alert">{checkoutError}</p>
                <button type="button" className="buyer-link-button" onClick={openCheckoutDialog}>Try loading address again</button>
              </>
            ) : checkoutAddressMode ? (
              <form className="buyer-password-form buyer-address-form buyer-checkout-address-form" onSubmit={submitCheckoutAddress}>
                <div className="buyer-checkout-form-heading">
                  <div>
                    <h3>{hasCompleteDeliveryAddress(profile) ? "Change delivery address" : "Add delivery address"}</h3>
                    <p>Your address will be saved to your account before payment.</p>
                  </div>
                  {hasCompleteDeliveryAddress(profile) && (
                    <button type="button" className="buyer-link-button" onClick={() => {
                      setCheckoutAddressMode(false);
                      setAddressError("");
                    }}>Back to saved address</button>
                  )}
                </div>
                {renderAddressFields()}
                {addressError && <p className="buyer-profile-error" role="alert">{addressError}</p>}
                <div className="buyer-checkout-actions">
                  <button type="button" className="buyer-button buyer-button-light" onClick={closeCheckoutDialog} disabled={addressLoading}>Cancel</button>
                  <button type="submit" className="buyer-button buyer-button-primary" disabled={addressLoading || checkoutLoading}>
                    {addressLoading ? "Saving address…" : "Save address & continue to payment"}
                  </button>
                </div>
              </form>
            ) : (
              <>
                <article className="buyer-checkout-saved-address">
                  <span className="buyer-checkout-address-icon" aria-hidden="true">⌖</span>
                  <div>
                    <strong>Saved delivery address</strong>
                    <p>{profileAddress}</p>
                  </div>
                  <span className="buyer-checkout-saved-badge">On file</span>
                </article>
                <div className="buyer-checkout-summary">
                  <span>{cart.items.length} {cart.items.length === 1 ? "item" : "items"}</span>
                  <strong>{money(cart.totalAmount)}</strong>
                </div>
                {checkoutError && <p className="buyer-profile-error" role="alert">{checkoutError}</p>}
                <div className="buyer-checkout-actions">
                  <button type="button" className="buyer-button buyer-button-light" onClick={openCheckoutAddressForm}>Change address</button>
                  <button type="button" className="buyer-button buyer-button-primary" disabled={checkoutLoading} onClick={() => beginCheckoutPayment(profile)}>
                    {checkoutLoading ? "Opening secure checkout…" : "Deliver here & pay"}
                  </button>
                </div>
              </>
            )}
            {checkoutAddressMode && checkoutError && <p className="buyer-profile-error" role="alert">{checkoutError}</p>}
          </section>
        </div>
      )}

      {imageViewer && productImages[imageViewer.productId]?.length > 0 && (
        <div className="buyer-image-viewer-backdrop" onClick={() => setImageViewer(null)}>
          <section
            className="buyer-image-viewer"
            role="dialog"
            aria-modal="true"
            aria-labelledby="buyer-image-viewer-title"
            onClick={(event) => event.stopPropagation()}
          >
            <header className="buyer-image-viewer-header">
              <div>
                <h2 id="buyer-image-viewer-title">{imageViewer.productName} photos</h2>
                <p>Photo {imageViewer.imageIndex + 1} of {productImages[imageViewer.productId].length}</p>
              </div>
              <button type="button" className="buyer-button buyer-button-light" onClick={() => setImageViewer(null)} aria-label="Close photo viewer">Close</button>
            </header>
            <div className="buyer-product-gallery buyer-image-viewer-gallery" aria-label={`${imageViewer.productName} photos`}>
              {productImages[imageViewer.productId].length > 1 && (
                <>
                  <button
                    type="button"
                    className="buyer-image-viewer-side-control buyer-image-viewer-side-control-left"
                    onClick={() => setImageViewer((current) => ({
                      ...current,
                      imageIndex: (current.imageIndex - 1 + productImages[current.productId].length) % productImages[current.productId].length,
                    }))}
                    aria-label="Show previous photo"
                    title="Previous photo"
                  />
                  <button
                    type="button"
                    className="buyer-image-viewer-side-control buyer-image-viewer-side-control-right"
                    onClick={() => setImageViewer((current) => ({
                      ...current,
                      imageIndex: (current.imageIndex + 1) % productImages[current.productId].length,
                    }))}
                    aria-label="Show next photo"
                    title="Next photo"
                  />
                </>
              )}
              {productImages[imageViewer.productId].map((image, index, images) => {
                const photoOffset = index - (images.length - 1) / 2;
                const isSelected = index === imageViewer.imageIndex;
                return (
                  <button
                    type="button"
                    className={`buyer-product-image-button${isSelected ? " is-selected" : ""}`}
                    key={image.imageId}
                    style={{
                      "--photo-offset": photoOffset,
                      zIndex: isSelected ? 30 : Math.round(20 - Math.abs(photoOffset)),
                    }}
                    onClick={() => setImageViewer((current) => ({ ...current, imageIndex: index }))}
                    aria-label={`Show photo ${index + 1} of ${images.length}`}
                    aria-pressed={isSelected}
                  >
                    <img src={image.imageUrl} alt={`${imageViewer.productName}, photo ${index + 1}`} />
                  </button>
                );
              })}
            </div>
            <p className="buyer-image-viewer-hint">Click either side of the photos to browse, or select a photo to bring it to the front.</p>
          </section>
        </div>
      )}
    </main>
  );
};

export default BuyerShop;
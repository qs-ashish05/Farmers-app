import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
  addProductImages,
  changePassword,
  createProduct,
  getFarmerProfile,
  getProductImage,
  getProductImages,
  getProducts,
  updateProduct,
} from "../services/api";
import { getFarmerSales } from "../services/orderService";

const MAX_IMAGE_SIZE = 3 * 1024 * 1024;
const ALLOWED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
const EMPTY_FORM = { name: "", description: "", category: "", price: "", quantity: "", unit: "Kg" };

const formatCurrency = (amount) => {
  if (amount === null || amount === undefined || amount === "") return "—";
  const numericAmount = Number(amount);
  return Number.isFinite(numericAmount)
    ? new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(numericAmount)
    : "—";
};

const formatQuantity = (quantity) => {
  if (quantity === null || quantity === undefined || quantity === "") return "—";
  const numericQuantity = Number(quantity);
  return Number.isFinite(numericQuantity)
    ? new Intl.NumberFormat("en-IN", { maximumFractionDigits: 2 }).format(numericQuantity)
    : quantity;
};

const formatDateTime = (dateTime) => {
  if (!dateTime) return "—";
  const date = new Date(dateTime);
  return Number.isNaN(date.getTime()) ? dateTime : date.toLocaleString();
};

const escapeCsvCell = (value) => {
  const text = value === null || value === undefined ? "" : String(value);
  const safeText = /^[\t\r=+\-@]/.test(text) ? `'${text}` : text;
  return `"${safeText.replace(/"/g, '""')}"`;
};

const formatAddress = (address) => {
  if (!address) return "Address not provided";
  return [address.line1, address.line2, address.city, address.state, address.pincode]
    .filter(Boolean)
    .join(", ") || "Address not provided";
};

const getAdjacentImageIndex = (gallery, currentIndex, direction) => {
  const currentImage = gallery[currentIndex];
  if (!currentImage) return currentIndex;

  const productImages = gallery.filter((image) => image.productId === currentImage.productId);
  const productImageIndex = productImages.findIndex((image) => image.imageId === currentImage.imageId);
  const nextImage = productImages[(productImageIndex + direction + productImages.length) % productImages.length];
  return gallery.findIndex((image) => image.productId === nextImage.productId && image.imageId === nextImage.imageId);
};

const FarmerDashboard = () => {
  const navigate = useNavigate();
  const role = localStorage.getItem("userRole");
  const userId = localStorage.getItem("userId") || "Farmer";
  const [profile, setProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(role === "FARMER");
  const [profileError, setProfileError] = useState("");
  const firstName = profile?.fullName?.trim().split(/\s+/)[0] || userId;
  const [form, setForm] = useState(EMPTY_FORM);
  const [selectedImages, setSelectedImages] = useState([]);
  const [products, setProducts] = useState([]);
  const [editingProductId, setEditingProductId] = useState(null);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [saving, setSaving] = useState(false);
  const [loadingProducts, setLoadingProducts] = useState(role === "FARMER");
  const [productsError, setProductsError] = useState("");
  const [salesOrders, setSalesOrders] = useState([]);
  const [loadingSales, setLoadingSales] = useState(false);
  const [salesError, setSalesError] = useState("");
  const [selectedSaleOrder, setSelectedSaleOrder] = useState(null);
  const [salesRefreshKey, setSalesRefreshKey] = useState(0);
  const [salesDateRangeDraft, setSalesDateRangeDraft] = useState({ from: "", to: "" });
  const [salesDateRange, setSalesDateRange] = useState({ from: "", to: "" });
  const [viewingImageIndex, setViewingImageIndex] = useState(null);
  const [addingImagesProductId, setAddingImagesProductId] = useState(null);
  const [imageUploadFeedback, setImageUploadFeedback] = useState({});
  const [profileOpen, setProfileOpen] = useState(false);
  const [passwordForm, setPasswordForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordError, setPasswordError] = useState("");
  const [passwordSuccess, setPasswordSuccess] = useState("");
  const [passwordFormOpen, setPasswordFormOpen] = useState(false);
  const [activeProductView, setActiveProductView] = useState("existing");
  const imageInput = useRef(null);
  const profileWrap = useRef(null);
  const productList = useRef(null);
  const imageUrls = useRef(new Set());
  const [canScrollProductsBack, setCanScrollProductsBack] = useState(false);
  const [canScrollProductsForward, setCanScrollProductsForward] = useState(false);
  const loadProfile = useCallback(async () => {
    try {
      setProfile(await getFarmerProfile());
    } catch (requestError) {
      setProfile(null);
      setProfileError(requestError.message || "Could not load your profile.");
    } finally {
      setProfileLoading(false);
    }
  }, []);
  const imageGallery = useMemo(() => products.flatMap((product) => (product.localImages || []).map((image) => ({
    ...image,
    productId: product.productId,
    productName: product.name,
  }))), [products]);
  const salesRows = useMemo(() => salesOrders.flatMap((order) => (
    Array.isArray(order.items) ? order.items : []
  ).map((item, index) => ({
    order,
    item,
    rowKey: `${order.orderId}-${item.productId ?? "item"}-${index}`,
  }))), [salesOrders]);
  const filteredSalesRows = useMemo(() => salesRows.filter(({ order }) => {
    if (!salesDateRange.from && !salesDateRange.to) return true;
    if (!order.createdAt) return false;

    const orderDate = new Date(order.createdAt);
    if (Number.isNaN(orderDate.getTime())) return false;

    const fromDate = salesDateRange.from ? new Date(`${salesDateRange.from}T00:00:00`) : null;
    const toDate = salesDateRange.to ? new Date(`${salesDateRange.to}T23:59:59.999`) : null;
    return (!fromDate || orderDate >= fromDate) && (!toDate || orderDate <= toDate);
  }), [salesDateRange, salesRows]);
  const totalSalesAmount = useMemo(() => salesRows.reduce(
    (total, { item }) => total + (Number(item.lineTotal) || 0),
    0,
  ), [salesRows]);
  const filteredSalesAmount = useMemo(() => filteredSalesRows.reduce(
    (total, { item }) => total + (Number(item.lineTotal) || 0),
    0,
  ), [filteredSalesRows]);
  const activeImage = viewingImageIndex === null ? null : imageGallery[viewingImageIndex] || null;
  const activeProductImages = useMemo(() => activeImage
    ? imageGallery.filter((image) => image.productId === activeImage.productId)
    : [], [activeImage, imageGallery]);
  const activeProductImageIndex = activeImage
    ? activeProductImages.findIndex((image) => image.imageId === activeImage.imageId)
    : -1;

  useEffect(() => {
    if (role !== "FARMER") return undefined;

    let isMounted = true;
    getFarmerProfile()
      .then((farmerProfile) => {
        if (isMounted) setProfile(farmerProfile);
      })
      .catch((requestError) => {
        if (isMounted) {
          setProfile(null);
          setProfileError(requestError.message || "Could not load your profile.");
        }
      })
      .finally(() => {
        if (isMounted) setProfileLoading(false);
      });

    return () => {
      isMounted = false;
    };
  }, [role]);

  useEffect(() => {
    if (role !== "FARMER" || activeProductView !== "orders") return undefined;

    let active = true;
    getFarmerSales(userId)
      .then((orders) => {
        if (active) setSalesOrders(Array.isArray(orders) ? orders : []);
      })
      .catch((requestError) => {
        if (active) setSalesError(requestError.message || "Could not load your sales.");
      })
      .finally(() => {
        if (active) setLoadingSales(false);
      });

    return () => {
      active = false;
    };
  }, [activeProductView, role, salesRefreshKey, userId]);

  useEffect(() => {
    if (!selectedSaleOrder) return undefined;

    const handleKeyDown = (event) => {
      if (event.key === "Escape") setSelectedSaleOrder(null);
    };

    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [selectedSaleOrder]);

  const updateProductCarouselControls = useCallback(() => {
    const list = productList.current;
    if (!list) return;

    const maxScrollLeft = list.scrollWidth - list.clientWidth;
    setCanScrollProductsBack(list.scrollLeft > 1);
    setCanScrollProductsForward(maxScrollLeft > 1 && list.scrollLeft < maxScrollLeft - 1);
  }, []);

  useEffect(() => {
    const list = productList.current;
    if (!list) return undefined;

    updateProductCarouselControls();
    list.addEventListener("scroll", updateProductCarouselControls, { passive: true });
    window.addEventListener("resize", updateProductCarouselControls);
    return () => {
      list.removeEventListener("scroll", updateProductCarouselControls);
      window.removeEventListener("resize", updateProductCarouselControls);
    };
  }, [activeProductView, loadingProducts, products.length, updateProductCarouselControls]);

  useEffect(() => {
    if (!profileOpen) return undefined;

    const handleOutsidePointerDown = (event) => {
      if (!profileWrap.current?.contains(event.target)) setProfileOpen(false);
    };

    document.addEventListener("pointerdown", handleOutsidePointerDown);
    return () => document.removeEventListener("pointerdown", handleOutsidePointerDown);
  }, [profileOpen]);

  const scrollProducts = (direction) => {
    const list = productList.current;
    if (!list) return;
    list.scrollBy({ left: direction * list.clientWidth, behavior: "smooth" });
  };

  const fetchProducts = useCallback(async () => {
    imageUrls.current.forEach((url) => URL.revokeObjectURL(url));
    imageUrls.current.clear();
    const results = await getProducts();
    return Promise.all(results.map(async (product) => {
      let productImages;
      try {
        productImages = await getProductImages(product.productId);
      } catch {
        try {
          const imageUrl = URL.createObjectURL(await getProductImage(product.productId));
          imageUrls.current.add(imageUrl);
          return { ...product, localImages: [{ imageId: "primary", localImageUrl: imageUrl }] };
        } catch {
          return { ...product, localImages: [] };
        }
      }
      const localImages = await Promise.all(productImages.map(async (image) => {
        try {
          const imageUrl = URL.createObjectURL(await getProductImage(product.productId, image.imageId));
          imageUrls.current.add(imageUrl);
          return { ...image, localImageUrl: imageUrl };
        } catch {
          return null;
        }
      }));
      return { ...product, localImages: localImages.filter(Boolean) };
    }));
  }, []);

  const loadProducts = useCallback(async () => {
    setLoadingProducts(true);
    try {
      setProducts(await fetchProducts());
      setProductsError("");
    } catch (requestError) {
      setProductsError(requestError.message || "Could not load your products.");
    } finally {
      setLoadingProducts(false);
    }
  }, [fetchProducts]);

  useEffect(() => {
    if (role !== "FARMER") {
      return undefined;
    }
    let active = true;
    const loadInitialProducts = async () => {
      try {
        const loadedProducts = await fetchProducts();
        if (active) {
          setProducts(loadedProducts);
          setProductsError("");
        } else {
          loadedProducts.forEach((product) => {
            if (product.localImageUrl) {
              URL.revokeObjectURL(product.localImageUrl);
              imageUrls.current.delete(product.localImageUrl);
            }
          });
        }
      } catch (requestError) {
        if (active) setProductsError(requestError.message || "Could not load your products.");
      } finally {
        if (active) setLoadingProducts(false);
      }
    };
    loadInitialProducts();
    const urlsToRevoke = imageUrls.current;
    return () => {
      active = false;
      urlsToRevoke.forEach((url) => URL.revokeObjectURL(url));
    };
  }, [fetchProducts, role]);

  useEffect(() => {
    if (viewingImageIndex === null) return undefined;
    const handleViewerKeyDown = (event) => {
      if (event.key === "Escape") setViewingImageIndex(null);
      if (event.key === "ArrowRight" && activeProductImages.length > 1) {
        setViewingImageIndex((current) => getAdjacentImageIndex(imageGallery, current, 1));
      }
      if (event.key === "ArrowLeft" && activeProductImages.length > 1) {
        setViewingImageIndex((current) => getAdjacentImageIndex(imageGallery, current, -1));
      }
    };
    window.addEventListener("keydown", handleViewerKeyDown);
    return () => window.removeEventListener("keydown", handleViewerKeyDown);
  }, [viewingImageIndex, imageGallery, activeProductImages.length]);

  const handleChange = (event) => {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  };

  const handleImageChange = (event) => {
    const files = Array.from(event.target.files || []);
    event.target.value = "";
    if (files.length === 0) return;
    const images = editingProductId ? files.slice(0, 1) : [...selectedImages, ...files];
    if (!editingProductId && images.length > 10) {
      setError("A product can have up to 10 photos. Remove a selected photo before adding more.");
      return;
    }
    if (images.some((file) => !ALLOWED_IMAGE_TYPES.includes(file.type))) {
      setError("Choose JPEG, PNG, or WebP images only.");
      return;
    }
    if (images.some((file) => file.size > MAX_IMAGE_SIZE)) {
      setError("Each product image must not exceed 3 MB.");
      return;
    }
    setError("");
    setSelectedImages(images);
  };

  const handleRemoveSelectedImage = (imageIndex) => {
    setSelectedImages((current) => current.filter((_, index) => index !== imageIndex));
  };

  const handleAddImages = async (product, event) => {
    const files = Array.from(event.target.files || []);
    event.target.value = "";
    if (files.length === 0) return;
    const setFeedback = (message, isError = false) => {
      setImageUploadFeedback((current) => ({
        ...current,
        [product.productId]: { message, isError },
      }));
    };
    if ((product.localImages?.length || 0) + files.length > 10) {
      setFeedback("A product can have up to 10 photos.", true);
      return;
    }
    if (files.some((file) => !ALLOWED_IMAGE_TYPES.includes(file.type))) {
      setFeedback("Choose JPEG, PNG, or WebP images only.", true);
      return;
    }
    if (files.some((file) => file.size > MAX_IMAGE_SIZE)) {
      setFeedback("Each image must not exceed 3 MB.", true);
      return;
    }

    setAddingImagesProductId(product.productId);
    setFeedback("");
    try {
      await addProductImages(product.productId, files);
      setFeedback(`${files.length} photo${files.length === 1 ? "" : "s"} added.`);
      await loadProducts();
    } catch (requestError) {
      setFeedback(requestError.message || "Could not add photos. Please try again.", true);
    } finally {
      setAddingImagesProductId(null);
    }
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setSuccess("");
    if (!editingProductId && selectedImages.length === 0) {
      setError("Please select at least one product photo.");
      return;
    }

    const price = Number(form.price);
    const quantity = Number(form.quantity);
    if (!Number.isFinite(price) || price <= 0) {
      setError("Enter a valid price greater than zero.");
      return;
    }
    if (!Number.isFinite(quantity) || quantity <= 0) {
      setError("Enter a valid quantity greater than zero.");
      return;
    }

    const payload = {
      ...form,
      name: form.name.trim(),
      description: form.description.trim(),
      category: form.category.trim(),
      price,
      quantity,
      unit: "Kg",
    };
    const body = new FormData();
    body.append("product", new Blob([JSON.stringify(payload)], { type: "application/json" }));
    selectedImages.forEach((selectedImage) => body.append("images", selectedImage));

    setSaving(true);
    try {
      const product = editingProductId
        ? await updateProduct(editingProductId, body)
        : await createProduct(body);
      setSuccess(editingProductId
        ? `Product ${product.productId} updated successfully.`
        : `Product added successfully${product.productId ? ` (ID: ${product.productId})` : ""}.`);
      setForm(EMPTY_FORM);
      setSelectedImages([]);
      setEditingProductId(null);
      event.target.reset();
      setViewingImageIndex(null);
      await loadProducts();
    } catch (requestError) {
      setError(requestError.message || "Could not save the product. Please try again.");
    } finally {
      setSaving(false);
    }
  };

  const handleEdit = (product) => {
    setActiveProductView("add");
    setEditingProductId(product.productId);
    setForm({
      name: product.name || "",
      description: product.description || "",
      category: product.category || "",
      price: product.price ?? "",
      quantity: product.quantity ?? "",
      unit: "Kg",
    });
    setSelectedImages([]);
    setError("");
    setSuccess("");
    if (imageInput.current) imageInput.current.value = "";
    window.scrollTo(0, 0);
  };

  const handleCancelEdit = () => {
    setEditingProductId(null);
    setForm(EMPTY_FORM);
    setSelectedImages([]);
    setError("");
    if (imageInput.current) imageInput.current.value = "";
  };

  const handleProfileToggle = () => {
    if (profileOpen) {
      setProfileOpen(false);
      return;
    }
    setProfileOpen(true);
    setPasswordError("");
    setPasswordSuccess("");
    setPasswordFormOpen(false);
    if (!profile && !profileLoading) {
      setProfileLoading(true);
      setProfileError("");
      loadProfile();
    }
  };

  const handlePasswordFormChange = (event) => {
    setPasswordForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  };

  const handlePasswordViewToggle = () => {
    setPasswordFormOpen((isOpen) => !isOpen);
    setPasswordForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
    setPasswordError("");
    setPasswordSuccess("");
  };

  const handlePasswordSubmit = async (event) => {
    event.preventDefault();
    setPasswordError("");
    setPasswordSuccess("");
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordError("The new passwords do not match.");
      return;
    }

    setPasswordSaving(true);
    try {
      const result = await changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      setPasswordSuccess(result.message || "Password changed successfully.");
      setPasswordForm({ currentPassword: "", newPassword: "", confirmPassword: "" });
    } catch (requestError) {
      setPasswordError(requestError.message || "Could not change your password.");
    } finally {
      setPasswordSaving(false);
    }
  };

  const handleLogout = () => {
    localStorage.removeItem("token");
    localStorage.removeItem("adminToken");
    localStorage.removeItem("userRole");
    localStorage.removeItem("userId");
    navigate("/", { replace: true });
  };

  const handleOrdersTabClick = () => {
    setLoadingSales(true);
    setSalesError("");
    setActiveProductView("orders");
    setSalesRefreshKey((current) => current + 1);
  };

  const handleSalesDateRangeChange = (field, value) => {
    const updatedRange = { ...salesDateRangeDraft, [field]: value };
    setSalesDateRangeDraft(updatedRange);
    if (updatedRange.from && updatedRange.to && updatedRange.from > updatedRange.to) return;
    setSalesDateRange(updatedRange);
  };

  const handleClearSalesDateRange = () => {
    const emptyRange = { from: "", to: "" };
    setSalesDateRangeDraft(emptyRange);
    setSalesDateRange(emptyRange);
  };

  const handleDownloadSalesCsv = () => {
    if (filteredSalesRows.length === 0) return;

    const columns = [
      "Order ID",
      "Product ID",
      "Product",
      "Order created at",
      "Quantity sold",
      "Unit",
      "Unit price",
      "Price earned",
      "Order amount",
      "Checkout amount",
      "Order status",
      "Payment status",
      "Buyer name",
      "Buyer user ID",
      "Buyer email",
      "Buyer phone",
      "Delivery address",
      "Farmer name",
      "Farmer user ID",
      "Farmer email",
      "Farmer phone",
      "Pickup address",
      "Payment attempt ID",
      "Razorpay order ID",
      "Razorpay payment ID",
    ];
    const rows = filteredSalesRows.map(({ order, item }) => [
      order.orderId,
      item.productId,
      item.productName,
      formatDateTime(order.createdAt),
      item.quantity,
      item.unit,
      item.unitPrice,
      item.lineTotal,
      order.orderAmount,
      order.checkoutAmount,
      order.orderStatus,
      order.paymentStatus,
      order.buyer?.fullName,
      order.buyer?.userId,
      order.buyer?.email,
      order.buyer?.phoneNumber,
      formatAddress(order.deliveryLocation),
      order.seller?.fullName,
      order.seller?.userId,
      order.seller?.email,
      order.seller?.phoneNumber,
      formatAddress(order.pickupLocation),
      order.paymentAttemptId,
      order.razorpayOrderId,
      order.razorpayPaymentId,
    ]);
    const csvContent = `\uFEFF${[columns, ...rows]
      .map((row) => row.map(escapeCsvCell).join(","))
      .join("\r\n")}`;
    const downloadUrl = URL.createObjectURL(new Blob([csvContent], { type: "text/csv;charset=utf-8" }));
    const link = document.createElement("a");
    link.href = downloadUrl;
    link.download = `farmer-sales-${salesDateRange.from || "all"}-to-${salesDateRange.to || "all"}.csv`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(downloadUrl), 1000);
  };

  if (role !== "FARMER") {
    return (
      <main className="farmer-page">
        <div className="farmer-access-denied">
          <h2>Farmer access only</h2>
          <p>Only logged-in farmer accounts can add products.</p>
          <button type="button" className="btn btn-back" onClick={() => navigate(role === "ADMIN" ? "/admin" : "/login")}>
            {role === "ADMIN" ? "Go to admin dashboard" : "Go to login"}
          </button>
        </div>
      </main>
    );
  }

  return (
    <main className="farmer-page">
      <header className="farmer-header">
        <div className="farmer-header-copy">
          <span className="farmer-header-eyebrow">FARMER WORKSPACE</span>
          <h1>Product studio</h1>
          <p>Manage your harvest and bring it to more buyers.</p>
        </div>
        <div className="farmer-account">
          <div className="farmer-profile-wrap" ref={profileWrap}>
            <button
              type="button"
              className="farmer-avatar"
              onClick={handleProfileToggle}
              aria-expanded={profileOpen}
              aria-controls="farmer-profile-panel"
              aria-label="View profile and change password"
            >
              {firstName.charAt(0).toUpperCase()}
            </button>
            {profileOpen && (
              <section
                className={`farmer-profile-panel${passwordFormOpen ? " farmer-profile-panel-password" : ""}`}
                id="farmer-profile-panel"
                aria-label={passwordFormOpen ? "Change password" : "Farmer profile"}
              >
                <div className="farmer-profile-panel-heading">
                  <span className="farmer-profile-mark" aria-hidden="true">{(profile?.fullName || userId).charAt(0).toUpperCase()}</span>
                  <div>
                    <span className="farmer-profile-eyebrow">ACCOUNT SETTINGS</span>
                    <h2>{passwordFormOpen ? "Change password" : profile?.fullName || "Farmer profile"}</h2>
                    {passwordFormOpen && <p>Update your account security</p>}
                  </div>
                </div>
                {!passwordFormOpen && (profileLoading ? <p>Loading profile...</p> : profileError ? (
                  <div className="error" role="alert">{profileError}</div>
                ) : profile && (
                  <>
                    <div className="farmer-profile-details">
                      <p><span>User ID</span><strong>{userId}</strong></p>
                      <p><span>PAN number</span><strong>{profile.panNumber || "—"}</strong></p>
                    </div>
                    <button
                      type="button"
                      className="farmer-password-toggle"
                      aria-expanded={false}
                      aria-controls="farmer-password-form"
                      onClick={handlePasswordViewToggle}
                    >
                      Change password
                      <span aria-hidden="true">+</span>
                    </button>
                  </>
                ))}
                {passwordFormOpen && (
                  <>
                    <button
                      type="button"
                      className="farmer-password-toggle farmer-password-back"
                      aria-expanded={true}
                      aria-controls="farmer-password-form"
                      onClick={handlePasswordViewToggle}
                    >
                      Back to profile
                      <span aria-hidden="true">←</span>
                    </button>
                    <form className="farmer-password-form" id="farmer-password-form" onSubmit={handlePasswordSubmit}>
                      {passwordError && <div className="error" role="alert">{passwordError}</div>}
                      {passwordSuccess && <div className="success" role="status">{passwordSuccess}</div>}
                      <label>
                        Current password
                        <input
                          type="password"
                          name="currentPassword"
                          value={passwordForm.currentPassword}
                          onChange={handlePasswordFormChange}
                          autoComplete="current-password"
                          required
                        />
                      </label>
                      <label>
                        New password
                        <input
                          type="password"
                          name="newPassword"
                          value={passwordForm.newPassword}
                          onChange={handlePasswordFormChange}
                          autoComplete="new-password"
                          minLength="3"
                          required
                        />
                      </label>
                      <label>
                        Confirm new password
                        <input
                          type="password"
                          name="confirmPassword"
                          value={passwordForm.confirmPassword}
                          onChange={handlePasswordFormChange}
                          autoComplete="new-password"
                          minLength="3"
                          required
                        />
                      </label>
                      <button type="submit" className="btn btn-primary" disabled={passwordSaving}>
                        {passwordSaving ? "Saving..." : "Update password"}
                      </button>
                    </form>
                  </>
                )}
              </section>
            )}
          </div>
          <span className="farmer-account-info">
            <strong>{firstName}</strong>
            <small>Farmer</small>
          </span>
          <button type="button" className="btn btn-back" onClick={handleLogout}>Log out</button>
        </div>
      </header>

      <section className="farmer-dashboard-hero" aria-labelledby="farmer-dashboard-title">
        <div className="farmer-dashboard-hero-copy">
          <span className="farmer-dashboard-eyebrow">YOUR MARKETPLACE</span>
          <h2 id="farmer-dashboard-title">Turn your harvest into a great listing.</h2>
          <p>Add clear details and photos to help buyers discover what you grow.</p>
        </div>
        <div className="farmer-dashboard-stats" aria-label="Product listing overview">
          <div>
            <strong>{products.length}</strong>
            <span>{products.length === 1 ? "Product listed" : "Products listed"}</span>
          </div>
          <div>
            <strong>10</strong>
            <span>Photos per product</span>
          </div>
        </div>
      </section>

      <div className="farmer-workspace-tabs" role="tablist" aria-label="Farmer workspace">
        <button
          id="farmer-add-products-tab"
          type="button"
          role="tab"
          aria-selected={activeProductView === "add"}
          aria-controls="farmer-add-products-panel"
          className={activeProductView === "add" ? "is-active" : ""}
          onClick={() => setActiveProductView("add")}
        >
          <span aria-hidden="true">＋</span> Add products
        </button>
        <button
          id="farmer-existing-products-tab"
          type="button"
          role="tab"
          aria-selected={activeProductView === "existing"}
          aria-controls="farmer-existing-products-panel"
          className={activeProductView === "existing" ? "is-active" : ""}
          onClick={() => setActiveProductView("existing")}
        >
          <span aria-hidden="true">▤</span> View existing
        </button>
        <button
          id="farmer-orders-tab"
          type="button"
          role="tab"
          aria-selected={activeProductView === "orders"}
          aria-controls="farmer-orders-panel"
          className={activeProductView === "orders" ? "is-active" : ""}
          onClick={handleOrdersTabClick}
        >
          <span aria-hidden="true">↗</span> Orders
        </button>
      </div>

      <section
        className="farmer-product-card"
        id="farmer-add-products-panel"
        role="tabpanel"
        aria-labelledby="farmer-add-products-tab"
        hidden={activeProductView !== "add"}
      >
        <div className="farmer-form-heading">
          <div>
            <span className="farmer-section-eyebrow">LISTING WORKSPACE</span>
            <h2>{editingProductId ? "Update your product" : "Create a product listing"}</h2>
            <p>Share the details buyers need to make a confident choice.</p>
          </div>
          <span className="farmer-required-note"><span aria-hidden="true">*</span> Required fields</span>
        </div>
        {error && <div className="error" role="alert">{error}</div>}
        {success && <div className="success" role="status">{success}</div>}
        <form className="farmer-product-form" onSubmit={handleSubmit}>
          <section className="farmer-form-section">
            <header className="farmer-form-section-heading">
              <span className="farmer-form-step">01</span>
              <div><h3>Product details</h3><p>Give your product a clear name and category.</p></div>
            </header>
            <div className="farmer-form-fields">
              <label>
                <span className="farmer-input-label">Product name <span className="farmer-field-required" aria-hidden="true">*</span></span>
                <input name="name" value={form.name} onChange={handleChange} maxLength="120" placeholder="e.g. Fresh red tomatoes" required />
              </label>
              <label>
                <span className="farmer-input-label">Category <span className="farmer-field-required" aria-hidden="true">*</span></span>
                <input name="category" value={form.category} onChange={handleChange} maxLength="100" placeholder="e.g. Vegetables" required />
              </label>
            </div>
          </section>

          <section className="farmer-form-section">
            <header className="farmer-form-section-heading">
              <span className="farmer-form-step">02</span>
              <div><h3>Price &amp; availability</h3><p>Set your price and the quantity currently available.</p></div>
            </header>
            <div className="farmer-form-fields farmer-form-fields-pricing">
              <label>
                <span className="farmer-input-label">Price <span className="farmer-field-required" aria-hidden="true">*</span></span>
                <input name="price" type="text" inputMode="decimal" value={form.price} onChange={handleChange} placeholder="0.00" aria-describedby="farmer-price-help" required />
                <small className="farmer-field-hint" id="farmer-price-help">Enter an amount greater than zero.</small>
              </label>
              <label>
                <span className="farmer-input-label">Quantity <span className="farmer-field-required" aria-hidden="true">*</span></span>
                <input name="quantity" type="text" inputMode="decimal" value={form.quantity} onChange={handleChange} placeholder="e.g. 25" aria-describedby="farmer-quantity-help" required />
                <small className="farmer-field-hint" id="farmer-quantity-help">Quantity is measured in kilograms.</small>
              </label>
              <label>
                <span className="farmer-input-label">Unit <span className="farmer-field-required" aria-hidden="true">*</span></span>
                <input name="unit" value="Kg" readOnly aria-label="Unit: kilograms" />
              </label>
            </div>
          </section>

          <section className="farmer-form-section">
            <header className="farmer-form-section-heading">
              <span className="farmer-form-step">03</span>
              <div><h3>Product photos</h3><p>Good photos help buyers see the quality of your produce.</p></div>
            </header>
            <label className="farmer-image-upload">
              <span className="farmer-upload-title">Choose product photos</span>
              <input
                ref={imageInput}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                multiple={!editingProductId}
                onChange={handleImageChange}
              />
              <small className="hint">
                {editingProductId
                  ? "Optional replacement; replacing will remove the current photos. "
                  : "Choose one or more photos; select again to add more, up to 10 total. "}
                JPEG, PNG, or WebP; maximum 3 MB each.
              </small>
            </label>
          </section>
          {selectedImages.length > 0 && (
            <div className="farmer-selected-images">
              <p>{selectedImages.length} photo{selectedImages.length === 1 ? "" : "s"} selected</p>
              <ul>
                {selectedImages.map((selectedImage, index) => (
                  <li key={`${selectedImage.name}-${index}`}>
                    <span>{selectedImage.name}</span>
                    <button
                      type="button"
                      className="btn btn-back"
                      onClick={() => handleRemoveSelectedImage(index)}
                      aria-label={`Remove ${selectedImage.name}`}
                    >
                      Remove
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          )}
          <section className="farmer-form-section farmer-description-section">
            <header className="farmer-form-section-heading">
              <span className="farmer-form-step">04</span>
              <div><h3>Product story <span className="farmer-optional-label">Optional</span></h3><p>Describe how it is grown or what makes it special.</p></div>
            </header>
            <label className="farmer-description-field">
              Description
              <textarea name="description" value={form.description} onChange={handleChange} maxLength="2000" rows="4" placeholder="Add details about freshness, growing practices, or harvest timing..." />
            </label>
          </section>
          <div className="farmer-form-actions">
            <button type="submit" className="btn btn-primary" disabled={saving}>
              {saving ? "Saving..." : editingProductId ? "Save changes" : "Add product"}
            </button>
            {editingProductId && <button type="button" className="btn btn-back" onClick={handleCancelEdit} disabled={saving}>Cancel</button>}
          </div>
        </form>
      </section>

      <section
        className="farmer-products-section"
        id="farmer-existing-products-panel"
        role="tabpanel"
        aria-labelledby="farmer-existing-products-tab"
        hidden={activeProductView !== "existing"}
      >
        <div className="farmer-products-heading">
          <div>
            <span className="farmer-section-eyebrow">YOUR CATALOG</span>
            <h2>Your products</h2>
          </div>
          <div className="farmer-products-heading-actions">
            <span className="farmer-product-count">{products.length} {products.length === 1 ? "listing" : "listings"}</span>
            {(canScrollProductsBack || canScrollProductsForward) && (
              <div className="farmer-products-carousel-controls" aria-label="Product carousel controls">
                <button
                  type="button"
                  onClick={() => scrollProducts(-1)}
                  disabled={!canScrollProductsBack}
                  aria-label="Previous products"
                >
                  ‹
                </button>
                <button
                  type="button"
                  onClick={() => scrollProducts(1)}
                  disabled={!canScrollProductsForward}
                  aria-label="Next products"
                >
                  ›
                </button>
              </div>
            )}
          </div>
        </div>
        {productsError && <div className="error" role="alert">{productsError}</div>}
        {loadingProducts ? <p>Loading your products...</p> : products.length === 0 ? (
          !productsError && (
            <div className="farmer-empty-state">
              <span className="farmer-empty-icon" aria-hidden="true">＋</span>
              <h3>Your catalog is ready to grow</h3>
              <p>Your product listings will appear here after you add your first one.</p>
            </div>
          )
        ) : (
          <div className="farmer-product-list" ref={productList}>
            {products.map((product) => (
              <article className="farmer-listing-card" key={product.productId}>
                <div className="farmer-product-details">
                  <div className="farmer-product-title">
                    <h3>{product.name}</h3>
                    <button type="button" className="btn btn-back" onClick={() => handleEdit(product)}>Edit</button>
                  </div>
                  {product.localImages.length > 0 && (
                    <div className="farmer-product-gallery" aria-label={`${product.name} photos`}>
                      {product.localImages.map((image, index) => (
                        <button
                          type="button"
                          className="farmer-product-image-button"
                          key={image.imageId}
                          style={{
                            "--photo-offset": index - (product.localImages.length - 1) / 2,
                            zIndex: Math.round(20 - Math.abs(index - (product.localImages.length - 1) / 2)),
                          }}
                          onClick={() => setViewingImageIndex(imageGallery.findIndex((galleryImage) => (
                            galleryImage.productId === product.productId && galleryImage.imageId === image.imageId
                          )))}
                          aria-label={`View photo ${index + 1} of ${product.name}`}
                        >
                          <img className="farmer-product-image" src={image.localImageUrl} alt={`${product.name}, photo ${index + 1}`} />
                        </button>
                      ))}
                    </div>
                  )}
                  <div className="farmer-product-meta">
                    <span>{product.category}</span>
                    <span>Listing #{product.productId}</span>
                  </div>
                  <div className="farmer-product-metrics">
                    <div><span>Price</span><strong>{product.price} <small>/ {product.unit}</small></strong></div>
                    <div><span>Available</span><strong>{product.quantity} <small>{product.unit}</small></strong></div>
                  </div>
                  <div className="farmer-product-description">
                    <span>Description</span>
                    <p>{product.description || "No description added."}</p>
                  </div>
                  {product.updatedAt && <p className="farmer-product-updated"><strong>Last updated:</strong> {new Date(product.updatedAt).toLocaleString()}</p>}
                  <label className={`btn btn-back farmer-add-images ${addingImagesProductId !== null || product.localImages.length >= 10 ? "is-disabled" : ""}`}>
                    {addingImagesProductId === product.productId ? "Adding photos..." : "Add more photos"}
                    <input
                      type="file"
                      accept="image/jpeg,image/png,image/webp"
                      multiple
                      disabled={addingImagesProductId !== null || product.localImages.length >= 10}
                      onChange={(event) => handleAddImages(product, event)}
                      aria-label={`Add more photos for ${product.name}`}
                    />
                  </label>
                  {imageUploadFeedback[product.productId] && (
                    <p className={imageUploadFeedback[product.productId].isError ? "error" : "success"} role={imageUploadFeedback[product.productId].isError ? "alert" : "status"}>
                      {imageUploadFeedback[product.productId].message}
                    </p>
                  )}
                </div>
              </article>
            ))}
          </div>
        )}
      </section>

      <section
        className="farmer-orders-section"
        id="farmer-orders-panel"
        role="tabpanel"
        aria-labelledby="farmer-orders-tab"
        hidden={activeProductView !== "orders"}
      >
        <header className="farmer-orders-heading">
          <div>
            <span className="farmer-section-eyebrow">SALES & FULFILMENT</span>
            <h2>Your orders</h2>
            <p>Track the products sold, earnings, and where each order is headed.</p>
          </div>
          <div className="farmer-sales-overview" aria-label="Sales overview">
            <span>{filteredSalesRows.length} {filteredSalesRows.length === 1 ? "item sold" : "items sold"}</span>
            <strong>{formatCurrency(salesDateRange.from || salesDateRange.to ? filteredSalesAmount : totalSalesAmount)}</strong>
            <small>{salesDateRange.from || salesDateRange.to ? "Earnings in selected dates" : "Total item earnings"}</small>
          </div>
          <div className="farmer-sales-filters">
            <label>
              <span>From</span>
              <input
                type="date"
                value={salesDateRangeDraft.from}
                max={salesDateRangeDraft.to || undefined}
                onClick={(event) => event.currentTarget.showPicker?.()}
                onChange={(event) => handleSalesDateRangeChange("from", event.target.value)}
              />
            </label>
            <label>
              <span>To</span>
              <input
                type="date"
                value={salesDateRangeDraft.to}
                min={salesDateRangeDraft.from || undefined}
                onClick={(event) => event.currentTarget.showPicker?.()}
                onChange={(event) => handleSalesDateRangeChange("to", event.target.value)}
              />
            </label>
            <div className="farmer-sales-filter-actions">
              <button type="button" className="farmer-sales-clear-button" onClick={handleClearSalesDateRange}>
                Clear
              </button>
            </div>
            <button
              type="button"
              className="farmer-sales-export-button"
              onClick={handleDownloadSalesCsv}
              disabled={loadingSales || filteredSalesRows.length === 0}
            >
              <span aria-hidden="true">⇩</span> Download CSV
            </button>
          </div>
        </header>

        {salesDateRangeDraft.from && salesDateRangeDraft.to && salesDateRangeDraft.from > salesDateRangeDraft.to && (
          <p className="farmer-sales-filter-error" role="alert">The start date must be on or before the end date.</p>
        )}
        {salesError && <div className="error" role="alert">{salesError}</div>}
        {loadingSales ? (
          <div className="farmer-orders-state" role="status">
            <span className="farmer-orders-loader" aria-hidden="true" />
            <p>Loading your sales...</p>
          </div>
        ) : !salesError && salesRows.length === 0 ? (
          <div className="farmer-empty-state farmer-orders-empty">
            <span className="farmer-empty-icon" aria-hidden="true">↗</span>
            <h3>No sales yet</h3>
            <p>When a buyer places an order for your products, it will appear here.</p>
          </div>
        ) : !salesError && filteredSalesRows.length === 0 ? (
          <div className="farmer-orders-state farmer-orders-no-matches">
            <h3>No orders in this date range</h3>
            <p>Try adjusting the dates or clear the filter to see all sales.</p>
          </div>
        ) : !salesError && (
          <div className="farmer-orders-table-wrap">
            <table className="farmer-orders-table">
              <thead>
                <tr>
                  <th scope="col">Order date</th>
                  <th scope="col">Item sold</th>
                  <th scope="col">Product ID</th>
                  <th scope="col">Order ID</th>
                  <th scope="col">Quantity sold</th>
                  <th scope="col">Price earned</th>
                  <th scope="col">Delivery location</th>
                  <th scope="col"><span className="visually-hidden">Order details</span></th>
                </tr>
              </thead>
              <tbody>
                {filteredSalesRows.map(({ order, item, rowKey }) => (
                  <tr key={rowKey}>
                    <td className="farmer-order-date" data-label="Order date">{formatDateTime(order.createdAt)}</td>
                    <td data-label="Item sold">
                      <strong>{item.productName || "Product"}</strong>
                    </td>
                    <td data-label="Product ID">{item.productId ?? "—"}</td>
                    <td data-label="Order ID">{order.orderId ?? "—"}</td>
                    <td data-label="Quantity sold">{formatQuantity(item.quantity)} {item.unit || ""}</td>
                    <td className="farmer-order-amount" data-label="Price earned">{formatCurrency(item.lineTotal)}</td>
                    <td className="farmer-order-location" data-label="Delivery location">{formatAddress(order.deliveryLocation)}</td>
                    <td data-label="Order details">
                      <button
                        type="button"
                        className="farmer-order-view-button"
                        onClick={() => setSelectedSaleOrder(order)}
                        aria-label={`View full details for order ${order.orderId}`}
                      >
                        <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false">
                          <path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6-10-6-10-6Z" />
                          <circle cx="12" cy="12" r="2.7" />
                        </svg>
                        <span>View more</span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {selectedSaleOrder && (
        <div className="farmer-sale-backdrop" onClick={() => setSelectedSaleOrder(null)}>
          <section
            className="farmer-sale-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="farmer-sale-dialog-title"
            onClick={(event) => event.stopPropagation()}
          >
            <header className="farmer-sale-dialog-header">
              <div>
                <span className="farmer-section-eyebrow">ORDER RECORD</span>
                <h2 id="farmer-sale-dialog-title">Order #{selectedSaleOrder.orderId}</h2>
                <p>Placed {formatDateTime(selectedSaleOrder.createdAt)}</p>
              </div>
              <button
                type="button"
                className="farmer-sale-close"
                onClick={() => setSelectedSaleOrder(null)}
                aria-label="Close order details"
              >
                ×
              </button>
            </header>

            <div className="farmer-sale-dialog-content">
              <div className="farmer-sale-summary-cards">
                <div><span>Order amount</span><strong>{formatCurrency(selectedSaleOrder.orderAmount)}</strong></div>
                <div><span>Checkout amount</span><strong>{formatCurrency(selectedSaleOrder.checkoutAmount)}</strong></div>
                <div><span>Order status</span><strong>{selectedSaleOrder.orderStatus || "—"}</strong></div>
                <div><span>Payment status</span><strong>{selectedSaleOrder.paymentStatus || "—"}</strong></div>
              </div>

              <section className="farmer-sale-detail-section">
                <div className="farmer-sale-section-title"><span>01</span><h3>Items in this order</h3></div>
                <div className="farmer-sale-items">
                  {(selectedSaleOrder.items || []).map((item, index) => (
                    <article key={`${item.productId ?? "item"}-${index}`}>
                      <div>
                        <strong>{item.productName || "Product"}</strong>
                        <span>Product #{item.productId ?? "—"}</span>
                      </div>
                      <div><span>Quantity</span><strong>{formatQuantity(item.quantity)} {item.unit || ""}</strong></div>
                      <div><span>Unit price</span><strong>{formatCurrency(item.unitPrice)}</strong></div>
                      <div><span>Line total</span><strong>{formatCurrency(item.lineTotal)}</strong></div>
                    </article>
                  ))}
                </div>
              </section>

              <div className="farmer-sale-parties">
                <section className="farmer-sale-detail-section">
                  <div className="farmer-sale-section-title"><span>02</span><h3>Buyer & delivery</h3></div>
                  <dl className="farmer-sale-detail-grid">
                    <div><dt>Buyer</dt><dd>{selectedSaleOrder.buyer?.fullName || "—"}</dd></div>
                    <div><dt>User ID</dt><dd>{selectedSaleOrder.buyer?.userId || "—"}</dd></div>
                    <div><dt>Email</dt><dd>{selectedSaleOrder.buyer?.email || "—"}</dd></div>
                    <div><dt>Phone</dt><dd>{selectedSaleOrder.buyer?.phoneNumber || "—"}</dd></div>
                    <div className="farmer-sale-wide-field"><dt>Delivery address</dt><dd>{formatAddress(selectedSaleOrder.deliveryLocation)}</dd></div>
                  </dl>
                </section>
                <section className="farmer-sale-detail-section">
                  <div className="farmer-sale-section-title"><span>03</span><h3>Farmer & pickup</h3></div>
                  <dl className="farmer-sale-detail-grid">
                    <div><dt>Farmer</dt><dd>{selectedSaleOrder.seller?.fullName || "—"}</dd></div>
                    <div><dt>User ID</dt><dd>{selectedSaleOrder.seller?.userId || "—"}</dd></div>
                    <div><dt>Email</dt><dd>{selectedSaleOrder.seller?.email || "—"}</dd></div>
                    <div><dt>Phone</dt><dd>{selectedSaleOrder.seller?.phoneNumber || "—"}</dd></div>
                    <div className="farmer-sale-wide-field"><dt>Pickup address</dt><dd>{formatAddress(selectedSaleOrder.pickupLocation)}</dd></div>
                  </dl>
                </section>
              </div>

              <section className="farmer-sale-detail-section">
                <div className="farmer-sale-section-title"><span>04</span><h3>Transaction history & references</h3></div>
                <p className="farmer-sale-section-hint">Payment progress and processor references associated with this order.</p>
                <dl className="farmer-sale-detail-grid farmer-sale-transaction-grid">
                  <div><dt>Order status</dt><dd>{selectedSaleOrder.orderStatus || "—"}</dd></div>
                  <div><dt>Payment status</dt><dd>{selectedSaleOrder.paymentStatus || "—"}</dd></div>
                  <div><dt>Payment attempt ID</dt><dd>{selectedSaleOrder.paymentAttemptId ?? "Not available"}</dd></div>
                  <div><dt>Razorpay order ID</dt><dd>{selectedSaleOrder.razorpayOrderId || "Not available"}</dd></div>
                  <div className="farmer-sale-wide-field"><dt>Razorpay payment ID</dt><dd>{selectedSaleOrder.razorpayPaymentId || "Not available"}</dd></div>
                </dl>
              </section>
            </div>
          </section>
        </div>
      )}

      {activeImage && (
        <div className="image-viewer-backdrop" onClick={() => setViewingImageIndex(null)}>
          <section
            className="image-viewer"
            role="dialog"
            aria-modal="true"
            aria-label={`${activeImage.productName} photo gallery`}
            onClick={(event) => event.stopPropagation()}
          >
            <div className="image-viewer-header">
              <p>{activeImage.productName} photos <span>{activeProductImageIndex + 1} of {activeProductImages.length}</span></p>
              <button type="button" className="btn btn-back" onClick={() => setViewingImageIndex(null)} aria-label="Close image viewer">
                Close
              </button>
            </div>
            <div className="farmer-product-gallery image-viewer-gallery" aria-label={`${activeImage.productName} photos`}>
              {activeProductImages.length > 1 && (
                <>
                  <button
                    type="button"
                    className="image-viewer-side-control image-viewer-side-control-left"
                    onClick={() => setViewingImageIndex((current) => getAdjacentImageIndex(imageGallery, current, -1))}
                    aria-label="Show previous photo"
                    title="Previous photo"
                  />
                  <button
                    type="button"
                    className="image-viewer-side-control image-viewer-side-control-right"
                    onClick={() => setViewingImageIndex((current) => getAdjacentImageIndex(imageGallery, current, 1))}
                    aria-label="Show next photo"
                    title="Next photo"
                  />
                </>
              )}
              {activeProductImages.map((image, index) => {
                const photoOffset = index - (activeProductImages.length - 1) / 2;
                const isSelected = index === activeProductImageIndex;
                return (
                  <button
                    type="button"
                    className={`farmer-product-image-button${isSelected ? " is-selected" : ""}`}
                    key={image.imageId}
                    style={{
                      "--photo-offset": photoOffset,
                      zIndex: isSelected ? 30 : Math.round(20 - Math.abs(photoOffset)),
                    }}
                    onClick={() => setViewingImageIndex(imageGallery.findIndex((galleryImage) => (
                      galleryImage.productId === image.productId && galleryImage.imageId === image.imageId
                    )))}
                    aria-label={`Show photo ${index + 1} of ${activeProductImages.length}`}
                    aria-pressed={isSelected}
                  >
                    <img className="farmer-product-image" src={image.localImageUrl} alt={`${activeImage.productName}, photo ${index + 1}`} />
                  </button>
                );
              })}
            </div>
            <p className="image-viewer-hint">Click either side of the photos to browse, or select a photo to bring it to the front.</p>
          </section>
        </div>
      )}
    </main>
  );
};

export default FarmerDashboard;
import { useCallback, useEffect, useRef, useState } from "react";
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

const MAX_IMAGE_SIZE = 3 * 1024 * 1024;
const ALLOWED_IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"];
const EMPTY_FORM = { name: "", description: "", category: "", price: "", quantity: "", unit: "" };

const FarmerDashboard = () => {
  const navigate = useNavigate();
  const role = localStorage.getItem("userRole");
  const userId = localStorage.getItem("userId") || "Farmer";
  const [form, setForm] = useState(EMPTY_FORM);
  const [selectedImages, setSelectedImages] = useState([]);
  const [products, setProducts] = useState([]);
  const [editingProductId, setEditingProductId] = useState(null);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [saving, setSaving] = useState(false);
  const [loadingProducts, setLoadingProducts] = useState(role === "FARMER");
  const [productsError, setProductsError] = useState("");
  const [viewingImageIndex, setViewingImageIndex] = useState(null);
  const [addingImagesProductId, setAddingImagesProductId] = useState(null);
  const [imageUploadFeedback, setImageUploadFeedback] = useState({});
  const [profileOpen, setProfileOpen] = useState(false);
  const [profile, setProfile] = useState(null);
  const [profileLoading, setProfileLoading] = useState(false);
  const [profileError, setProfileError] = useState("");
  const [passwordForm, setPasswordForm] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [passwordSaving, setPasswordSaving] = useState(false);
  const [passwordError, setPasswordError] = useState("");
  const [passwordSuccess, setPasswordSuccess] = useState("");
  const imageInput = useRef(null);
  const imageUrls = useRef(new Set());
  const imageGallery = products.flatMap((product) => (product.localImages || []).map((image) => ({
    ...image,
    productId: product.productId,
    productName: product.name,
  })));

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
      if (event.key === "ArrowRight" && imageGallery.length > 1) {
        setViewingImageIndex((current) => (current + 1) % imageGallery.length);
      }
      if (event.key === "ArrowLeft" && imageGallery.length > 1) {
        setViewingImageIndex((current) => (current - 1 + imageGallery.length) % imageGallery.length);
      }
    };
    window.addEventListener("keydown", handleViewerKeyDown);
    return () => window.removeEventListener("keydown", handleViewerKeyDown);
  }, [viewingImageIndex, imageGallery.length]);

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

    const payload = {
      ...form,
      name: form.name.trim(),
      description: form.description.trim(),
      category: form.category.trim(),
      price: Number(form.price),
      quantity: Number(form.quantity),
      unit: form.unit.trim(),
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
    setEditingProductId(product.productId);
    setForm({
      name: product.name || "",
      description: product.description || "",
      category: product.category || "",
      price: product.price ?? "",
      quantity: product.quantity ?? "",
      unit: product.unit || "",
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

  const handleProfileToggle = async () => {
    if (profileOpen) {
      setProfileOpen(false);
      return;
    }
    setProfileOpen(true);
    setProfile(null);
    setProfileError("");
    setPasswordError("");
    setPasswordSuccess("");
    setProfileLoading(true);
    try {
      setProfile(await getFarmerProfile());
    } catch (requestError) {
      setProfileError(requestError.message || "Could not load your profile.");
    } finally {
      setProfileLoading(false);
    }
  };

  const handlePasswordFormChange = (event) => {
    setPasswordForm((current) => ({ ...current, [event.target.name]: event.target.value }));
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
    navigate("/login");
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
        <div>
          <h1>My products</h1>
          <p>View and manage your product listings.</p>
        </div>
        <div className="farmer-account">
          <div className="farmer-profile-wrap">
            <button
              type="button"
              className="farmer-avatar"
              onClick={handleProfileToggle}
              aria-expanded={profileOpen}
              aria-controls="farmer-profile-panel"
              aria-label="View profile and change password"
            >
              {userId.charAt(0).toUpperCase()}
            </button>
            {profileOpen && (
              <section className="farmer-profile-panel" id="farmer-profile-panel" aria-label="Farmer profile">
                <h2>My profile</h2>
                {profileLoading ? <p>Loading profile...</p> : profileError ? (
                  <div className="error" role="alert">{profileError}</div>
                ) : profile && (
                  <div className="farmer-profile-details">
                    <p><strong>Full name</strong><span>{profile.fullName || "—"}</span></p>
                    <p><strong>PAN</strong><span>{profile.panNumber || "—"}</span></p>
                  </div>
                )}
                <form className="farmer-password-form" onSubmit={handlePasswordSubmit}>
                  <h3>Change password</h3>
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
              </section>
            )}
          </div>
          <span className="farmer-account-info">
            <strong>{userId}</strong>
            <small>Farmer</small>
          </span>
          <button type="button" className="btn btn-back" onClick={handleLogout}>Log out</button>
        </div>
      </header>

      <section className="farmer-product-card">
        <h2>{editingProductId ? "Edit product" : "Add product"}</h2>
        {error && <div className="error" role="alert">{error}</div>}
        {success && <div className="success" role="status">{success}</div>}
        <form className="farmer-product-form" onSubmit={handleSubmit}>
          <label>
            Product name
            <input name="name" value={form.name} onChange={handleChange} maxLength="120" required />
          </label>
          <label>
            Category
            <input name="category" value={form.category} onChange={handleChange} maxLength="100" required />
          </label>
          <label>
            Price
            <input name="price" type="number" value={form.price} onChange={handleChange} min="0.01" step="any" required />
          </label>
          <label>
            Quantity
            <input name="quantity" type="number" value={form.quantity} onChange={handleChange} min="0.01" step="any" required />
          </label>
          <label>
            Unit
            <input name="unit" value={form.unit} onChange={handleChange} maxLength="32" placeholder="kg, bag, bunch..." required />
          </label>
          <label className="farmer-image-upload">
            Product photos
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
          <label className="farmer-description-field">
            Description <span className="hint">(optional)</span>
            <textarea name="description" value={form.description} onChange={handleChange} maxLength="2000" rows="3" />
          </label>
          <div className="farmer-form-actions">
            <button type="submit" className="btn btn-primary" disabled={saving}>
              {saving ? "Saving..." : editingProductId ? "Save changes" : "Add product"}
            </button>
            {editingProductId && <button type="button" className="btn btn-back" onClick={handleCancelEdit} disabled={saving}>Cancel</button>}
          </div>
        </form>
      </section>

      <section className="farmer-products-section">
        <h2>Your products</h2>
        {productsError && <div className="error" role="alert">{productsError}</div>}
        {loadingProducts ? <p>Loading your products...</p> : products.length === 0 ? (
          !productsError && <p>You have not added any products yet.</p>
        ) : (
          <div className="farmer-product-list">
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
                          onClick={() => setViewingImageIndex(imageGallery.findIndex((galleryImage) => (
                            galleryImage.productId === product.productId && galleryImage.imageId === image.imageId
                          )))}
                          aria-label={`Enlarge photo ${index + 1} of ${product.name}`}
                        >
                          <img className="farmer-product-image" src={image.localImageUrl} alt={`${product.name}, photo ${index + 1}`} />
                        </button>
                      ))}
                    </div>
                  )}
                  <p><strong>Product ID:</strong> {product.productId}</p>
                  <p><strong>Category:</strong> {product.category}</p>
                  <p><strong>Price:</strong> {product.price} / {product.unit}</p>
                  <p><strong>Quantity:</strong> {product.quantity} {product.unit}</p>
                  <p><strong>Description:</strong> {product.description || "—"}</p>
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

      {viewingImageIndex !== null && imageGallery[viewingImageIndex] && (
        <div className="image-viewer-backdrop" onClick={() => setViewingImageIndex(null)}>
          <section
            className="image-viewer"
            role="dialog"
            aria-modal="true"
            aria-label={`${imageGallery[viewingImageIndex].productName} photo viewer`}
            onClick={(event) => event.stopPropagation()}
          >
            <div className="image-viewer-header">
              <p>{imageGallery[viewingImageIndex].productName} ({viewingImageIndex + 1} of {imageGallery.length})</p>
              <button type="button" className="btn btn-back" onClick={() => setViewingImageIndex(null)} aria-label="Close image viewer">
                Close
              </button>
            </div>
            <img
              className="image-viewer-image"
              src={imageGallery[viewingImageIndex].localImageUrl}
              alt={`${imageGallery[viewingImageIndex].productName}, photo ${viewingImageIndex + 1}`}
            />
            <div className="image-viewer-controls">
              <button
                type="button"
                className="btn btn-back"
                onClick={() => setViewingImageIndex((viewingImageIndex - 1 + imageGallery.length) % imageGallery.length)}
                disabled={imageGallery.length < 2}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-primary"
                onClick={() => setViewingImageIndex((viewingImageIndex + 1) % imageGallery.length)}
                disabled={imageGallery.length < 2}
              >
                Next
              </button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
};

export default FarmerDashboard;
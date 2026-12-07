const getProducts = (result) => (
  Array.isArray(result) ? result : result?.products || result?.content || []
);

const matchesSearch = (product, searchTerms) => {
  const searchableText = [
    product.name,
    product.productName,
    product.description,
    product.category,
    product.productType,
    product.type,
    product.sellerName,
    product.farmerName,
    product.sellerCity,
    product.sellerState,
    product.city,
    product.state,
  ]
    .filter((value) => value !== null && value !== undefined)
    .join(" ")
    .toLocaleLowerCase();

  return searchTerms.every((term) => searchableText.includes(term));
};

export const searchBuyerCatalog = async (filters, page = 0, size = 20, fetchPage) => {
  if (typeof fetchPage !== "function") {
    throw new TypeError("A catalog search function is required.");
  }
  const searchTerms = String(filters.search || "").trim().toLocaleLowerCase().split(/\s+/).filter(Boolean);
  if (searchTerms.length === 0) {
    return fetchPage(filters, page, size);
  }

  const catalogFilters = { ...filters };
  delete catalogFilters.search;
  const allProducts = [];
  let currentPage = 0;
  let result;
  let hasMorePages;

  do {
    result = await fetchPage(catalogFilters, currentPage, size);
    allProducts.push(...getProducts(result));

    if (Array.isArray(result)) {
      hasMorePages = false;
    } else {
      const totalPages = Number(result?.totalPages);
      hasMorePages = Number.isFinite(totalPages)
        ? currentPage + 1 < totalPages
        : Boolean(result?.hasNext);
    }
    currentPage += 1;
  } while (hasMorePages);

  const matchingProducts = allProducts.filter((product) => matchesSearch(product, searchTerms));
  const totalPages = Math.ceil(matchingProducts.length / size);

  return {
    products: matchingProducts.slice(page * size, (page + 1) * size),
    page,
    totalPages,
    totalElements: matchingProducts.length,
    hasNext: page + 1 < totalPages,
  };
};
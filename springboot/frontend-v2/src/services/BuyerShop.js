const getProducts = (result) => (
  Array.isArray(result) ? result : result?.products || result?.content || []
);

console.log(getProducts);

const normalizeWords = (value) => String(value || "")
  .normalize("NFD")
  .replace(/\p{M}/gu, "")
  .toLocaleLowerCase()
  .match(/[\p{L}\p{N}]+/gu) || [];

const editDistance = (first, second) => {
  const distances = Array.from({ length: first.length + 1 }, () => []);
  for (let index = 0; index <= first.length; index += 1) distances[index][0] = index;
  for (let index = 0; index <= second.length; index += 1) distances[0][index] = index;

  for (let firstIndex = 1; firstIndex <= first.length; firstIndex += 1) {
    for (let secondIndex = 1; secondIndex <= second.length; secondIndex += 1) {
      const substitutionCost = first[firstIndex - 1] === second[secondIndex - 1] ? 0 : 1;
      distances[firstIndex][secondIndex] = Math.min(
        distances[firstIndex - 1][secondIndex] + 1,
        distances[firstIndex][secondIndex - 1] + 1,
        distances[firstIndex - 1][secondIndex - 1] + substitutionCost,
      );

      if (
        firstIndex > 1
        && secondIndex > 1
        && first[firstIndex - 1] === second[secondIndex - 2]
        && first[firstIndex - 2] === second[secondIndex - 1]
      ) {
        distances[firstIndex][secondIndex] = Math.min(
          distances[firstIndex][secondIndex],
          distances[firstIndex - 2][secondIndex - 2] + substitutionCost,
        );
      }
    }
  }

  return distances[first.length][second.length];
};

const matchesWord = (searchTerm, productWord) => {
  if (productWord.startsWith(searchTerm)) return true;
  if (searchTerm.length < 3) return false;

  const maxDistance = searchTerm.length >= 8 ? 2 : 1;
  if (Math.abs(searchTerm.length - productWord.length) > maxDistance) return false;
  return editDistance(searchTerm, productWord) <= maxDistance;
};

const matchesSearch = (product, searchTerms) => {
  const productName = product.name || product.productName || "";
  const nameWords = normalizeWords(productName);

  return searchTerms.every((term) => nameWords.some((word) => matchesWord(term, word)));
};

export const searchBuyerCatalog = async (filters, page = 0, size = 20, fetchPage) => {
  if (typeof fetchPage !== "function") {
    throw new TypeError("A catalog search function is required.");
  }
  const searchTerms = normalizeWords(filters.search);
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
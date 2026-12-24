import assert from "node:assert/strict";
import test from "node:test";
import { searchBuyerCatalog } from "./BuyerShop.js";

test("searchBuyerCatalog finds matching products across all catalog pages", async () => {
  const requests = [];
  const loadPage = async (filters, page, size) => {
    requests.push({ filters, page, size });
    if (page === 0) {
      return {
        products: [{ productId: 1, name: "Green apple" }],
        page: 0,
        totalPages: 2,
        hasNext: true,
      };
    }
    return {
      products: [
        { productId: 2, name: "Golden apple" },
        { productId: 3, name: "Golden mango" },
      ],
      page: 1,
      totalPages: 2,
      hasNext: false,
    };
  };

  const result = await searchBuyerCatalog({ search: "golden apple", category: "Fruit" }, 0, 1, loadPage);

  assert.deepEqual(requests.map(({ page }) => page), [0, 1]);
  assert.deepEqual(requests[0].filters, { category: "Fruit" });
  assert.equal(result.totalElements, 1);
  assert.equal(result.products[0].productId, 2);
});

test("searchBuyerCatalog fuzzy-matches product names only", async () => {
  const products = [
    { productId: 1, name: "Golden Apple", description: "Fresh orchard fruit" },
    { productId: 2, name: "Golden Mango", description: "Sweet apple flavor" },
    { productId: 3, name: "Pear", description: "Golden apple" },
  ];
  const loadPage = async () => ({ products, totalPages: 1 });

  const result = await searchBuyerCatalog({ search: "glden aplpe" }, 0, 20, loadPage);

  assert.deepEqual(result.products.map((product) => product.productId), [1]);
  assert.equal(result.totalElements, 1);
});

test("searchBuyerCatalog matches partial product-name words", async () => {
  const products = [
    { productId: 1, name: "Red Tomato" },
    { productId: 2, name: "Green Apple" },
  ];
  const loadPage = async () => ({ products, totalPages: 1 });

  const result = await searchBuyerCatalog({ search: "tom" }, 0, 20, loadPage);

  assert.deepEqual(result.products.map((product) => product.productId), [1]);
});
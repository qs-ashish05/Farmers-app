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
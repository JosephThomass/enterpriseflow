// Load test for NFR-1 / NFR-2. Run:  k6 run -e API_KEY=ef_live_... infra/k6/submit-invoices.js
// Results are NOT included in the repo until they have actually been measured.
import http from "k6/http";
import { check } from "k6";

export const options = {
  scenarios: { steady: { executor: "constant-arrival-rate", rate: 50, timeUnit: "1s", duration: "1m", preAllocatedVUs: 50 } },
  thresholds: { http_req_duration: ["p(95)<300"], http_req_failed: ["rate<0.01"] },
};

const BASE = __ENV.BASE_URL || "http://localhost:8080";

export default function () {
  const n = `K6-${__VU}-${__ITER}-${Date.now()}`;
  const body = JSON.stringify({
    invoiceNumber: n, invoiceDate: "2026-12-01", dueDate: "2026-12-31", currency: "INR",
    supplier: { name: "Load Test Supplier", taxId: "32LOADT0000L1Z5", email: "ar@load.example" },
    customer: { name: "Kerala Traders", taxId: "32BBBCB5678B1Z2" },
    lineItems: [{ description: "Item", quantity: 1, unitPrice: 100, taxRate: 18 }],
    subtotal: 100, taxAmount: 18, totalAmount: 118 + (__ITER % 7), // varies the total so duplicate detection does not trigger
  });
  const res = http.post(`${BASE}/api/v1/invoices`, body, {
    headers: { "Content-Type": "application/json", "X-API-Key": __ENV.API_KEY },
  });
  check(res, { "202 accepted": (r) => r.status === 202 });
}

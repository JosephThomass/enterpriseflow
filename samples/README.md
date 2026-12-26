# Sample data and demo scenarios

Log in as the demo admin, create a client (e.g. code `KT`), then either use the dashboard pages or the API.

| File | Scenario | Expected result |
|---|---|---|
| `valid-invoice.json` | Happy path | 202, then **SUCCESSFUL** within a second or two |
| Same file again | Exact duplicate (same invoice number, same client) | **409 DUPLICATE_INVOICE**, nothing stored |
| Same file again with the same `Idempotency-Key` header | Client retry of the original request | 202 with the original response, header `Idempotent-Replayed: true` |
| `invalid-schema.json` | Missing/invalid fields | **422** with field-level `errors[]` |
| `wrong-total.json` | Accepted, but total ≠ subtotal + tax | **FAILED**, code `VALIDATION_FAILED` |
| `over-threshold.json` | Total above the workflow's 1,000,000 limit | **FAILED**, code `RULE_AMOUNT_THRESHOLD` |
| `possible-duplicate.json` (after `valid-invoice.json`) | Same supplier + amount, different number | **FAILED**, code `RULE_DUPLICATE_DETECTION` |
| `retry-demo.json` | Supplier registry "times out" twice (needs `EF_DEMO_TRANSIENT_TAX_IDS=32RETRY0000R1Z5`, set in `.env.example`) | **RETRY_SCHEDULED** twice with backoff, then **SUCCESSFUL**; see Retries page |
| `invoices-valid.csv` | Bulk CSV, 3 invoices (one has 2 lines) | 3 accepted |
| `invoices-mixed.csv` | Bulk CSV with problems | Row-level rejections (bad number, missing supplier), others accepted then FAILED by validation/rules (wrong total, JPY currency, due date before invoice date, blocked supplier) |
| `invoices.xml` | XML upload, 2 invoices | 2 accepted |

**Dead-letter demo:** add `EF_PROCESSING_MAXRETRIES=1` to `.env`, run `docker compose up -d worker`, then submit `retry-demo.json` (with a new invoice number): it fails twice, exceeds the budget and lands in the **Dead-letter queue**, where you can reprocess it.

## API examples (API key)

```bash
KEY=ef_live_xxxxxxxxxx_yyyyyyyy   # from the API keys page
curl -i -X POST http://localhost:8080/api/v1/invoices \
  -H "X-API-Key: $KEY" -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-123" \
  --data @samples/valid-invoice.json

curl -s -H "X-API-Key: $KEY" "http://localhost:8080/api/v1/transactions?status=FAILED"
curl -s -X POST -H "X-API-Key: $KEY" -F file=@samples/invoices-valid.csv http://localhost:8080/api/v1/invoices/bulk
curl -s -X POST -H "X-API-Key: $KEY" -F file=@samples/invoices.xml http://localhost:8080/api/v1/invoices/upload
```

The API key needs the matching permissions (`INVOICE_SUBMIT`, `BULK_UPLOAD`, `TRANSACTION_READ`), set on the client.

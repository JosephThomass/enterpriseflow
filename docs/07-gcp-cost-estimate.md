# 07 — GCP Cost Estimate & Budget Controls

Budget: **₹27,000 hard maximum** (not a target). Exchange rate assumed: **₹90 = $1** (re-check before provisioning). Prices are list prices for **us-central1**, checked 21 Dec 2026; verify each line in the [Google Cloud Pricing Calculator](https://cloud.google.com/products/calculator) before creating the resource.

> **Approval gate.** Nothing in the "Paid" column is created until Joseph approves it in writing (chat or GitHub issue). Infrastructure scripts in `infra/` refuse to run paid steps unless `EF_COST_APPROVED=yes` is set.

## 1. Free trial context

The account is new, so signing up starts a **90-day, $300 (≈ ₹27,000) Free Trial**. During the trial, charges are taken from the credit, and Google does not bill the card until the account is upgraded to paid. Free Tier allowances apply during and after the trial. The trial **ends after 90 days whether or not credit remains** — it is not permanent, and the Cloud SQL line below becomes real money from day 91.

Plan: build and test locally (₹0) for as long as possible, and **start the trial only when Milestone M9 (first deploy) is reached**, so the 90 days cover the demo/interview period rather than development.

## 2. Monthly cost by service

| Service | Configuration | Free allowance used | Monthly cost after trial |
|---|---|---|---|
| Cloud SQL for PostgreSQL | db-f1-micro (shared vCPU, 0.6 GB), 10 GB SSD, 7 daily backups, no HA, public IP + Cloud SQL connector | none — Cloud SQL has no always-free tier | **≈ ₹1,050** if running 24/7 (instance ≈ $9.4, storage ≈ $1.7, backups ≈ $0.5); **≈ ₹200** while stopped (storage only) |
| Cloud Run — ef-api | 1 vCPU, 512 MiB, min instances 0, max 2, CPU only during requests | 180k vCPU-s, 360k GiB-s, 2M requests / month | ₹0 at demo traffic |
| Cloud Run — ef-worker | 1 vCPU, 512 MiB, min 0, max 2, Pub/Sub push | same pool | ₹0 at demo traffic |
| Pub/Sub | 2 topics, 2 push subscriptions, DLQ | 10 GiB / month | ₹0 |
| Compute Engine — Redis | 1× e2-micro, 30 GB standard disk, us-central1 | 1 e2-micro + 30 GB disk / month | ₹0 for the VM; **≈ ₹330** if it keeps an external IPv4 address. Plan: give it an IP only during setup, then remove it (Cloud Run reaches it over the private VPC) |
| Cloud Storage | Standard, us-central1, lifecycle delete after 90 days | 5 GB-months | ₹0 |
| Secret Manager | ~6 secrets | 6 active versions, 10k accesses | ₹0–20 |
| Artifact Registry | Docker images, cleanup policy keeps last 3 | 0.5 GB | ₹0–30 |
| Cloud Build / GitHub Actions | Images built in GitHub Actions (free for public repos); Cloud Build used for deploy step | Cloud Build free build-minutes | ₹0 |
| Firebase Hosting | Spark plan, static export | 10 GB storage, 360 MB/day transfer | ₹0 |
| Cloud Logging & Monitoring | default retention, log-based metrics | 50 GiB logs / project | ₹0 |
| **Rejected: Memorystore for Redis** | Basic 1 GB | none | ≈ ₹3,200/month ($0.049/GiB-hr) — **not used** |
| **Rejected: GKE / managed Kafka** | — | — | forbidden by the brief |

## 3. Scenarios over 12 months

| Scenario | Months 1–3 (trial) | Months 4–12 | 12-month total |
|---|---|---|---|
| A. Always on (recruiters can open the URL any time) | ₹0 (credit) | ≈ ₹1,100 × 9 | **≈ ₹10,000** |
| B. Always on, Cloud SQL stopped outside interview weeks (~50 % uptime) | ₹0 | ≈ ₹650 × 9 | **≈ ₹6,000** |
| C. Demo-only (Cloud SQL started for demos, otherwise stopped) | ₹0 | ≈ ₹250 × 9 | **≈ ₹2,300** |
| Worst case: forgot to remove VM IP, logs/egress spike | ₹0 | ≈ ₹1,600 × 9 | ≈ ₹14,500 |

All scenarios stay well under ₹27,000. Recommended: **A during active job search, C otherwise.**

Note on cold starts: with `min-instances=0`, the first request after idle takes ~6–12 s while the JVM starts. We reduce this with Spring Boot AOT + Class Data Sharing and a small heap. Keeping one warm instance (`min-instances=1`) would add roughly ₹1,500–2,500/month and is **not** planned.

## 4. Billing alerts (created before anything else, on day 1 of the trial)

```bash
BILLING_ACCOUNT=$(gcloud billing accounts list --format='value(name)' --limit=1)
for AMOUNT in 1000 2500 5000; do
  gcloud billing budgets create \
    --billing-account="$BILLING_ACCOUNT" \
    --display-name="enterpriseflow-INR-$AMOUNT" \
    --budget-amount="${AMOUNT}INR" \
    --threshold-rule=percent=0.5 \
    --threshold-rule=percent=0.9 \
    --threshold-rule=percent=1.0 \
    --filter-projects="projects/$GCP_PROJECT_ID"
done
```

Budget alerts **notify; they do not stop spending.** The INR currency only works if the billing account itself is in INR (it will be for an Indian account); otherwise use the USD equivalent. `infra/kill-switch.md` documents an optional Pub/Sub-triggered function that disables billing at ₹5,000 — offered, not installed by default.

## 5. Shutting down after demos

```bash
# Pause the paid part (keeps data; storage still billed ~₹200/month)
gcloud sql instances patch ef-postgres --activation-policy=NEVER
# Resume before a demo (takes ~2 minutes)
gcloud sql instances patch ef-postgres --activation-policy=ALWAYS

# Remove everything when the project is retired
gcloud run services delete ef-api ef-worker --region=us-central1
gcloud sql instances delete ef-postgres
gcloud compute instances delete ef-redis --zone=us-central1-a
gcloud pubsub subscriptions delete invoice-processing-push invoice-processing-dlq-push
gcloud pubsub topics delete invoice-processing invoice-processing-dlq
gcloud storage rm -r gs://$GCP_PROJECT_ID-ef-invoices
gcloud artifacts repositories delete enterpriseflow --location=us-central1
# Or simply: gcloud projects delete $GCP_PROJECT_ID   (deletes everything, 30-day recovery window)
```

`infra/teardown.sh` wraps these with confirmations.

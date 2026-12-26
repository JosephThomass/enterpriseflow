"use client";

import { useState } from "react";
import Alert from "@/components/Alert";
import PageHeader from "@/components/PageHeader";
import Pagination from "@/components/Pagination";
import TransactionTable from "@/components/TransactionTable";
import type { Page } from "@/lib/api";
import type { TxSummary } from "@/lib/types";
import { useApi } from "@/lib/useApi";

export default function FailedPage() {
  const [page, setPage] = useState(0);
  const { data, error } = useApi<Page<TxSummary>>(`/api/v1/transactions?status=FAILED&page=${page}&size=20`);
  return (
    <div className="space-y-4">
      <PageHeader title="Failed transactions" subtitle="Business failures: validation errors or workflow rules. Open one to inspect and retry it." />
      {error && <Alert kind="error">{error}</Alert>}
      <TransactionTable rows={data?.content ?? []} showFailure />
      {data && <Pagination page={page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />}
    </div>
  );
}

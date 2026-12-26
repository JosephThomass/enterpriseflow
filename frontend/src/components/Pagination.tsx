export default function Pagination({ page, totalPages, totalElements, onChange }: {
  page: number;
  totalPages: number;
  totalElements: number;
  onChange: (page: number) => void;
}) {
  return (
    <div className="flex items-center justify-between text-sm text-slate-600">
      <span>{totalElements.toLocaleString()} result{totalElements === 1 ? "" : "s"}</span>
      {totalPages > 1 && (
        <div className="flex items-center gap-2">
          <button disabled={page === 0} onClick={() => onChange(page - 1)}
            className="rounded border border-slate-300 px-2 py-1 disabled:opacity-40">Previous</button>
          <span>Page {page + 1} of {totalPages}</span>
          <button disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}
            className="rounded border border-slate-300 px-2 py-1 disabled:opacity-40">Next</button>
        </div>
      )}
    </div>
  );
}

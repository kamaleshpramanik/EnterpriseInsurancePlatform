interface Props { page: number; totalPages: number; totalItems: number; onPage: (p: number) => void; }

export default function Pager({ page, totalPages, totalItems, onPage }: Props) {
  return (
    <div className="pager">
      <span className="muted">{totalItems} total</span>
      <button className="btn btn-ghost" disabled={page <= 0} onClick={() => onPage(page - 1)}>Previous</button>
      <span>Page {totalPages === 0 ? 0 : page + 1} of {totalPages}</span>
      <button className="btn btn-ghost" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Next</button>
    </div>
  );
}

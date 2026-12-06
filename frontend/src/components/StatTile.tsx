interface Props { label: string; value: string; note?: string; }

export default function StatTile({ label, value, note }: Props) {
  return (
    <div className="tile">
      <div className="tile-label">{label}</div>
      <div className="tile-value">{value}</div>
      {note && <div className="tile-note">{note}</div>}
    </div>
  );
}

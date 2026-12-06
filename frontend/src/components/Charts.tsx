import { useState } from 'react';

/*
 * Small hand-rolled SVG charts. One series each, so no legend box: the card title names it.
 * Marks follow the house spec: bars <= 24px thick, 4px rounded data end, square at the
 * baseline, hairline grid, values on hover and in an accessible table.
 */

interface Datum { label: string; value: number; detail?: string; }

function niceMax(v: number) {
  if (v <= 0) return 1;
  const p = Math.pow(10, Math.floor(Math.log10(v)));
  const n = v / p;
  return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * p;
}

/** Path for a bar with a 4px radius on its data end only. */
function barPath(x: number, y: number, w: number, h: number, horizontal: boolean) {
  const r = Math.min(4, horizontal ? w : h, horizontal ? h / 2 : w / 2);
  if (w <= 0 || h <= 0) return '';
  if (horizontal) {
    return `M${x},${y} h${w - r} a${r},${r} 0 0 1 ${r},${r} v${h - 2 * r} a${r},${r} 0 0 1 ${-r},${r} h${-(w - r)} Z`;
  }
  return `M${x},${y + h} v${-(h - r)} a${r},${r} 0 0 1 ${r},${-r} h${w - 2 * r} a${r},${r} 0 0 1 ${r},${r} v${h - r} Z`;
}

function Tooltip({ x, y, text }: { x: number; y: number; text: string }) {
  return <div className="chart-tip" style={{ left: x, top: y }}>{text}</div>;
}

function DataTable({ data, format, valueLabel }: { data: Datum[]; format: (v: number) => string; valueLabel: string }) {
  return (
    <details className="chart-table">
      <summary>Show as table</summary>
      <table className="table compact">
        <thead><tr><th>Item</th><th className="num">{valueLabel}</th></tr></thead>
        <tbody>{data.map((d) => <tr key={d.label}><td>{d.label}</td><td className="num">{format(d.value)}</td></tr>)}</tbody>
      </table>
    </details>
  );
}

/** Horizontal bars: one measure across a few items, sorted by the caller. */
export function HBarChart({ data, format, valueLabel }: { data: Datum[]; format: (v: number) => string; valueLabel: string }) {
  const [tip, setTip] = useState<{ x: number; y: number; text: string } | null>(null);
  const labelW = 64, valueW = 72, rowH = 36, barH = 20, width = 480;
  const plotW = width - labelW - valueW;
  const max = niceMax(Math.max(...data.map((d) => d.value), 0));
  const height = data.length * rowH + 8;

  return (
    <div className="chart" onMouseLeave={() => setTip(null)}>
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label={`${valueLabel} by item`}>
        {[0, 0.5, 1].map((t) => (
          <line key={t} className="grid" x1={labelW + t * plotW} x2={labelW + t * plotW} y1={0} y2={height - 4} />
        ))}
        {data.map((d, i) => {
          const y = i * rowH + (rowH - barH) / 2;
          const w = (d.value / max) * plotW;
          return (
            <g key={d.label}>
              <text className="axis-label" x={labelW - 10} y={y + barH / 2} textAnchor="end" dominantBaseline="middle">{d.label}</text>
              <path className="bar" d={barPath(labelW, y, w, barH, true)} />
              <text className="value-label" x={labelW + w + 6} y={y + barH / 2} dominantBaseline="middle">{format(d.value)}</text>
              <rect className="hit" x={labelW} y={i * rowH} width={plotW + valueW} height={rowH}
                    onMouseMove={(e) => {
                      const box = (e.currentTarget.ownerSVGElement!.parentElement as HTMLElement).getBoundingClientRect();
                      setTip({ x: e.clientX - box.left, y: e.clientY - box.top, text: `${d.label}: ${format(d.value)}${d.detail ? ' · ' + d.detail : ''}` });
                    }} />
            </g>
          );
        })}
      </svg>
      {tip && <Tooltip {...tip} />}
      <DataTable data={data} format={format} valueLabel={valueLabel} />
    </div>
  );
}

/** Vertical columns over time (e.g. claims per month). */
export function ColumnChart({ data, format, valueLabel, integer }: {
  data: Datum[]; format: (v: number) => string; valueLabel: string; integer?: boolean;
}) {
  const [tip, setTip] = useState<{ x: number; y: number; text: string } | null>(null);
  const width = 560, height = 220, left = 32, bottom = 24, top = 8;
  const plotW = width - left - 8, plotH = height - bottom - top;
  let max = niceMax(Math.max(...data.map((d) => d.value), 0));
  if (integer && max % 2 === 1) max += 1;   // keep the midline on a whole number
  const band = plotW / Math.max(data.length, 1);
  const barW = Math.min(24, band * 0.6);

  return (
    <div className="chart" onMouseLeave={() => setTip(null)}>
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label={`${valueLabel} per month`}>
        {[0, 0.5, 1].map((t) => {
          const y = top + plotH - t * plotH;
          return (
            <g key={t}>
              <line className={t === 0 ? 'baseline' : 'grid'} x1={left} x2={width - 8} y1={y} y2={y} />
              <text className="axis-label" x={left - 6} y={y} textAnchor="end" dominantBaseline="middle">{format(max * t)}</text>
            </g>
          );
        })}
        {data.map((d, i) => {
          const h = (d.value / max) * plotH;
          const x = left + i * band + (band - barW) / 2;
          return (
            <g key={d.label}>
              <path className="bar" d={barPath(x, top + plotH - h, barW, h, false)} />
              {(i % 2 === data.length % 2 || data.length <= 6) && (
                <text className="axis-label" x={x + barW / 2} y={height - 6} textAnchor="middle">{d.label}</text>
              )}
              <rect className="hit" x={left + i * band} y={top} width={band} height={plotH}
                    onMouseMove={(e) => {
                      const box = (e.currentTarget.ownerSVGElement!.parentElement as HTMLElement).getBoundingClientRect();
                      setTip({ x: e.clientX - box.left, y: e.clientY - box.top, text: `${d.label}: ${format(d.value)}${d.detail ? ' · ' + d.detail : ''}` });
                    }} />
            </g>
          );
        })}
      </svg>
      {tip && <Tooltip {...tip} />}
      <DataTable data={data} format={format} valueLabel={valueLabel} />
    </div>
  );
}

import { Loader2, Inbox, X } from 'lucide-react';

export const Spinner = ({ className = '' }) => (
  <div className={`flex items-center justify-center py-12 text-slate-400 ${className}`}><Loader2 className="animate-spin" /></div>
);

export const Empty = ({ title = 'Nothing here yet', children }) => (
  <div className="flex flex-col items-center justify-center gap-2 py-12 text-center text-slate-500">
    <Inbox size={32} className="text-slate-300" />
    <p className="font-medium text-slate-600">{title}</p>
    {children && <div className="text-sm">{children}</div>}
  </div>
);

export const PageHeader = ({ title, subtitle, children }) => (
  <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
    <div>
      <h1 className="text-2xl font-bold text-navy">{title}</h1>
      {subtitle && <p className="mt-1 text-sm text-slate-500">{subtitle}</p>}
    </div>
    <div className="flex gap-2">{children}</div>
  </div>
);

export function Modal({ open, title, onClose, children, footer }) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-40 flex items-center justify-center bg-navy/50 p-4" onMouseDown={onClose}>
      <div className="card w-full max-w-lg" onMouseDown={(e) => e.stopPropagation()}>
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3">
          <h2 className="font-semibold text-navy">{title}</h2>
          <button onClick={onClose} aria-label="Close"><X size={18} /></button>
        </div>
        <div className="space-y-4 p-5">{children}</div>
        {footer && <div className="flex justify-end gap-2 border-t border-slate-200 px-5 py-3">{footer}</div>}
      </div>
    </div>
  );
}

export function Pagination({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null;
  return (
    <div className="flex items-center justify-end gap-2 border-t border-slate-100 px-4 py-3 text-sm">
      <button className="btn-outline px-3 py-1" disabled={page <= 0} onClick={() => onChange(page - 1)}>Prev</button>
      <span className="text-slate-500">Page {page + 1} of {totalPages}</span>
      <button className="btn-outline px-3 py-1" disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)}>Next</button>
    </div>
  );
}

export const StatCard = ({ icon: Icon, label, value, tone = 'teal', hint }) => {
  const tones = { teal: 'bg-teal-50 text-teal', navy: 'bg-slate-100 text-navy', red: 'bg-red-50 text-red-600', amber: 'bg-amber-50 text-amber-600' };
  return (
    <div className="card flex items-center gap-4 p-5">
      <div className={`rounded-lg p-3 ${tones[tone]}`}><Icon size={22} /></div>
      <div>
        <p className="text-sm text-slate-500">{label}</p>
        <p className="text-2xl font-bold text-navy">{value ?? '—'}</p>
        {hint && <p className="text-xs text-slate-400">{hint}</p>}
      </div>
    </div>
  );
};

/** Horizontal bars for real counts. */
export function BarList({ title, rows, colorFor }) {
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <div className="card p-5">
      <h3 className="mb-4 font-semibold text-navy">{title}</h3>
      {rows.every((r) => r.value === 0) ? <p className="text-sm text-slate-400">No data yet</p> : (
        <div className="space-y-3">
          {rows.map((r) => (
            <div key={r.label}>
              <div className="mb-1 flex justify-between text-sm"><span className="text-slate-600">{r.label}</span><span className="font-semibold text-navy">{r.value}</span></div>
              <div className="h-2 rounded-full bg-slate-100">
                <div className={`h-2 rounded-full ${colorFor ? colorFor(r) : 'bg-teal'}`} style={{ width: `${(r.value / max) * 100}%` }} />
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

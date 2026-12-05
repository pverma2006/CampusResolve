export const fmtDate = (v) => (v ? new Date(v).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '—');
export const fmtDay = (v) => (v ? new Date(v).toLocaleDateString('en-IN', { dateStyle: 'medium' }) : '—');
export const label = (s) => (s ? s.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase()) : '');
export const fmtSize = (b) => (b < 1024 ? `${b} B` : b < 1048576 ? `${(b / 1024).toFixed(1)} KB` : `${(b / 1048576).toFixed(1)} MB`);

/** "due in 5h" / "overdue by 2d" */
export function dueIn(due) {
  if (!due) return '';
  const diff = new Date(due).getTime() - Date.now();
  const abs = Math.abs(diff);
  const h = Math.round(abs / 3600000);
  const txt = h < 48 ? `${h}h` : `${Math.round(h / 24)}d`;
  return diff >= 0 ? `due in ${txt}` : `overdue by ${txt}`;
}

export const ROLE_LABEL = { STUDENT: 'Student', FACULTY: 'Faculty', HOD: 'Head of Department', ADMIN: 'Higher Authority' };

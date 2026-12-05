import { ShieldAlert } from 'lucide-react';
import { label } from '../utils/format';

const PRIORITY = {
  CRITICAL: 'bg-red-100 text-red-700 ring-1 ring-red-300',
  HIGH: 'bg-orange-100 text-orange-700',
  MEDIUM: 'bg-amber-100 text-amber-700',
  LOW: 'bg-slate-100 text-slate-600',
};
const STATUS = {
  SUBMITTED: 'bg-slate-100 text-slate-700',
  UNDER_REVIEW: 'bg-sky-100 text-sky-700',
  ASSIGNED: 'bg-indigo-100 text-indigo-700',
  IN_PROGRESS: 'bg-blue-100 text-blue-700',
  RESOLVED: 'bg-teal-100 text-teal-700',
  REJECTED: 'bg-rose-100 text-rose-700',
  REOPENED: 'bg-purple-100 text-purple-700',
  ESCALATED: 'bg-red-100 text-red-700',
};

export const PriorityBadge = ({ value }) => (
  <span className={`badge ${PRIORITY[value] || ''}`}>
    {value === 'CRITICAL' && <ShieldAlert size={12} />}{label(value)}
  </span>
);
export const StatusBadge = ({ value }) => <span className={`badge ${STATUS[value] || ''}`}>{label(value)}</span>;

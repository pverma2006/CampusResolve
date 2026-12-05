import { Link } from 'react-router-dom';
import { EyeOff, Lock } from 'lucide-react';
import { PriorityBadge, StatusBadge } from '../components/Badges';
import { dueIn, fmtDay } from '../utils/format';

export default function ComplaintTable({ rows, showAssignee = true }) {
  return (
    <div className="overflow-x-auto">
      <table className="min-w-full divide-y divide-slate-100">
        <thead className="bg-slate-50">
          <tr>
            <th className="th">Ticket</th><th className="th">Title</th><th className="th">Priority</th>
            <th className="th">Status</th><th className="th">SLA</th>{showAssignee && <th className="th">Handler</th>}<th className="th">Filed</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {rows.map((c) => (
            <tr key={c.id} className={`hover:bg-slate-50 ${c.priority === 'CRITICAL' ? 'bg-red-50/40' : ''}`}>
              <td className="td whitespace-nowrap font-mono text-xs">
                <Link to={`/complaints/${c.id}`} className="font-semibold text-teal hover:underline">{c.ticketNo}</Link>
              </td>
              <td className="td">
                <Link to={`/complaints/${c.id}`} className="font-medium text-navy hover:underline">{c.title}</Link>
                <div className="flex items-center gap-2 text-xs text-slate-400">
                  {c.categoryName}{c.departmentCode && ` · ${c.departmentCode}`}
                  {c.anonymous && <span className="flex items-center gap-0.5"><EyeOff size={11} />Anonymous</span>}
                  {c.confidential && <span className="flex items-center gap-0.5 text-red-500"><Lock size={11} />Confidential</span>}
                </div>
              </td>
              <td className="td"><PriorityBadge value={c.priority} /></td>
              <td className="td"><StatusBadge value={c.status} /></td>
              <td className={`td whitespace-nowrap text-xs ${c.overdue ? 'font-semibold text-red-600' : 'text-slate-500'}`}>
                {['RESOLVED', 'REJECTED'].includes(c.status) ? '—' : dueIn(c.dueDate)}
              </td>
              {showAssignee && <td className="td text-xs">{c.assigneeName || <span className="text-slate-400">Unassigned</span>}</td>}
              <td className="td whitespace-nowrap text-xs text-slate-500">{fmtDay(c.createdAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

import { useEffect, useState } from 'react';
import api, { errorMessage } from '../../api/client';
import { useToast } from '../../components/Toast';
import { Empty, PageHeader, Pagination, Spinner } from '../../components/ui';
import { fmtDate } from '../../utils/format';

const ACTIONS = ['', 'LOGIN', 'LOGIN_FAILED', 'REGISTER', 'COMPLAINT_CREATE', 'VIEW_CONFIDENTIAL_IDENTITY', 'STATUS_CHANGE', 'ASSIGN',
  'ESCALATE', 'AUTO_ESCALATE', 'COMPLAINT_REOPEN', 'FEEDBACK', 'EVIDENCE_UPLOAD', 'EVIDENCE_DOWNLOAD', 'BULK_IMPORT',
  'USER_CREATE', 'USER_UPDATE', 'PASSWORD_RESET', 'PASSWORD_CHANGE', 'DEPARTMENT_CREATE', 'DEPARTMENT_UPDATE', 'CATEGORY_CREATE', 'CATEGORY_UPDATE'];

export default function AuditLogs() {
  const toast = useToast();
  const [action, setAction] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);

  useEffect(() => {
    setData(null);
    api.get('/admin/audit-logs', { params: { page, size: 50, ...(action ? { action } : {}) } })
      .then((r) => setData(r.data)).catch((e) => toast.error(errorMessage(e)));
  }, [page, action, toast]);

  return (
    <div>
      <PageHeader title="Audit logs" subtitle="Append-only record of sign-ins, confidential identity access, status changes and imports." />
      <div className="card mb-4 p-4">
        <select className="input w-auto" value={action} onChange={(e) => { setPage(0); setAction(e.target.value); }}>
          {ACTIONS.map((a) => <option key={a} value={a}>{a || 'All actions'}</option>)}
        </select>
      </div>
      <div className="card overflow-x-auto">
        {!data ? <Spinner /> : data.content.length === 0 ? <Empty title="No audit entries" /> : (
          <table className="min-w-full divide-y divide-slate-100">
            <thead className="bg-slate-50"><tr><th className="th">Time</th><th className="th">Actor</th><th className="th">Action</th><th className="th">Entity</th><th className="th">Details</th><th className="th">IP</th></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {data.content.map((a) => (
                <tr key={a.id} className={a.action === 'VIEW_CONFIDENTIAL_IDENTITY' ? 'bg-red-50/50' : ''}>
                  <td className="td whitespace-nowrap text-xs">{fmtDate(a.createdAt)}</td>
                  <td className="td text-xs">{a.actorEmail || 'SYSTEM'}<div className="text-slate-400">{a.actorRole}</div></td>
                  <td className="td font-mono text-xs font-semibold text-navy">{a.action}</td>
                  <td className="td text-xs">{a.entityType ? `${a.entityType} #${a.entityId ?? ''}` : '—'}</td>
                  <td className="td max-w-md break-all font-mono text-[11px] text-slate-500">{a.details}</td>
                  <td className="td text-xs text-slate-400">{a.ipAddress}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
      </div>
    </div>
  );
}

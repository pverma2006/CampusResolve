import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Play } from 'lucide-react';
import api, { errorMessage } from '../../api/client';
import { useToast } from '../../components/Toast';
import { Empty, PageHeader, Pagination, Spinner } from '../../components/ui';
import { fmtDate, label } from '../../utils/format';

export default function Escalations() {
  const toast = useToast();
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [busy, setBusy] = useState(false);

  const load = () => api.get('/admin/escalations', { params: { page, size: 20 } }).then((r) => setData(r.data)).catch((e) => toast.error(errorMessage(e)));
  useEffect(() => { load(); }, [page]); // eslint-disable-line react-hooks/exhaustive-deps

  const runNow = async () => {
    setBusy(true);
    try { const r = await api.post('/admin/escalations/run'); toast.success(r.data.message); load(); }
    catch (e) { toast.error(errorMessage(e)); } finally { setBusy(false); }
  };

  return (
    <div>
      <PageHeader title="Escalations" subtitle="Overdue tickets are auto-escalated every 15 minutes (Faculty → HOD → Higher Authority).">
        <button className="btn-navy" onClick={runNow} disabled={busy}><Play size={16} />Run SLA check now</button>
      </PageHeader>
      <div className="card overflow-x-auto">
        {!data ? <Spinner /> : data.content.length === 0 ? <Empty title="No escalations yet" /> : (
          <table className="min-w-full divide-y divide-slate-100">
            <thead className="bg-slate-50"><tr><th className="th">When</th><th className="th">Ticket</th><th className="th">Level</th><th className="th">From status</th><th className="th">To</th><th className="th">Trigger</th><th className="th">By</th><th className="th">Reason</th></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {data.content.map((e) => (
                <tr key={e.id}>
                  <td className="td whitespace-nowrap text-xs">{fmtDate(e.createdAt)}</td>
                  <td className="td font-mono text-xs"><Link className="text-teal hover:underline" to={`/complaints/${e.complaintId}`}>{e.ticketNo}</Link></td>
                  <td className="td">L{e.fromLevel} → L{e.toLevel}</td><td className="td text-xs">{label(e.fromStatus)}</td>
                  <td className="td text-xs">{label(e.escalatedToRole)}{e.escalatedToName && <div className="text-slate-400">{e.escalatedToName}</div>}</td>
                  <td className="td"><span className={`badge ${e.triggerType === 'AUTO' ? 'bg-amber-100 text-amber-700' : 'bg-sky-100 text-sky-700'}`}>{e.triggerType}</span></td>
                  <td className="td text-xs">{e.escalatedByName}</td><td className="td max-w-sm text-xs text-slate-500">{e.reason}</td>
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

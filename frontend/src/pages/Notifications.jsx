import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCheck } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { useToast } from '../components/Toast';
import { Empty, PageHeader, Pagination, Spinner } from '../components/ui';
import { fmtDate, label } from '../utils/format';

export default function Notifications() {
  const toast = useToast();
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);

  const load = () => api.get('/notifications', { params: { page, size: 20 } }).then((r) => setData(r.data)).catch((e) => toast.error(errorMessage(e)));
  useEffect(() => { load(); }, [page]); // eslint-disable-line react-hooks/exhaustive-deps

  const openItem = async (n) => {
    if (!n.read) await api.post(`/notifications/${n.id}/read`).catch(() => {});
    if (n.complaintId) navigate(`/complaints/${n.complaintId}`);
    else if (n.type === 'NEW_MESSAGE') navigate('/connect');
    else load();
  };

  return (
    <div className="mx-auto max-w-3xl">
      <PageHeader title="Notifications">
        <button className="btn-outline" onClick={() => api.post('/notifications/read-all').then(load)}><CheckCheck size={16} />Mark all read</button>
      </PageHeader>
      <div className="card divide-y divide-slate-100">
        {!data ? <Spinner /> : data.content.length === 0 ? <Empty title="No notifications" /> : data.content.map((n) => (
          <button key={n.id} onClick={() => openItem(n)} className={`block w-full px-5 py-4 text-left hover:bg-slate-50 ${n.read ? '' : 'bg-teal-50/60'}`}>
            <div className="flex items-center justify-between gap-2">
              <span className={`text-sm ${n.read ? 'text-slate-700' : 'font-semibold text-navy'}`}>{n.title}</span>
              <span className="shrink-0 text-xs text-slate-400">{fmtDate(n.createdAt)}</span>
            </div>
            <p className="text-sm text-slate-500">{n.message}</p>
            <p className="mt-1 text-xs text-teal">{label(n.type)}</p>
          </button>
        ))}
        {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
      </div>
    </div>
  );
}

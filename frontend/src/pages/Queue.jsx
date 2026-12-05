import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { Empty, PageHeader, Pagination, Spinner } from '../components/ui';
import ComplaintTable from './ComplaintTable';
import { label } from '../utils/format';

const STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'ASSIGNED', 'IN_PROGRESS', 'REOPENED', 'ESCALATED', 'RESOLVED', 'REJECTED'];

export default function Queue() {
  const { user } = useAuth();
  const [filters, setFilters] = useState({ scope: 'open', status: '', departmentId: '', confidential: '' });
  const [departments, setDepartments] = useState([]);
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const isAdmin = user.role === 'ADMIN';

  useEffect(() => { if (isAdmin) api.get('/departments').then((r) => setDepartments(r.data)); }, [isAdmin]);
  useEffect(() => {
    setData(null);
    const params = { page, size: 20, scope: filters.scope };
    if (filters.status) params.status = filters.status;
    if (filters.departmentId) params.departmentId = filters.departmentId;
    if (filters.confidential) params.confidential = filters.confidential;
    api.get('/complaints/queue', { params }).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [page, filters]);

  const set = (k) => (e) => { setPage(0); setFilters({ ...filters, [k]: e.target.value }); };
  const title = { FACULTY: 'My queue', HOD: 'Department queue', ADMIN: 'All complaints' }[user.role];

  return (
    <div>
      <PageHeader title={title} subtitle="Sorted by priority (Critical → Low), then by SLA due date." />
      <div className="card mb-4 flex flex-wrap gap-3 p-4">
        <select className="input w-auto" value={filters.scope} onChange={set('scope')}>
          <option value="open">Open</option><option value="closed">Closed</option><option value="all">All</option>
        </select>
        <select className="input w-auto" value={filters.status} onChange={set('status')}>
          <option value="">Any status</option>
          {STATUSES.map((s) => <option key={s} value={s}>{label(s)}</option>)}
        </select>
        {isAdmin && (
          <>
            <select className="input w-auto" value={filters.departmentId} onChange={set('departmentId')}>
              <option value="">All departments</option>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
            </select>
            <select className="input w-auto" value={filters.confidential} onChange={set('confidential')}>
              <option value="">All tickets</option><option value="true">Confidential (CRITICAL) only</option><option value="false">Non-confidential</option>
            </select>
          </>
        )}
      </div>
      <div className="card">
        {error ? <p className="p-6 text-red-600">{error}</p> : !data ? <Spinner /> : data.content.length === 0
          ? <Empty title="No complaints match these filters" />
          : <><ComplaintTable rows={data.content} /><Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} /></>}
      </div>
    </div>
  );
}

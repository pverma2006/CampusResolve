import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FilePlus2 } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { Empty, PageHeader, Pagination, Spinner } from '../components/ui';
import ComplaintTable from './ComplaintTable';

export default function MyComplaints() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setData(null);
    api.get('/complaints/mine', { params: { page, size: 15 } }).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)));
  }, [page]);

  return (
    <div>
      <PageHeader title="My complaints" subtitle="Track status and SLA deadlines.">
        <Link to="/complaints/new" className="btn-primary"><FilePlus2 size={16} />New complaint</Link>
      </PageHeader>
      <div className="card">
        {error ? <p className="p-6 text-red-600">{error}</p> : !data ? <Spinner /> : data.content.length === 0
          ? <Empty title="You haven't raised any complaints"><Link to="/complaints/new" className="text-teal">Raise one now</Link></Empty>
          : <><ComplaintTable rows={data.content} /><Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} /></>}
      </div>
    </div>
  );
}

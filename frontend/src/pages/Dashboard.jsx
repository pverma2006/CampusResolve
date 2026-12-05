import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, CheckCircle2, Clock, FileText, ShieldAlert, Star, TrendingUp, Timer, FilePlus2 } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { BarList, PageHeader, Spinner, StatCard } from '../components/ui';
import { label, ROLE_LABEL } from '../utils/format';

const PRIORITY_COLOR = { CRITICAL: 'bg-red-500', HIGH: 'bg-orange-500', MEDIUM: 'bg-amber-400', LOW: 'bg-slate-400' };

export default function Dashboard() {
  const { user } = useAuth();
  const [s, setS] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get('/dashboard').then((r) => setS(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  if (error) return <div className="card p-6 text-red-600">{error}</div>;
  if (!s) return <Spinner />;

  const statusRows = Object.entries(s.byStatus).map(([k, v]) => ({ label: label(k), value: v }));
  const priorityRows = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((p) => ({ label: label(p), key: p, value: s.byPriority[p] || 0 }));

  return (
    <div>
      <PageHeader title={`Welcome, ${user.fullName.split(' ')[0]}`} subtitle={`${ROLE_LABEL[user.role]} dashboard · live figures`}>
        {user.role === 'STUDENT' && <Link to="/complaints/new" className="btn-primary"><FilePlus2 size={16} />New complaint</Link>}
        {user.role !== 'STUDENT' && <Link to="/queue" className="btn-navy">Open queue</Link>}
      </PageHeader>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard icon={FileText} label="Total complaints" value={s.total} tone="navy" />
        <StatCard icon={Clock} label="Open" value={s.open} tone="amber" />
        <StatCard icon={CheckCircle2} label="Resolved" value={s.resolved} hint={`${s.rejected} rejected`} />
        <StatCard icon={AlertTriangle} label="Overdue (SLA breached)" value={s.overdue} tone="red" hint={`${s.escalated} escalated`} />
      </div>

      {(s.avgResolutionHours != null || s.avgRating != null || s.confidentialOpen != null) && (
        <div className="mt-4 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {s.confidentialOpen != null && <StatCard icon={ShieldAlert} label="Open CRITICAL / confidential" value={s.confidentialOpen} tone="red" />}
          {s.avgResolutionHours != null && <StatCard icon={Timer} label="Avg. resolution time" value={`${s.avgResolutionHours} h`} tone="navy" />}
          {s.avgRating != null && <StatCard icon={Star} label="Avg. student rating" value={`${s.avgRating} / 5`} tone="amber" />}
          {s.escalationsLast7Days != null && <StatCard icon={TrendingUp} label="Escalations (7 days)" value={s.escalationsLast7Days} hint={`${s.newLast7Days} new complaints`} />}
        </div>
      )}

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <BarList title="By priority" rows={priorityRows} colorFor={(r) => PRIORITY_COLOR[r.key]} />
        <BarList title="By status" rows={statusRows} />
        {s.byCategory && <BarList title="By category" rows={s.byCategory.map((r) => ({ label: r.label, value: r.total }))} />}
        {s.byDepartment && <BarList title="By department" rows={s.byDepartment.map((r) => ({ label: r.label, value: r.total }))} colorFor={() => 'bg-navy'} />}
        {s.userCounts && (
          <div className="card p-5">
            <h3 className="mb-4 font-semibold text-navy">Users</h3>
            <div className="grid grid-cols-2 gap-3">
              {Object.entries(s.userCounts).map(([k, v]) => (
                <div key={k} className="rounded-lg bg-slate-50 p-3"><p className="text-xs text-slate-500">{ROLE_LABEL[k] || k}</p><p className="text-xl font-bold text-navy">{v}</p></div>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

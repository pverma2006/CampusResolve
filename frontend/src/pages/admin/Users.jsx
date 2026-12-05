import { useEffect, useState } from 'react';
import { KeyRound, Pencil, UserPlus } from 'lucide-react';
import api, { errorMessage } from '../../api/client';
import { useToast } from '../../components/Toast';
import { Empty, Modal, PageHeader, Pagination, Spinner } from '../../components/ui';
import { fmtDate, ROLE_LABEL } from '../../utils/format';

const ROLES = ['STUDENT', 'FACULTY', 'HOD', 'ADMIN'];
const EMPTY = { fullName: '', email: '', role: 'FACULTY', departmentId: '', designation: '', rollNo: '', mobileNo: '', password: '' };

export default function Users() {
  const toast = useToast();
  const [filters, setFilters] = useState({ role: '', departmentId: '', q: '' });
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [departments, setDepartments] = useState([]);
  const [modal, setModal] = useState(null);
  const [form, setForm] = useState(EMPTY);

  const load = () => {
    const params = { page, size: 20 };
    Object.entries(filters).forEach(([k, v]) => { if (v) params[k] = v; });
    api.get('/admin/users', { params }).then((r) => setData(r.data)).catch((e) => toast.error(errorMessage(e)));
  };
  useEffect(() => { api.get('/admin/departments').then((r) => setDepartments(r.data)); }, []);
  useEffect(() => { load(); }, [page, filters]); // eslint-disable-line react-hooks/exhaustive-deps

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });
  const save = async () => {
    try {
      if (modal === 'create') {
        const payload = { ...form, departmentId: form.departmentId ? Number(form.departmentId) : null, password: form.password || null };
        await api.post('/admin/users', payload);
        toast.success('User created');
      } else {
        await api.patch(`/admin/users/${form.id}`, {
          fullName: form.fullName, mobileNo: form.mobileNo || '', role: form.role, designation: form.designation || '',
          departmentId: form.departmentId ? Number(form.departmentId) : null, active: form.active,
        });
        toast.success('User updated');
      }
      setModal(null);
      load();
    } catch (e) { toast.error(errorMessage(e)); }
  };
  const reset = async (u) => {
    if (!window.confirm(`Reset ${u.fullName}'s password to the default?`)) return;
    try { const r = await api.post(`/admin/users/${u.id}/reset-password`); toast.success(r.data.message); } catch (e) { toast.error(errorMessage(e)); }
  };

  return (
    <div>
      <PageHeader title="Users" subtitle="Create faculty, HOD and admin accounts; activate or deactivate users.">
        <button className="btn-primary" onClick={() => { setForm(EMPTY); setModal('create'); }}><UserPlus size={16} />Add user</button>
      </PageHeader>
      <div className="card mb-4 flex flex-wrap gap-3 p-4">
        <input className="input max-w-xs" placeholder="Search name, email, roll no" value={filters.q} onChange={(e) => { setPage(0); setFilters({ ...filters, q: e.target.value }); }} />
        <select className="input w-auto" value={filters.role} onChange={(e) => { setPage(0); setFilters({ ...filters, role: e.target.value }); }}>
          <option value="">All roles</option>{ROLES.map((r) => <option key={r} value={r}>{ROLE_LABEL[r]}</option>)}
        </select>
        <select className="input w-auto" value={filters.departmentId} onChange={(e) => { setPage(0); setFilters({ ...filters, departmentId: e.target.value }); }}>
          <option value="">All departments</option>{departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
        </select>
      </div>
      <div className="card overflow-x-auto">
        {!data ? <Spinner /> : data.content.length === 0 ? <Empty title="No users found" /> : (
          <table className="min-w-full divide-y divide-slate-100">
            <thead className="bg-slate-50"><tr><th className="th">Name</th><th className="th">Email</th><th className="th">Role</th><th className="th">Dept</th><th className="th">Roll No</th><th className="th">Status</th><th className="th">Last login</th><th className="th" /></tr></thead>
            <tbody className="divide-y divide-slate-100">
              {data.content.map((u) => (
                <tr key={u.id}>
                  <td className="td font-medium text-navy">{u.fullName}<div className="text-xs text-slate-400">{u.designation}</div></td>
                  <td className="td">{u.email}</td><td className="td">{ROLE_LABEL[u.role]}</td><td className="td">{u.departmentCode || '—'}</td>
                  <td className="td font-mono text-xs">{u.rollNo || '—'}</td>
                  <td className="td">{u.active ? <span className="badge bg-teal-100 text-teal-700">Active</span> : <span className="badge bg-slate-200 text-slate-600">Inactive</span>}</td>
                  <td className="td text-xs text-slate-500">{fmtDate(u.lastLoginAt)}</td>
                  <td className="td whitespace-nowrap">
                    <button className="mr-3 text-slate-500 hover:text-teal" title="Edit" onClick={() => { setForm({ ...u, departmentId: u.departmentId || '' }); setModal('edit'); }}><Pencil size={16} /></button>
                    <button className="text-slate-500 hover:text-teal" title="Reset password" onClick={() => reset(u)}><KeyRound size={16} /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
      </div>

      <Modal open={!!modal} title={modal === 'create' ? 'Add user' : 'Edit user'} onClose={() => setModal(null)} footer={<button className="btn-primary" onClick={save}>Save</button>}>
        <input className="input" placeholder="Full name" value={form.fullName} onChange={set('fullName')} />
        {modal === 'create' && <input className="input" type="email" placeholder="Email" value={form.email} onChange={set('email')} />}
        <div className="grid grid-cols-2 gap-3">
          <select className="input" value={form.role} onChange={set('role')}>{ROLES.map((r) => <option key={r} value={r}>{ROLE_LABEL[r]}</option>)}</select>
          <select className="input" value={form.departmentId} onChange={set('departmentId')}>
            <option value="">No department</option>{departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
          </select>
        </div>
        <div className="grid grid-cols-2 gap-3">
          <input className="input" placeholder="Designation" value={form.designation || ''} onChange={set('designation')} />
          <input className="input" placeholder="Mobile No" value={form.mobileNo || ''} onChange={set('mobileNo')} />
        </div>
        {modal === 'create' && form.role === 'STUDENT' && <input className="input" placeholder="Roll No" value={form.rollNo} onChange={set('rollNo')} />}
        {modal === 'create' && <input className="input" type="password" placeholder="Password (blank = default, must change at login)" value={form.password} onChange={set('password')} />}
        {modal === 'edit' && <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="accent-teal" checked={!!form.active} onChange={set('active')} />Active</label>}
      </Modal>
    </div>
  );
}

import { useEffect, useState } from 'react';
import { Pencil, Plus } from 'lucide-react';
import api, { errorMessage } from '../../api/client';
import { useToast } from '../../components/Toast';
import { Modal, PageHeader, Spinner } from '../../components/ui';
import { PriorityBadge } from '../../components/Badges';
import { label } from '../../utils/format';

const EMPTY_DEPT = { code: '', name: '', aliases: '', active: true };
const EMPTY_CAT = { name: '', description: '', defaultPriority: 'MEDIUM', slaHours: 120, routingTarget: 'FACULTY', confidential: false, keywords: '', active: true };

export default function ReferenceData() {
  const toast = useToast();
  const [depts, setDepts] = useState(null);
  const [cats, setCats] = useState(null);
  const [modal, setModal] = useState(null);
  const [form, setForm] = useState({});

  const load = () => {
    api.get('/admin/departments').then((r) => setDepts(r.data));
    api.get('/admin/categories').then((r) => setCats(r.data));
  };
  useEffect(load, []);

  const set = (k) => (e) => {
    const v = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
    const next = { ...form, [k]: v };
    if (k === 'defaultPriority' && v === 'CRITICAL') Object.assign(next, { routingTarget: 'ADMIN', confidential: true, slaHours: Math.min(Number(next.slaHours) || 24, 24) });
    setForm(next);
  };
  const save = async () => {
    try {
      const isDept = modal.startsWith('dept');
      const base = isDept ? '/admin/departments' : '/admin/categories';
      const body = isDept ? form : { ...form, slaHours: Number(form.slaHours) };
      if (form.id) await api.put(`${base}/${form.id}`, body); else await api.post(base, body);
      toast.success('Saved');
      setModal(null);
      load();
    } catch (e) { toast.error(errorMessage(e)); }
  };

  return (
    <div className="space-y-8">
      <div>
        <PageHeader title="Departments" subtitle="Aliases map Excel 'Branch' values (comma-separated, e.g. CS, COMPUTER SCIENCE).">
          <button className="btn-primary" onClick={() => { setForm(EMPTY_DEPT); setModal('dept'); }}><Plus size={16} />Department</button>
        </PageHeader>
        <div className="card overflow-x-auto">
          {!depts ? <Spinner /> : (
            <table className="min-w-full divide-y divide-slate-100">
              <thead className="bg-slate-50"><tr><th className="th">Code</th><th className="th">Name</th><th className="th">Aliases</th><th className="th">Active</th><th className="th" /></tr></thead>
              <tbody className="divide-y divide-slate-100">
                {depts.map((d) => (
                  <tr key={d.id}>
                    <td className="td font-semibold text-navy">{d.code}</td><td className="td">{d.name}</td>
                    <td className="td text-xs text-slate-500">{d.aliases}</td><td className="td">{d.active ? 'Yes' : 'No'}</td>
                    <td className="td"><button className="text-slate-500 hover:text-teal" onClick={() => { setForm({ ...d, aliases: d.aliases || '' }); setModal('dept'); }}><Pencil size={16} /></button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>

      <div>
        <PageHeader title="Complaint categories" subtitle="CRITICAL categories always route to the Higher Authority and are hidden from faculty and HOD.">
          <button className="btn-primary" onClick={() => { setForm(EMPTY_CAT); setModal('cat'); }}><Plus size={16} />Category</button>
        </PageHeader>
        <div className="card overflow-x-auto">
          {!cats ? <Spinner /> : (
            <table className="min-w-full divide-y divide-slate-100">
              <thead className="bg-slate-50"><tr><th className="th">Name</th><th className="th">Priority</th><th className="th">SLA</th><th className="th">Routed to</th><th className="th">Confidential</th><th className="th">Keywords</th><th className="th" /></tr></thead>
              <tbody className="divide-y divide-slate-100">
                {cats.map((c) => (
                  <tr key={c.id} className={c.active ? '' : 'opacity-50'}>
                    <td className="td font-medium text-navy">{c.name}</td><td className="td"><PriorityBadge value={c.defaultPriority} /></td>
                    <td className="td">{c.slaHours}h</td><td className="td">{label(c.routingTarget)}</td><td className="td">{c.confidential ? 'Yes' : 'No'}</td>
                    <td className="td max-w-xs truncate text-xs text-slate-500" title={c.keywords}>{c.keywords}</td>
                    <td className="td"><button className="text-slate-500 hover:text-teal" onClick={() => { setForm({ ...c, description: c.description || '', keywords: c.keywords || '' }); setModal('cat'); }}><Pencil size={16} /></button></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      </div>

      <Modal open={modal === 'dept'} title={form.id ? 'Edit department' : 'New department'} onClose={() => setModal(null)} footer={<button className="btn-primary" onClick={save}>Save</button>}>
        <input className="input" placeholder="Code (e.g. CSE)" value={form.code || ''} onChange={set('code')} />
        <input className="input" placeholder="Name" value={form.name || ''} onChange={set('name')} />
        <input className="input" placeholder="Aliases (comma-separated)" value={form.aliases || ''} onChange={set('aliases')} />
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="accent-teal" checked={!!form.active} onChange={set('active')} />Active</label>
      </Modal>

      <Modal open={modal === 'cat'} title={form.id ? 'Edit category' : 'New category'} onClose={() => setModal(null)} footer={<button className="btn-primary" onClick={save}>Save</button>}>
        <input className="input" placeholder="Name" value={form.name || ''} onChange={set('name')} />
        <input className="input" placeholder="Description" value={form.description || ''} onChange={set('description')} />
        <div className="grid grid-cols-3 gap-3">
          <select className="input" value={form.defaultPriority} onChange={set('defaultPriority')}>{['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((p) => <option key={p}>{p}</option>)}</select>
          <input className="input" type="number" min={1} max={720} value={form.slaHours} onChange={set('slaHours')} title="SLA hours" />
          <select className="input" value={form.routingTarget} onChange={set('routingTarget')} disabled={form.defaultPriority === 'CRITICAL'}>
            {['FACULTY', 'HOD', 'ADMIN'].map((r) => <option key={r}>{r}</option>)}
          </select>
        </div>
        <textarea className="input" placeholder="Severe keywords (comma-separated, CRITICAL only)" value={form.keywords || ''} onChange={set('keywords')} />
        <div className="flex gap-6 text-sm">
          <label className="flex items-center gap-2"><input type="checkbox" className="accent-teal" checked={!!form.confidential} disabled={form.defaultPriority === 'CRITICAL'} onChange={set('confidential')} />Confidential</label>
          <label className="flex items-center gap-2"><input type="checkbox" className="accent-teal" checked={!!form.active} onChange={set('active')} />Active</label>
        </div>
      </Modal>
    </div>
  );
}

import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { EyeOff, ShieldAlert, Send, Paperclip } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { PageHeader } from '../components/ui';
import { PriorityBadge } from '../components/Badges';

const SLA_TEXT = { CRITICAL: 'within 24 hours', HIGH: 'within 48 hours', MEDIUM: 'in 5–7 days', LOW: 'in 7–10 days' };

export default function NewComplaint() {
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [categories, setCategories] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [files, setFiles] = useState([]);
  const [busy, setBusy] = useState(false);
  const [errors, setErrors] = useState({});
  const [form, setForm] = useState({
    title: '', description: '', categoryId: '', departmentId: user.departmentId || '', anonymous: false,
    accusedDescription: '', incidentDate: '', incidentLocation: '',
  });

  useEffect(() => {
    api.get('/categories').then((r) => setCategories(r.data));
    api.get('/departments').then((r) => setDepartments(r.data));
  }, []);

  const category = useMemo(() => categories.find((c) => String(c.id) === String(form.categoryId)), [categories, form.categoryId]);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true); setErrors({});
    try {
      const payload = {
        ...form,
        categoryId: Number(form.categoryId),
        departmentId: form.departmentId ? Number(form.departmentId) : null,
        incidentDate: form.incidentDate || null,
      };
      const { data } = await api.post('/complaints', payload);
      for (const f of files) {
        const fd = new FormData();
        fd.append('file', f);
        try { await api.post(`/complaints/${data.id}/evidence`, fd); } catch (err) { toast.error(`${f.name}: ${errorMessage(err)}`); }
      }
      toast.success(`Complaint ${data.ticketNo} submitted`);
      navigate(`/complaints/${data.id}`);
    } catch (err) {
      setErrors(err.response?.data?.fieldErrors || {});
      toast.error(errorMessage(err, 'Could not submit complaint'));
    } finally { setBusy(false); }
  };

  const err = (k) => errors[k] && <p className="mt-1 text-xs text-red-600">{errors[k]}</p>;

  return (
    <div className="mx-auto max-w-3xl">
      <PageHeader title="Raise a complaint" subtitle="Your complaint is routed automatically by its seriousness." />
      <form onSubmit={submit} className="card space-y-5 p-6">
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="label">Category</label>
            <select className="input" required value={form.categoryId} onChange={set('categoryId')}>
              <option value="">Select a category</option>
              {['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].map((p) => (
                <optgroup key={p} label={p}>
                  {categories.filter((c) => c.defaultPriority === p).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                </optgroup>
              ))}
            </select>
            {err('categoryId')}
          </div>
          <div>
            <label className="label">Department concerned</label>
            <select className="input" value={form.departmentId} onChange={set('departmentId')}>
              {departments.map((d) => <option key={d.id} value={d.id}>{d.code} – {d.name}</option>)}
            </select>
          </div>
        </div>

        {category && (
          <div className={`flex items-start gap-3 rounded-lg p-3 text-sm ${category.defaultPriority === 'CRITICAL' ? 'bg-red-50 text-red-800' : 'bg-teal-50 text-teal-700'}`}>
            {category.defaultPriority === 'CRITICAL' ? <ShieldAlert size={18} className="mt-0.5 shrink-0" /> : null}
            <div>
              <div className="mb-1 flex items-center gap-2"><PriorityBadge value={category.defaultPriority} /> Expected action {SLA_TEXT[category.defaultPriority]}</div>
              {category.defaultPriority === 'CRITICAL'
                ? 'This goes directly to the Higher Authority and is hidden from faculty and HOD. Your verified details are shared only with the Higher Authority so they can act quickly and keep you safe — even if you choose anonymous.'
                : category.description}
            </div>
          </div>
        )}

        <div>
          <label className="label">Title</label>
          <input className="input" required minLength={5} maxLength={200} value={form.title} onChange={set('title')} placeholder="Short summary" />
          {err('title')}
        </div>
        <div>
          <label className="label">Description</label>
          <textarea className="input min-h-36" required minLength={20} value={form.description} onChange={set('description')}
            placeholder="What happened, when, where, and who was involved (at least 20 characters)" />
          {err('description')}
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label className="label">Incident date (optional)</label>
            <input type="date" className="input" max={new Date().toISOString().slice(0, 10)} value={form.incidentDate} onChange={set('incidentDate')} />
            {err('incidentDate')}
          </div>
          <div>
            <label className="label">Location (optional)</label>
            <input className="input" maxLength={200} value={form.incidentLocation} onChange={set('incidentLocation')} placeholder="e.g. Hostel Block B" />
          </div>
        </div>
        <div>
          <label className="label">Person(s) involved (optional)</label>
          <input className="input" maxLength={500} value={form.accusedDescription} onChange={set('accusedDescription')}
            placeholder="Name, year or description. They will never be assigned your complaint." />
        </div>
        <div>
          <label className="label">Supporting proof (optional)</label>
          <label className="flex cursor-pointer items-center gap-2 rounded-lg border border-dashed border-slate-300 p-3 text-sm text-slate-500 hover:border-teal">
            <Paperclip size={16} />
            {files.length ? files.map((f) => f.name).join(', ') : 'Images, PDF, audio or video – up to 10 MB each'}
            <input type="file" multiple className="hidden" accept="image/jpeg,image/png,image/webp,application/pdf,video/mp4,audio/mpeg"
              onChange={(e) => setFiles([...e.target.files])} />
          </label>
        </div>
        <label className="flex items-start gap-3 rounded-lg bg-slate-50 p-3">
          <input type="checkbox" className="mt-1 accent-teal" checked={form.anonymous} onChange={set('anonymous')} />
          <span className="text-sm">
            <span className="flex items-center gap-1 font-medium text-navy"><EyeOff size={14} />Submit anonymously</span>
            <span className="text-slate-500">Faculty and HOD will not see your name, roll number or contact details.</span>
          </span>
        </label>
        <div className="flex justify-end">
          <button className="btn-primary" disabled={busy}><Send size={16} />{busy ? 'Submitting…' : 'Submit complaint'}</button>
        </div>
      </form>
    </div>
  );
}

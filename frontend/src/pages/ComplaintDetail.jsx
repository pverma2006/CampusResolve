import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft, Clock, Download, EyeOff, Lock, Paperclip, RotateCcw, ShieldAlert, Star, TrendingUp, UserCheck, MessageSquarePlus,
} from 'lucide-react';
import api, { downloadFile, errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { Modal, Spinner } from '../components/ui';
import { PriorityBadge, StatusBadge } from '../components/Badges';
import { dueIn, fmtDate, fmtDay, fmtSize, label } from '../utils/format';

const STAFF_STATUSES = ['UNDER_REVIEW', 'IN_PROGRESS', 'RESOLVED', 'REJECTED'];

export default function ComplaintDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [c, setC] = useState(null);
  const [error, setError] = useState('');
  const [modal, setModal] = useState(null);
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({});
  const [staff, setStaff] = useState([]);

  const isStaff = user.role !== 'STUDENT';
  const load = useCallback(() => {
    api.get(`/complaints/${id}`).then((r) => setC(r.data)).catch((e) => setError(errorMessage(e, 'Complaint not found')));
  }, [id]);
  useEffect(() => { load(); }, [load]);

  const open = (name, initial = {}) => {
    setForm(initial);
    setModal(name);
    if (name === 'assign') api.get(`/complaints/${id}/assignable-staff`).then((r) => setStaff(r.data)).catch((e) => toast.error(errorMessage(e)));
  };

  const run = async (fn, okMsg) => {
    setBusy(true);
    try {
      const r = await fn();
      toast.success(okMsg);
      setModal(null);
      if (r?.status === 204) { navigate('/queue'); return; }
      if (r?.data?.ticketNo) setC(r.data); else load();
    } catch (e) {
      toast.error(errorMessage(e));
    } finally { setBusy(false); }
  };

  const uploadEvidence = async (e) => {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    const fd = new FormData();
    fd.append('file', f);
    run(() => api.post(`/complaints/${id}/evidence`, fd), 'Evidence uploaded');
  };

  if (error) return <div className="card p-6 text-red-600">{error}</div>;
  if (!c) return <Spinner />;
  const closed = ['RESOLVED', 'REJECTED'].includes(c.status);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });

  return (
    <div className="mx-auto max-w-6xl">
      <button onClick={() => navigate(-1)} className="mb-4 flex items-center gap-1 text-sm text-slate-500 hover:text-navy"><ArrowLeft size={16} />Back</button>

      <div className="card mb-4 p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <p className="font-mono text-sm font-semibold text-teal">{c.ticketNo}</p>
            <h1 className="mt-1 text-xl font-bold text-navy">{c.title}</h1>
            <div className="mt-2 flex flex-wrap items-center gap-2 text-sm text-slate-500">
              <PriorityBadge value={c.priority} /><StatusBadge value={c.status} />
              <span>{c.categoryName}</span>{c.departmentCode && <span>· {c.departmentCode}</span>}
              {c.anonymous && <span className="flex items-center gap-1"><EyeOff size={14} />Anonymous</span>}
              {c.confidential && <span className="flex items-center gap-1 text-red-600"><Lock size={14} />Confidential – Higher Authority only</span>}
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            {isStaff && !closed && <button className="btn-primary" onClick={() => open('status', { status: 'IN_PROGRESS' })}>Update status</button>}
            {isStaff && <button className="btn-outline" onClick={() => open('remark', { internal: false })}><MessageSquarePlus size={16} />Remark</button>}
            {['HOD', 'ADMIN'].includes(user.role) && !closed && <button className="btn-outline" onClick={() => open('assign')}><UserCheck size={16} />Assign</button>}
            {['FACULTY', 'HOD'].includes(user.role) && !closed && <button className="btn-outline text-red-600" onClick={() => open('escalate')}><TrendingUp size={16} />Escalate</button>}
            {c.canReopen && <button className="btn-outline" onClick={() => open('reopen')}><RotateCcw size={16} />Reopen</button>}
            {c.canGiveFeedback && <button className="btn-primary" onClick={() => open('feedback', { rating: 5 })}><Star size={16} />Give feedback</button>}
          </div>
        </div>
      </div>

      <div className="grid gap-4 lg:grid-cols-3">
        <div className="space-y-4 lg:col-span-2">
          <div className="card p-6">
            <h2 className="mb-2 font-semibold text-navy">Description</h2>
            <p className="whitespace-pre-wrap text-sm text-slate-700">{c.description}</p>
            {(c.incidentDate || c.incidentLocation || c.accusedDescription || c.accusedName) && (
              <dl className="mt-4 grid gap-3 border-t border-slate-100 pt-4 text-sm sm:grid-cols-2">
                {c.incidentDate && <div><dt className="text-slate-400">Incident date</dt><dd>{fmtDay(c.incidentDate)}</dd></div>}
                {c.incidentLocation && <div><dt className="text-slate-400">Location</dt><dd>{c.incidentLocation}</dd></div>}
                {(c.accusedName || c.accusedDescription) && <div className="sm:col-span-2"><dt className="text-slate-400">Person(s) involved</dt><dd>{[c.accusedName, c.accusedDescription].filter(Boolean).join(' – ')}</dd></div>}
              </dl>
            )}
          </div>

          {c.status === 'REJECTED' && c.rejectionReason && (
            <div className="card border-rose-200 bg-rose-50 p-5">
              <h3 className="font-semibold text-rose-800">Rejection reason</h3>
              <p className="mt-1 whitespace-pre-wrap text-sm text-rose-700">{c.rejectionReason}</p>
            </div>
          )}
          {c.resolutionRemarks && (
            <div className="card border-teal-100 bg-teal-50 p-5">
              <h3 className="font-semibold text-teal-700">Resolution</h3>
              <p className="mt-1 whitespace-pre-wrap text-sm text-teal-700">{c.resolutionRemarks}</p>
            </div>
          )}

          <div className="card p-6">
            <h2 className="mb-4 font-semibold text-navy">Timeline</h2>
            <ol className="relative space-y-4 border-l border-slate-200 pl-6">
              {c.history.map((h) => (
                <li key={h.id} className="relative">
                  <span className={`absolute -left-[31px] top-1 h-3 w-3 rounded-full ${h.newStatus ? 'bg-teal' : 'bg-slate-300'}`} />
                  <div className="flex flex-wrap items-center gap-2 text-xs text-slate-400">
                    <span className="font-semibold text-slate-600">{h.actorName}</span><span>{fmtDate(h.createdAt)}</span>
                    {h.newStatus && <StatusBadge value={h.newStatus} />}
                    {h.internal && <span className="badge bg-amber-100 text-amber-700"><Lock size={10} />Staff only</span>}
                  </div>
                  {h.remark && <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{h.remark}</p>}
                </li>
              ))}
            </ol>
          </div>
        </div>

        <div className="space-y-4">
          <div className="card p-5 text-sm">
            <h3 className="mb-3 font-semibold text-navy">SLA</h3>
            <div className={`flex items-center gap-2 ${c.overdue ? 'text-red-600' : 'text-slate-600'}`}>
              <Clock size={16} />{closed ? `Closed ${fmtDate(c.resolvedAt || c.updatedAt)}` : `${dueIn(c.dueDate)} (${fmtDate(c.dueDate)})`}
            </div>
            <dl className="mt-3 space-y-2">
              <div className="flex justify-between"><dt className="text-slate-400">Handled by</dt><dd>{label(c.routedToRole)}</dd></div>
              <div className="flex justify-between"><dt className="text-slate-400">Assignee</dt><dd>{c.assigneeName || '—'}</dd></div>
              <div className="flex justify-between"><dt className="text-slate-400">Escalation level</dt><dd>{c.escalationLevel}</dd></div>
              <div className="flex justify-between"><dt className="text-slate-400">Filed</dt><dd>{fmtDate(c.createdAt)}</dd></div>
              {c.reopenCount > 0 && <div className="flex justify-between"><dt className="text-slate-400">Reopened</dt><dd>{c.reopenCount}×</dd></div>}
            </dl>
          </div>

          {isStaff && (
            <div className={`card p-5 text-sm ${c.confidential && c.submitter ? 'border-red-200' : ''}`}>
              <h3 className="mb-3 flex items-center gap-2 font-semibold text-navy">
                {c.confidential && <ShieldAlert size={16} className="text-red-600" />}Complainant
              </h3>
              {c.submitter ? (
                <>
                  {c.confidential && c.anonymous && (
                    <p className="mb-3 rounded bg-red-50 p-2 text-xs text-red-700">Filed anonymously. Verified identity is shown to the Higher Authority only because this is a CRITICAL safety case. This access is recorded in the audit log.</p>
                  )}
                  <dl className="space-y-1">
                    <div className="flex justify-between"><dt className="text-slate-400">Name</dt><dd>{c.submitter.name}</dd></div>
                    <div className="flex justify-between"><dt className="text-slate-400">Roll No</dt><dd>{c.submitter.rollNo}</dd></div>
                    <div className="flex justify-between gap-2"><dt className="text-slate-400">Email</dt><dd className="truncate">{c.submitter.email}</dd></div>
                    <div className="flex justify-between"><dt className="text-slate-400">Mobile</dt><dd>{c.submitter.mobileNo || '—'}</dd></div>
                    <div className="flex justify-between"><dt className="text-slate-400">Branch</dt><dd>{c.submitter.branch}</dd></div>
                  </dl>
                </>
              ) : <p className="flex items-center gap-2 text-slate-500"><EyeOff size={16} />Identity protected (anonymous)</p>}
            </div>
          )}

          <div className="card p-5 text-sm">
            <div className="mb-3 flex items-center justify-between">
              <h3 className="font-semibold text-navy">Evidence</h3>
              {!closed && (
                <label className="btn-outline cursor-pointer px-2 py-1 text-xs"><Paperclip size={14} />Add
                  <input type="file" className="hidden" accept="image/jpeg,image/png,image/webp,application/pdf,video/mp4,audio/mpeg" onChange={uploadEvidence} />
                </label>
              )}
            </div>
            {c.evidence.length === 0 ? <p className="text-slate-400">No files</p> : (
              <ul className="space-y-2">
                {c.evidence.map((e) => (
                  <li key={e.id} className="flex items-center justify-between gap-2">
                    <span className="truncate" title={e.originalName}>{e.originalName} <span className="text-xs text-slate-400">({fmtSize(e.sizeBytes)})</span></span>
                    <button className="text-teal" title="Download"
                      onClick={() => downloadFile(`/complaints/evidence/${e.id}`, e.originalName).catch((err) => toast.error(errorMessage(err, 'Download failed')))}>
                      <Download size={16} />
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          {c.feedback && (
            <div className="card p-5 text-sm">
              <h3 className="mb-2 font-semibold text-navy">Student feedback</h3>
              <div className="flex text-amber-500">{[1, 2, 3, 4, 5].map((n) => <Star key={n} size={16} fill={n <= c.feedback.rating ? 'currentColor' : 'none'} />)}</div>
              {c.feedback.comments && <p className="mt-2 text-slate-600">{c.feedback.comments}</p>}
            </div>
          )}

          {isStaff && c.escalations.length > 0 && (
            <div className="card p-5 text-sm">
              <h3 className="mb-2 font-semibold text-navy">Escalations</h3>
              <ul className="space-y-2">
                {c.escalations.map((e) => (
                  <li key={e.id} className="text-slate-600">
                    <span className="font-medium">L{e.fromLevel}→L{e.toLevel}</span> to {label(e.escalatedToRole)} ({e.triggerType.toLowerCase()}) · {fmtDate(e.createdAt)}
                    <p className="text-xs text-slate-400">{e.reason}</p>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      </div>

      {/* ---------------------------------------------------------------- modals */}
      <Modal open={modal === 'status'} title="Update status" onClose={() => setModal(null)}
        footer={<button className="btn-primary" disabled={busy || (form.status === 'REJECTED' && !form.rejectionReason?.trim())}
          onClick={() => run(() => api.patch(`/complaints/${id}/status`, form), 'Status updated')}>Save</button>}>
        <div>
          <label className="label">New status</label>
          <select className="input" value={form.status || ''} onChange={set('status')}>
            {STAFF_STATUSES.filter((s) => s !== c.status).map((s) => <option key={s} value={s}>{label(s)}</option>)}
          </select>
        </div>
        {form.status === 'REJECTED' && (
          <div>
            <label className="label">Rejection reason <span className="text-red-600">*</span></label>
            <textarea className="input min-h-24" required value={form.rejectionReason || ''} onChange={set('rejectionReason')}
              placeholder="Required – the student will see this reason" />
          </div>
        )}
        <div>
          <label className="label">{form.status === 'RESOLVED' ? 'Resolution remarks' : 'Remark (optional)'}</label>
          <textarea className="input min-h-20" value={form.remark || ''} onChange={set('remark')} />
        </div>
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="accent-teal" checked={!!form.internal} onChange={set('internal')} />Keep remark staff-only</label>
      </Modal>

      <Modal open={modal === 'remark'} title="Add remark" onClose={() => setModal(null)}
        footer={<button className="btn-primary" disabled={busy || !form.remark?.trim()} onClick={() => run(() => api.post(`/complaints/${id}/remarks`, form), 'Remark added')}>Add</button>}>
        <textarea className="input min-h-28" value={form.remark || ''} onChange={set('remark')} />
        <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="accent-teal" checked={!!form.internal} onChange={set('internal')} />Staff-only (hidden from student)</label>
      </Modal>

      <Modal open={modal === 'assign'} title="Assign complaint" onClose={() => setModal(null)}
        footer={<button className="btn-primary" disabled={busy || !form.assigneeId}
          onClick={() => run(() => api.post(`/complaints/${id}/assign`, { assigneeId: Number(form.assigneeId), note: form.note }), 'Complaint assigned')}>Assign</button>}>
        <p className="text-xs text-slate-500">The person named in the complaint is never listed here.</p>
        <select className="input" value={form.assigneeId || ''} onChange={set('assigneeId')}>
          <option value="">Select a handler</option>
          {staff.map((s) => <option key={s.id} value={s.id}>{s.fullName} – {label(s.role)}{s.designation ? `, ${s.designation}` : ''}</option>)}
        </select>
        <input className="input" placeholder="Note (optional)" value={form.note || ''} onChange={set('note')} />
      </Modal>

      <Modal open={modal === 'escalate'} title="Escalate complaint" onClose={() => setModal(null)}
        footer={<button className="btn-danger" disabled={busy || !form.reason?.trim()} onClick={() => run(() => api.post(`/complaints/${id}/escalate`, form), 'Complaint escalated')}>Escalate</button>}>
        <p className="text-sm text-slate-600">{user.role === 'FACULTY' ? 'This sends the complaint to your HOD.' : 'This sends the complaint to the Higher Authority.'}</p>
        <textarea className="input min-h-24" placeholder="Reason for escalation" value={form.reason || ''} onChange={set('reason')} />
      </Modal>

      <Modal open={modal === 'reopen'} title="Reopen complaint" onClose={() => setModal(null)}
        footer={<button className="btn-primary" disabled={busy || !form.reason?.trim()} onClick={() => run(() => api.post(`/complaints/${id}/reopen`, form), 'Complaint reopened')}>Reopen</button>}>
        <textarea className="input min-h-24" placeholder="Why is the issue not resolved?" value={form.reason || ''} onChange={set('reason')} />
      </Modal>

      <Modal open={modal === 'feedback'} title="Rate the resolution" onClose={() => setModal(null)}
        footer={<button className="btn-primary" disabled={busy} onClick={() => run(() => api.post(`/complaints/${id}/feedback`, form), 'Thanks for your feedback')}>Submit</button>}>
        <div className="flex gap-1 text-amber-500">
          {[1, 2, 3, 4, 5].map((n) => (
            <button key={n} type="button" onClick={() => setForm({ ...form, rating: n })} aria-label={`${n} stars`}>
              <Star size={28} fill={n <= (form.rating || 0) ? 'currentColor' : 'none'} />
            </button>
          ))}
        </div>
        <textarea className="input min-h-20" placeholder="Comments (optional)" value={form.comments || ''} onChange={set('comments')} />
      </Modal>
    </div>
  );
}

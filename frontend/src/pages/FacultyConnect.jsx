import { useCallback, useEffect, useRef, useState } from 'react';
import { EyeOff, Lock, MessageSquarePlus, Send } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { Empty, Modal, PageHeader, Spinner } from '../components/ui';
import { fmtDate } from '../utils/format';

export default function FacultyConnect() {
  const { user } = useAuth();
  const toast = useToast();
  const isStudent = user.role === 'STUDENT';
  const [threads, setThreads] = useState(null);
  const [active, setActive] = useState(null);
  const [messages, setMessages] = useState([]);
  const [body, setBody] = useState('');
  const [modal, setModal] = useState(false);
  const [departments, setDepartments] = useState([]);
  const [faculty, setFaculty] = useState([]);
  const [form, setForm] = useState({ departmentId: user.departmentId || '', facultyId: '', subject: '', message: '' });
  const endRef = useRef(null);

  const loadThreads = useCallback(() => api.get('/connect/threads').then((r) => setThreads(r.data)).catch((e) => toast.error(errorMessage(e))), [toast]);
  useEffect(() => { loadThreads(); }, [loadThreads]);

  const openThread = useCallback(async (t) => {
    setActive(t);
    try {
      const { data } = await api.get(`/connect/threads/${t.id}/messages`);
      setMessages(data);
      setThreads((ts) => ts?.map((x) => (x.id === t.id ? { ...x, unreadCount: 0 } : x)));
    } catch (e) { toast.error(errorMessage(e)); }
  }, [toast]);

  useEffect(() => { endRef.current?.scrollIntoView({ behavior: 'smooth' }); }, [messages]);
  useEffect(() => {
    if (!active) return undefined;
    const t = setInterval(() => api.get(`/connect/threads/${active.id}/messages`).then((r) => setMessages(r.data)).catch(() => {}), 15000);
    return () => clearInterval(t);
  }, [active]);

  useEffect(() => {
    if (!modal) return;
    api.get('/departments').then((r) => setDepartments(r.data));
  }, [modal]);
  useEffect(() => {
    if (!modal || !form.departmentId) return;
    api.get('/staff/faculty', { params: { departmentId: form.departmentId } }).then((r) => setFaculty(r.data));
  }, [modal, form.departmentId]);

  const send = async (e) => {
    e.preventDefault();
    if (!body.trim()) return;
    try {
      const { data } = await api.post(`/connect/threads/${active.id}/messages`, { body });
      setMessages((m) => [...m, data]);
      setBody('');
      loadThreads();
    } catch (err) { toast.error(errorMessage(err)); }
  };

  const create = async () => {
    try {
      const { data } = await api.post('/connect/threads', { facultyId: Number(form.facultyId), subject: form.subject, message: form.message });
      toast.success('Message sent anonymously');
      setModal(false);
      setForm({ ...form, facultyId: '', subject: '', message: '' });
      await loadThreads();
      openThread(data);
    } catch (err) { toast.error(errorMessage(err)); }
  };

  const close = async () => {
    try { await api.post(`/connect/threads/${active.id}/close`); toast.info('Conversation closed'); setActive({ ...active, status: 'CLOSED' }); loadThreads(); }
    catch (err) { toast.error(errorMessage(err)); }
  };

  return (
    <div>
      <PageHeader title="Faculty Connect"
        subtitle={isStudent ? 'Message faculty anonymously – they only see a random alias, never your name or roll number.' : 'Students reach you anonymously. Their identity is never shared.'}>
        {isStudent && <button className="btn-primary" onClick={() => setModal(true)}><MessageSquarePlus size={16} />New message</button>}
      </PageHeader>

      <div className="card grid min-h-[540px] overflow-hidden md:grid-cols-3">
        <div className="border-b border-slate-200 md:border-b-0 md:border-r">
          {!threads ? <Spinner /> : threads.length === 0 ? <Empty title="No conversations yet" /> : (
            <ul className="divide-y divide-slate-100">
              {threads.map((t) => (
                <li key={t.id}>
                  <button onClick={() => openThread(t)} className={`w-full px-4 py-3 text-left hover:bg-slate-50 ${active?.id === t.id ? 'bg-teal-50' : ''}`}>
                    <div className="flex items-center justify-between">
                      <span className="flex items-center gap-1 text-sm font-semibold text-navy">{!isStudent && <EyeOff size={13} />}{t.counterpartName}</span>
                      {t.unreadCount > 0 && <span className="rounded-full bg-teal px-2 text-xs text-white">{t.unreadCount}</span>}
                    </div>
                    <p className="truncate text-sm text-slate-600">{t.subject}</p>
                    <p className="text-xs text-slate-400">{fmtDate(t.lastMessageAt)}{t.status === 'CLOSED' && ' · closed'}</p>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
        <div className="flex flex-col md:col-span-2">
          {!active ? <Empty title="Select a conversation" /> : (
            <>
              <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3">
                <div>
                  <p className="font-semibold text-navy">{active.subject}</p>
                  <p className="text-xs text-slate-500">{isStudent ? `With ${active.counterpartName} · you appear as an anonymous alias` : `${active.counterpartName} (identity hidden)`}</p>
                </div>
                {active.status === 'OPEN' && <button className="btn-outline px-3 py-1 text-xs" onClick={close}><Lock size={14} />Close</button>}
              </div>
              <div className="flex-1 space-y-3 overflow-y-auto bg-slate-50 p-5" style={{ maxHeight: 420 }}>
                {messages.map((m) => (
                  <div key={m.id} className={`flex ${m.mine ? 'justify-end' : 'justify-start'}`}>
                    <div className={`max-w-[75%] rounded-2xl px-4 py-2 text-sm ${m.mine ? 'bg-teal text-white' : 'bg-white text-slate-700 shadow-sm'}`}>
                      <p className="whitespace-pre-wrap">{m.body}</p>
                      <p className={`mt-1 text-[10px] ${m.mine ? 'text-teal-100' : 'text-slate-400'}`}>{fmtDate(m.createdAt)}</p>
                    </div>
                  </div>
                ))}
                <div ref={endRef} />
              </div>
              {active.status === 'OPEN' ? (
                <form onSubmit={send} className="flex gap-2 border-t border-slate-200 p-3">
                  <input className="input" placeholder="Type a message" value={body} onChange={(e) => setBody(e.target.value)} maxLength={5000} />
                  <button className="btn-primary"><Send size={16} /></button>
                </form>
              ) : <p className="border-t border-slate-200 p-3 text-center text-sm text-slate-400">This conversation is closed.</p>}
            </>
          )}
        </div>
      </div>

      <Modal open={modal} title="New anonymous message" onClose={() => setModal(false)}
        footer={<button className="btn-primary" disabled={!form.facultyId || !form.subject.trim() || !form.message.trim()} onClick={create}><Send size={16} />Send</button>}>
        <div className="grid grid-cols-2 gap-3">
          <select className="input" value={form.departmentId} onChange={(e) => setForm({ ...form, departmentId: e.target.value, facultyId: '' })}>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code}</option>)}
          </select>
          <select className="input" value={form.facultyId} onChange={(e) => setForm({ ...form, facultyId: e.target.value })}>
            <option value="">Select faculty</option>
            {faculty.map((f) => <option key={f.id} value={f.id}>{f.fullName}</option>)}
          </select>
        </div>
        <input className="input" placeholder="Subject" maxLength={200} value={form.subject} onChange={(e) => setForm({ ...form, subject: e.target.value })} />
        <textarea className="input min-h-28" placeholder="Your message" value={form.message} onChange={(e) => setForm({ ...form, message: e.target.value })} />
      </Modal>
    </div>
  );
}

import { useEffect, useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { UserPlus } from 'lucide-react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import AuthShell from './AuthShell';

export default function Register() {
  const { user, register } = useAuth();
  const navigate = useNavigate();
  const [departments, setDepartments] = useState([]);
  const [form, setForm] = useState({ fullName: '', email: '', rollNo: '', mobileNo: '', departmentId: '', password: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => { api.get('/departments').then((r) => setDepartments(r.data)).catch(() => {}); }, []);
  if (user) return <Navigate to="/dashboard" replace />;

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const submit = async (e) => {
    e.preventDefault();
    setBusy(true); setError(''); setErrors({});
    try {
      await register({ ...form, departmentId: Number(form.departmentId) });
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setErrors(err.response?.data?.fieldErrors || {});
      setError(errorMessage(err, 'Registration failed'));
    } finally { setBusy(false); }
  };

  const field = (k, text, props = {}) => (
    <div>
      <label className="label" htmlFor={k}>{text}</label>
      <input id={k} className="input" required value={form[k]} onChange={set(k)} {...props} />
      {errors[k] && <p className="mt-1 text-xs text-red-600">{errors[k]}</p>}
    </div>
  );

  return (
    <AuthShell title="Student registration" subtitle="Faculty, HOD and admin accounts are created by the college.">
      <form onSubmit={submit} className="card space-y-4 p-6">
        {error && <div className="rounded-lg bg-red-50 p-3 text-sm text-red-700">{error}</div>}
        {field('fullName', 'Full name')}
        <div className="grid grid-cols-2 gap-3">
          {field('rollNo', 'Roll No')}
          {field('mobileNo', 'Mobile No', { inputMode: 'tel' })}
        </div>
        {field('email', 'College email', { type: 'email', autoComplete: 'username' })}
        <div>
          <label className="label" htmlFor="dept">Branch</label>
          <select id="dept" className="input" required value={form.departmentId} onChange={set('departmentId')}>
            <option value="">Select branch</option>
            {departments.map((d) => <option key={d.id} value={d.id}>{d.code} – {d.name}</option>)}
          </select>
        </div>
        {field('password', 'Password (min 8 characters)', { type: 'password', minLength: 8, autoComplete: 'new-password' })}
        <button className="btn-primary w-full" disabled={busy}><UserPlus size={16} />{busy ? 'Creating…' : 'Create account'}</button>
        <p className="text-center text-sm text-slate-500">Already registered? <Link to="/login" className="font-medium text-teal">Sign in</Link></p>
      </form>
    </AuthShell>
  );
}

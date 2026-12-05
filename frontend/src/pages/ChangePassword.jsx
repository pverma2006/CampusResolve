import { useState } from 'react';
import api, { errorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../components/Toast';
import { PageHeader } from '../components/ui';

export default function ChangePassword() {
  const { refresh } = useAuth();
  const toast = useToast();
  const [f, setF] = useState({ currentPassword: '', newPassword: '', confirm: '' });
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    if (f.newPassword !== f.confirm) { toast.error('New passwords do not match'); return; }
    setBusy(true);
    try {
      await api.post('/auth/change-password', { currentPassword: f.currentPassword, newPassword: f.newPassword });
      toast.success('Password changed');
      setF({ currentPassword: '', newPassword: '', confirm: '' });
      refresh();
    } catch (err) { toast.error(errorMessage(err)); } finally { setBusy(false); }
  };

  const input = (k, text) => (
    <div><label className="label">{text}</label>
      <input type="password" className="input" required minLength={k === 'currentPassword' ? 1 : 8} value={f[k]} onChange={(e) => setF({ ...f, [k]: e.target.value })} /></div>
  );
  return (
    <div className="mx-auto max-w-md">
      <PageHeader title="Change password" />
      <form onSubmit={submit} className="card space-y-4 p-6">
        {input('currentPassword', 'Current password')}
        {input('newPassword', 'New password (min 8 characters)')}
        {input('confirm', 'Confirm new password')}
        <button className="btn-primary w-full" disabled={busy}>Update password</button>
      </form>
    </div>
  );
}

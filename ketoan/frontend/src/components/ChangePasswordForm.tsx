import { useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { Alert, Field } from './ui';

export default function ChangePasswordForm({ onDone }: { onDone: () => void }) {
  const [currentPassword, setCurrent] = useState('');
  const [newPassword, setNew] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError('');
    setSuccess('');
    if (newPassword !== confirm) {
      setError('Mật khẩu nhập lại không khớp');
      return;
    }
    setBusy(true);
    try {
      await api('/api/profile/password', { method: 'POST', body: { currentPassword, newPassword } });
      setCurrent('');
      setNew('');
      setConfirm('');
      setSuccess('Đã đổi mật khẩu');
      onDone();
    } catch (err) {
      setError(errorText(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className="form-narrow">
      <Field label="Mật khẩu hiện tại">
        <input type="password" value={currentPassword} onChange={(e) => setCurrent(e.target.value)}
               autoComplete="current-password" required maxLength={128} />
      </Field>
      <Field label="Mật khẩu mới" hint="Ít nhất 10 ký tự, có chữ hoa, chữ thường và chữ số; không chứa tên đăng nhập">
        <input type="password" value={newPassword} onChange={(e) => setNew(e.target.value)}
               autoComplete="new-password" required minLength={10} maxLength={128} />
      </Field>
      <Field label="Nhập lại mật khẩu mới">
        <input type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)}
               autoComplete="new-password" required maxLength={128} />
      </Field>
      <Alert>{error}</Alert>
      <Alert kind="success">{success}</Alert>
      <button className="btn btn-primary" disabled={busy}>{busy ? 'Đang lưu...' : 'Đổi mật khẩu'}</button>
    </form>
  );
}

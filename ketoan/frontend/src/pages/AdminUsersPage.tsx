import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Badge, Field, Modal, PageHeader } from '../components/ui';
import type { AdminUser, TempPassword } from '../types';

interface FormState {
  id?: string;
  username: string;
  fullName: string;
  email: string;
  systemAdmin: boolean;
  active: boolean;
}

const EMPTY: FormState = { username: '', fullName: '', email: '', systemAdmin: false, active: true };

export default function AdminUsersPage() {
  const { me } = useAuth();
  const [list, setList] = useState<AdminUser[]>([]);
  const [error, setError] = useState('');
  const [form, setForm] = useState<FormState | null>(null);
  const [formError, setFormError] = useState('');
  const [temp, setTemp] = useState<TempPassword | null>(null);

  const load = useCallback(async () => {
    try {
      setList(await api<AdminUser[]>('/api/admin/users'));
    } catch (err) {
      setError(errorText(err));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function save(e: FormEvent) {
    e.preventDefault();
    if (!form) return;
    setFormError('');
    try {
      if (form.id) {
        await api(`/api/admin/users/${form.id}`, {
          method: 'PUT',
          body: { fullName: form.fullName, email: form.email, active: form.active, systemAdmin: form.systemAdmin },
        });
      } else {
        const res = await api<TempPassword>('/api/admin/users', {
          method: 'POST',
          body: { username: form.username, fullName: form.fullName, email: form.email, systemAdmin: form.systemAdmin },
        });
        setTemp(res);
      }
      setForm(null);
      await load();
    } catch (err) {
      setFormError(errorText(err));
    }
  }

  async function action(u: AdminUser, path: string, confirmText: string) {
    if (!window.confirm(confirmText)) return;
    setError('');
    try {
      const res = await api<TempPassword | AdminUser>(`/api/admin/users/${u.id}/${path}`, { method: 'POST' });
      if (res && 'temporaryPassword' in res) setTemp(res);
      await load();
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader title="Quản trị – Người dùng"
                  actions={<button className="btn btn-primary" onClick={() => { setFormError(''); setForm({ ...EMPTY }); }}>+ Thêm người dùng</button>} />
      <Alert>{error}</Alert>
      <table className="table">
        <thead>
          <tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Trạng thái</th><th /></tr>
        </thead>
        <tbody>
          {list.map((u) => (
            <tr key={u.id}>
              <td><strong>{u.username}</strong></td>
              <td>{u.fullName}<div className="muted small">{u.email}</div></td>
              <td className="badges">
                {u.active ? <Badge tone="green">Hoạt động</Badge> : <Badge tone="gray">Vô hiệu</Badge>}
                {u.locked && <Badge tone="red">Tạm khóa</Badge>}
                {u.systemAdmin && <Badge tone="blue">Quản trị HT</Badge>}
                {u.totpEnabled && <Badge tone="blue">2FA</Badge>}
                {u.mustChangePassword && <Badge tone="amber">Chờ đổi MK</Badge>}
              </td>
              <td className="row-actions">
                <button className="btn btn-small" onClick={() => {
                  setFormError('');
                  setForm({ id: u.id, username: u.username, fullName: u.fullName, email: u.email ?? '', systemAdmin: u.systemAdmin, active: u.active });
                }}>Sửa</button>
                <button className="btn btn-small" onClick={() => void action(u, 'reset-password', `Cấp lại mật khẩu tạm cho ${u.username}?`)}>Cấp lại MK</button>
                {u.locked && <button className="btn btn-small" onClick={() => void action(u, 'unlock', `Mở khóa ${u.username}?`)}>Mở khóa</button>}
                {u.totpEnabled && <button className="btn btn-small" onClick={() => void action(u, 'reset-2fa', `Tắt xác thực 2 lớp của ${u.username} (khi mất điện thoại)?`)}>Xóa 2FA</button>}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {form && (
        <Modal title={form.id ? `Sửa ${form.username}` : 'Thêm người dùng'} onClose={() => setForm(null)}>
          <form onSubmit={save}>
            <Field label="Tên đăng nhập" hint="3–50 ký tự: chữ không dấu, số, dấu chấm, gạch dưới, gạch ngang">
              <input value={form.username} disabled={!!form.id} maxLength={50} required
                     onChange={(e) => setForm({ ...form, username: e.target.value.toLowerCase() })} />
            </Field>
            <Field label="Họ tên">
              <input value={form.fullName} maxLength={150} required onChange={(e) => setForm({ ...form, fullName: e.target.value })} />
            </Field>
            <Field label="Email">
              <input type="email" value={form.email} maxLength={150} onChange={(e) => setForm({ ...form, email: e.target.value })} />
            </Field>
            <label className="check">
              <input type="checkbox" checked={form.systemAdmin} disabled={form.id === me?.id}
                     onChange={(e) => setForm({ ...form, systemAdmin: e.target.checked })} />
              Quản trị hệ thống (tạo công ty, người dùng)
            </label>
            {form.id && (
              <label className="check">
                <input type="checkbox" checked={form.active} disabled={form.id === me?.id}
                       onChange={(e) => setForm({ ...form, active: e.target.checked })} />
                Đang hoạt động
              </label>
            )}
            <Alert>{formError}</Alert>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setForm(null)}>Hủy</button>
              <button className="btn btn-primary">Lưu</button>
            </div>
          </form>
        </Modal>
      )}

      {temp && (
        <Modal title="Mật khẩu tạm" onClose={() => setTemp(null)}>
          <Alert kind="info">
            Mật khẩu tạm của <strong>{temp.user.username}</strong> chỉ hiển thị một lần. Hãy gửi cho người dùng qua kênh an toàn;
            họ bắt buộc đổi mật khẩu khi đăng nhập lần đầu.
          </Alert>
          <div className="temp-password">{temp.temporaryPassword}</div>
          <div className="modal-actions">
            <button className="btn" onClick={() => void navigator.clipboard?.writeText(temp.temporaryPassword)}>Sao chép</button>
            <button className="btn btn-primary" onClick={() => setTemp(null)}>Đã lưu, đóng</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

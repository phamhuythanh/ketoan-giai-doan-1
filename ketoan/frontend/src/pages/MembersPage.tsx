import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Field, Modal, PageHeader } from '../components/ui';
import type { Member, RoleItem } from '../types';

export default function MembersPage() {
  const { me } = useAuth();
  const [members, setMembers] = useState<Member[]>([]);
  const [roles, setRoles] = useState<RoleItem[]>([]);
  const [error, setError] = useState('');
  const [adding, setAdding] = useState(false);
  const [username, setUsername] = useState('');
  const [role, setRole] = useState('KE_TOAN_VIEN');
  const [formError, setFormError] = useState('');

  const load = useCallback(async () => {
    try {
      const [m, r] = await Promise.all([api<Member[]>('/api/company/members'), api<RoleItem[]>('/api/meta/roles')]);
      setMembers(m);
      setRoles(r);
    } catch (err) {
      setError(errorText(err));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function add(e: FormEvent) {
    e.preventDefault();
    setFormError('');
    try {
      await api('/api/company/members', { method: 'POST', body: { username, role } });
      setAdding(false);
      setUsername('');
      await load();
    } catch (err) {
      setFormError(errorText(err));
    }
  }

  async function changeRole(m: Member, newRole: string) {
    setError('');
    try {
      await api(`/api/company/members/${m.id}`, { method: 'PUT', body: { role: newRole } });
      await load();
    } catch (err) {
      setError(errorText(err));
    }
  }

  async function remove(m: Member) {
    if (!window.confirm(`Gỡ ${m.fullName} (${m.username}) khỏi công ty?`)) return;
    setError('');
    try {
      await api(`/api/company/members/${m.id}`, { method: 'DELETE' });
      await load();
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader title={`Thành viên – ${me?.company?.name ?? ''}`}
                  actions={<button className="btn btn-primary" onClick={() => { setFormError(''); setAdding(true); }}>+ Thêm thành viên</button>} />
      <Alert>{error}</Alert>
      <table className="table">
        <thead>
          <tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Vai trò</th><th /></tr>
        </thead>
        <tbody>
          {members.map((m) => {
            const self = m.userId === me?.id;
            return (
              <tr key={m.id}>
                <td>{m.username}</td>
                <td>{m.fullName}{self && <span className="muted"> (bạn)</span>}</td>
                <td>
                  {self ? m.roleName : (
                    <select value={m.role} onChange={(e) => void changeRole(m, e.target.value)}>
                      {roles.map((r) => <option key={r.code} value={r.code}>{r.name}</option>)}
                    </select>
                  )}
                </td>
                <td className="row-actions">
                  {!self && <button className="btn btn-small btn-danger" onClick={() => void remove(m)}>Gỡ</button>}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>

      {adding && (
        <Modal title="Thêm thành viên" onClose={() => setAdding(false)}>
          <form onSubmit={add}>
            <Field label="Tên đăng nhập" hint="Người dùng phải được quản trị hệ thống tạo tài khoản trước">
              <input value={username} onChange={(e) => setUsername(e.target.value)} maxLength={50} required autoFocus />
            </Field>
            <Field label="Vai trò">
              <select value={role} onChange={(e) => setRole(e.target.value)}>
                {roles.map((r) => <option key={r.code} value={r.code}>{r.name}</option>)}
              </select>
            </Field>
            <Alert>{formError}</Alert>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setAdding(false)}>Hủy</button>
              <button className="btn btn-primary">Thêm</button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}

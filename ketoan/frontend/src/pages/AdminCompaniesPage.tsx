import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Badge, Field, Modal, PageHeader } from '../components/ui';
import type { AdminCompany, RoleItem } from '../types';

interface FormState {
  id?: string;
  code: string;
  name: string;
  taxCode: string;
  address: string;
  active: boolean;
}

const EMPTY: FormState = { code: '', name: '', taxCode: '', address: '', active: true };

export default function AdminCompaniesPage() {
  const { refresh } = useAuth();
  const [list, setList] = useState<AdminCompany[]>([]);
  const [roles, setRoles] = useState<RoleItem[]>([]);
  const [error, setError] = useState('');
  const [form, setForm] = useState<FormState | null>(null);
  const [formError, setFormError] = useState('');
  const [assign, setAssign] = useState<AdminCompany | null>(null);
  const [assignUser, setAssignUser] = useState('');
  const [assignRole, setAssignRole] = useState('KE_TOAN_TRUONG');
  const [assignError, setAssignError] = useState('');

  const load = useCallback(async () => {
    try {
      const [c, r] = await Promise.all([api<AdminCompany[]>('/api/admin/companies'), api<RoleItem[]>('/api/meta/roles')]);
      setList(c);
      setRoles(r);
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
        await api(`/api/admin/companies/${form.id}`, {
          method: 'PUT',
          body: { name: form.name, taxCode: form.taxCode, address: form.address, active: form.active },
        });
      } else {
        await api('/api/admin/companies', {
          method: 'POST',
          body: { code: form.code, name: form.name, taxCode: form.taxCode, address: form.address },
        });
      }
      setForm(null);
      await load();
    } catch (err) {
      setFormError(errorText(err));
    }
  }

  async function doAssign(e: FormEvent) {
    e.preventDefault();
    if (!assign) return;
    setAssignError('');
    try {
      await api(`/api/admin/companies/${assign.id}/members`, {
        method: 'POST',
        body: { username: assignUser, role: assignRole },
      });
      setAssign(null);
      setAssignUser('');
      await refresh();
    } catch (err) {
      setAssignError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader title="Quản trị – Công ty"
                  actions={<button className="btn btn-primary" onClick={() => { setFormError(''); setForm({ ...EMPTY }); }}>+ Thêm công ty</button>} />
      <Alert>{error}</Alert>
      <table className="table">
        <thead>
          <tr><th>Mã</th><th>Tên công ty</th><th>Mã số thuế</th><th>Trạng thái</th><th /></tr>
        </thead>
        <tbody>
          {list.length === 0 && <tr><td colSpan={5} className="empty">Chưa có công ty</td></tr>}
          {list.map((c) => (
            <tr key={c.id}>
              <td><strong>{c.code}</strong></td>
              <td>{c.name}<div className="muted small">{c.address}</div></td>
              <td>{c.taxCode}</td>
              <td>{c.active ? <Badge tone="green">Hoạt động</Badge> : <Badge tone="gray">Ngừng</Badge>}</td>
              <td className="row-actions">
                <button className="btn btn-small" onClick={() => {
                  setFormError('');
                  setForm({ id: c.id, code: c.code, name: c.name, taxCode: c.taxCode ?? '', address: c.address ?? '', active: c.active });
                }}>Sửa</button>
                <button className="btn btn-small" onClick={() => { setAssignError(''); setAssign(c); }}>Gán thành viên</button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {form && (
        <Modal title={form.id ? `Sửa công ty ${form.code}` : 'Thêm công ty'} onClose={() => setForm(null)}>
          <form onSubmit={save}>
            <Field label="Mã công ty" hint="2–20 ký tự: chữ không dấu, số, _ hoặc -. Không sửa được sau khi tạo">
              <input value={form.code} disabled={!!form.id} maxLength={20} required
                     onChange={(e) => setForm({ ...form, code: e.target.value.toUpperCase() })} />
            </Field>
            <Field label="Tên công ty">
              <input value={form.name} maxLength={255} required onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </Field>
            <Field label="Mã số thuế">
              <input value={form.taxCode} maxLength={14} onChange={(e) => setForm({ ...form, taxCode: e.target.value })} />
            </Field>
            <Field label="Địa chỉ">
              <input value={form.address} maxLength={500} onChange={(e) => setForm({ ...form, address: e.target.value })} />
            </Field>
            {form.id && (
              <label className="check">
                <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />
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

      {assign && (
        <Modal title={`Gán thành viên – ${assign.code}`} onClose={() => setAssign(null)}>
          <form onSubmit={doAssign}>
            <Alert kind="info">Dùng để chỉ định người quản lý đầu tiên của công ty. Nếu đã là thành viên, vai trò sẽ được cập nhật.</Alert>
            <Field label="Tên đăng nhập">
              <input value={assignUser} onChange={(e) => setAssignUser(e.target.value)} maxLength={50} required autoFocus />
            </Field>
            <Field label="Vai trò">
              <select value={assignRole} onChange={(e) => setAssignRole(e.target.value)}>
                {roles.map((r) => <option key={r.code} value={r.code}>{r.name}</option>)}
              </select>
            </Field>
            <Alert>{assignError}</Alert>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setAssign(null)}>Hủy</button>
              <button className="btn btn-primary">Gán</button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}

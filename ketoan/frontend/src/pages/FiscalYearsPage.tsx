import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Badge, Field, Modal, PageHeader } from '../components/ui';
import { fmtDate } from '../format';
import type { FiscalYear, Regime } from '../types';

interface FormState {
  id?: string;
  name: string;
  startDate: string;
  endDate: string;
  regimeCode: string;
}

function emptyForm(): FormState {
  const y = new Date().getFullYear();
  return { name: String(y), startDate: `${y}-01-01`, endDate: `${y}-12-31`, regimeCode: '' };
}

/** Chế độ kế toán hợp lệ cho năm bắt đầu ngày start */
function regimeApplies(r: Regime, start: string): boolean {
  if (!start) return true;
  return (!r.yearStartFrom || start >= r.yearStartFrom) && (!r.yearStartTo || start <= r.yearStartTo);
}

export default function FiscalYearsPage() {
  const { can } = useAuth();
  const [years, setYears] = useState<FiscalYear[]>([]);
  const [regimes, setRegimes] = useState<Regime[]>([]);
  const [form, setForm] = useState<FormState | null>(null);
  const [error, setError] = useState('');
  const [formError, setFormError] = useState('');
  const [busy, setBusy] = useState(false);

  const canEdit = can('NAM_TAI_CHINH_SUA');
  const canClose = can('KHOA_SO');

  const load = useCallback(async () => {
    try {
      const [y, r] = await Promise.all([
        api<FiscalYear[]>('/api/fiscal-years'),
        api<Regime[]>('/api/accounting-regimes'),
      ]);
      setYears(y);
      setRegimes(r);
    } catch (err) {
      setError(errorText(err));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const regimeName = useMemo(() => {
    const map = new Map(regimes.map((r) => [r.code, r]));
    return (code: string) => {
      const r = map.get(code);
      return r ? `${r.code} – ${r.name}` : code;
    };
  }, [regimes]);

  const allowedRegimes = form ? regimes.filter((r) => regimeApplies(r, form.startDate)) : [];

  async function save(e: FormEvent) {
    e.preventDefault();
    if (!form) return;
    setFormError('');
    setBusy(true);
    try {
      if (form.id) {
        await api(`/api/fiscal-years/${form.id}`, { method: 'PUT', body: { name: form.name, regimeCode: form.regimeCode } });
      } else {
        await api('/api/fiscal-years', { method: 'POST', body: form });
      }
      setForm(null);
      await load();
    } catch (err) {
      setFormError(errorText(err));
    } finally {
      setBusy(false);
    }
  }

  async function setStatus(y: FiscalYear, action: 'close' | 'reopen') {
    const msg = action === 'close'
      ? `Khóa sổ năm ${y.name}? Sau khi khóa sẽ không sửa được dữ liệu của năm này.`
      : `Mở lại sổ năm ${y.name}?`;
    if (!window.confirm(msg)) return;
    setError('');
    try {
      await api(`/api/fiscal-years/${y.id}/${action}`, { method: 'POST' });
      await load();
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader
        title="Năm tài chính & chế độ kế toán"
        actions={canEdit && <button className="btn btn-primary" onClick={() => { setFormError(''); setForm(emptyForm()); }}>+ Thêm năm</button>}
      />
      <Alert kind="info">
        TT99/2025/TT-BTC thay thế TT200/2014/TT-BTC cho năm tài chính bắt đầu từ 01/01/2026. TT200 chỉ dùng cho các năm
        bắt đầu trước 2026. Doanh nghiệp nhỏ và vừa có thể chọn TT133. Mỗi năm áp dụng nhất quán một chế độ.
      </Alert>
      <Alert>{error}</Alert>

      <table className="table">
        <thead>
          <tr>
            <th>Năm</th>
            <th>Từ ngày</th>
            <th>Đến ngày</th>
            <th>Chế độ kế toán</th>
            <th>Trạng thái</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {years.length === 0 && (
            <tr><td colSpan={6} className="empty">Chưa có năm tài chính</td></tr>
          )}
          {years.map((y) => (
            <tr key={y.id}>
              <td><strong>{y.name}</strong></td>
              <td>{fmtDate(y.startDate)}</td>
              <td>{fmtDate(y.endDate)}</td>
              <td>{regimeName(y.regimeCode)}</td>
              <td>{y.status === 'OPEN' ? <Badge tone="green">Đang mở</Badge> : <Badge tone="gray">Đã khóa sổ</Badge>}</td>
              <td className="row-actions">
                {canEdit && y.status === 'OPEN' && (
                  <button className="btn btn-small" onClick={() => {
                    setFormError('');
                    setForm({ id: y.id, name: y.name, startDate: y.startDate, endDate: y.endDate, regimeCode: y.regimeCode });
                  }}>Sửa</button>
                )}
                {canClose && y.status === 'OPEN' && (
                  <button className="btn btn-small" onClick={() => void setStatus(y, 'close')}>Khóa sổ</button>
                )}
                {canClose && y.status === 'CLOSED' && (
                  <button className="btn btn-small" onClick={() => void setStatus(y, 'reopen')}>Mở sổ</button>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      {form && (
        <Modal title={form.id ? `Sửa năm ${form.name}` : 'Thêm năm tài chính'} onClose={() => setForm(null)}>
          <form onSubmit={save}>
            <Field label="Tên năm">
              <input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} maxLength={20} required />
            </Field>
            <div className="row-2">
              <Field label="Từ ngày">
                <input type="date" value={form.startDate} disabled={!!form.id} required
                       onChange={(e) => setForm({ ...form, startDate: e.target.value, regimeCode: '' })} />
              </Field>
              <Field label="Đến ngày">
                <input type="date" value={form.endDate} disabled={!!form.id} required
                       onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
              </Field>
            </div>
            <Field label="Chế độ kế toán" hint="Chỉ hiện các chế độ được phép cho ngày bắt đầu năm đã chọn">
              <select value={form.regimeCode} required onChange={(e) => setForm({ ...form, regimeCode: e.target.value })}>
                <option value="">— Chọn chế độ —</option>
                {allowedRegimes.map((r) => (
                  <option key={r.code} value={r.code}>{r.code} – {r.name} ({r.legalBasis})</option>
                ))}
              </select>
            </Field>
            <Alert>{formError}</Alert>
            <div className="modal-actions">
              <button type="button" className="btn" onClick={() => setForm(null)}>Hủy</button>
              <button className="btn btn-primary" disabled={busy}>{busy ? 'Đang lưu...' : 'Lưu'}</button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
}

import { useCallback, useEffect, useState } from 'react';
import { api, errorText } from '../api';
import { Alert, PageHeader } from '../components/ui';
import { actionName, fmtDateTime } from '../format';
import type { AuditPage as Page } from '../types';

/** Nhật ký thao tác. system = true: nhật ký hệ thống (chỉ quản trị hệ thống). */
export default function AuditPage({ system }: { system: boolean }) {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page | null>(null);
  const [error, setError] = useState('');

  const load = useCallback(async (p: number) => {
    setError('');
    try {
      setData(await api<Page>(`${system ? '/api/admin/audit' : '/api/audit'}?page=${p}&size=50`));
    } catch (err) {
      setError(errorText(err));
    }
  }, [system]);

  useEffect(() => {
    void load(page);
  }, [load, page]);

  return (
    <div>
      <PageHeader title={system ? 'Nhật ký hệ thống' : 'Nhật ký thao tác'} />
      <Alert kind="info">Nhật ký chỉ được ghi thêm, không ai sửa hoặc xóa được (kể cả quản trị viên CSDL).</Alert>
      <Alert>{error}</Alert>
      <table className="table table-compact">
        <thead>
          <tr><th>Thời gian</th><th>Người dùng</th><th>Hành động</th><th>Đối tượng</th><th>Chi tiết</th><th>IP</th></tr>
        </thead>
        <tbody>
          {data?.rows.length === 0 && <tr><td colSpan={6} className="empty">Không có dữ liệu</td></tr>}
          {data?.rows.map((r) => (
            <tr key={r.id}>
              <td className="nowrap">{fmtDateTime(r.at)}</td>
              <td>{r.username}</td>
              <td>{actionName(r.action)}</td>
              <td className="muted">{r.entity}</td>
              <td className="detail">{r.detail}</td>
              <td className="muted nowrap">{r.ip}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <div className="pager">
        <button className="btn btn-small" disabled={page === 0} onClick={() => setPage(page - 1)}>‹ Trước</button>
        <span>Trang {page + 1}</span>
        <button className="btn btn-small" disabled={!data?.hasMore} onClick={() => setPage(page + 1)}>Sau ›</button>
      </div>
    </div>
  );
}

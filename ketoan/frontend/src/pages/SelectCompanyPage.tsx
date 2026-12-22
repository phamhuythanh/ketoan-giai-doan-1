import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, PageHeader } from '../components/ui';

export default function SelectCompanyPage() {
  const { me, refresh } = useAuth();
  const navigate = useNavigate();
  const [error, setError] = useState('');

  async function choose(companyId: string) {
    setError('');
    try {
      await api('/api/session/company', { method: 'POST', body: { companyId } });
      await refresh();
      navigate('/');
    } catch (err) {
      setError(errorText(err));
    }
  }

  return (
    <div>
      <PageHeader title="Chọn công ty làm việc" />
      <Alert>{error}</Alert>
      {me && me.companies.length === 0 && (
        <Alert kind="info">
          Bạn chưa được thêm vào công ty nào. Vui lòng liên hệ quản trị viên.
          {me.systemAdmin && ' (Bạn là quản trị hệ thống: vào Quản trị → Công ty để tạo công ty và gán thành viên, kể cả chính mình.)'}
        </Alert>
      )}
      <div className="card-grid">
        {me?.companies.map((c) => (
          <button key={c.id} type="button"
                  className={`company-card ${me.company?.id === c.id ? 'active' : ''}`}
                  onClick={() => void choose(c.id)}>
            <div className="company-code">{c.code}</div>
            <div className="company-name">{c.name}</div>
            <div className="muted">{c.roleName}</div>
          </button>
        ))}
      </div>
    </div>
  );
}

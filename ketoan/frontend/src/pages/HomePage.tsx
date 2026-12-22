import { Link } from 'react-router-dom';
import { useAuth } from '../auth';
import { Alert, PageHeader } from '../components/ui';

export default function HomePage() {
  const { me, can } = useAuth();
  if (!me) return null;
  return (
    <div>
      <PageHeader title={`Xin chào, ${me.fullName}`} />
      {!me.totpEnabled && (
        <Alert kind="info">
          Tài khoản chưa bật xác thực 2 lớp. Nên bật ở mục <Link to="/ho-so">Hồ sơ cá nhân</Link> để tăng bảo mật.
        </Alert>
      )}
      {me.company ? (
        <div className="card">
          <h2>{me.company.name}</h2>
          <p className="muted">Mã công ty: {me.company.code} · Vai trò: {me.company.roleName}</p>
          <div className="quick-links">
            {can('NAM_TAI_CHINH_XEM') && <Link className="btn" to="/nam-tai-chinh">Năm tài chính & chế độ kế toán</Link>}
            {can('THANH_VIEN_QUAN_LY') && <Link className="btn" to="/thanh-vien">Thành viên</Link>}
            {can('NHAT_KY_XEM') && <Link className="btn" to="/nhat-ky">Nhật ký thao tác</Link>}
          </div>
        </div>
      ) : (
        <Alert kind="info">
          Bạn chưa chọn công ty làm việc. <Link to="/chon-cong-ty">Chọn công ty</Link>
        </Alert>
      )}
    </div>
  );
}

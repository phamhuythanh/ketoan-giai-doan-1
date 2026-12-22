import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth';

export default function Layout() {
  const { me, can, logout } = useAuth();
  const navigate = useNavigate();
  if (!me) return null;

  return (
    <div className="app">
      <aside className="sidebar">
        <div className="brand">
          <div className="logo">KT</div>
          <span>Kế toán</span>
        </div>

        <button type="button" className="company-switch" onClick={() => navigate('/chon-cong-ty')}
                title="Đổi công ty làm việc">
          {me.company ? (
            <>
              <div className="company-switch-code">{me.company.code}</div>
              <div className="company-switch-name">{me.company.name}</div>
              <div className="company-switch-role">{me.company.roleName}</div>
            </>
          ) : (
            <div className="company-switch-name">Chọn công ty…</div>
          )}
        </button>

        <nav>
          <NavLink to="/" end>Tổng quan</NavLink>
          {me.company && (
            <>
              <div className="nav-group">Công ty</div>
              {can('NAM_TAI_CHINH_XEM') && <NavLink to="/nam-tai-chinh">Năm tài chính</NavLink>}
              {can('THANH_VIEN_QUAN_LY') && <NavLink to="/thanh-vien">Thành viên</NavLink>}
              {can('NHAT_KY_XEM') && <NavLink to="/nhat-ky">Nhật ký thao tác</NavLink>}
            </>
          )}
          {me.systemAdmin && (
            <>
              <div className="nav-group">Quản trị hệ thống</div>
              <NavLink to="/quan-tri/cong-ty">Công ty</NavLink>
              <NavLink to="/quan-tri/nguoi-dung">Người dùng</NavLink>
              <NavLink to="/quan-tri/nhat-ky">Nhật ký hệ thống</NavLink>
            </>
          )}
        </nav>

        <div className="sidebar-foot">
          <NavLink to="/ho-so" className="user-link">
            <div className="user-name">{me.fullName}</div>
            <div className="muted small">{me.username}{me.totpEnabled ? ' · 2FA' : ''}</div>
          </NavLink>
          <button type="button" className="btn btn-ghost btn-block" onClick={() => void logout()}>Đăng xuất</button>
        </div>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}

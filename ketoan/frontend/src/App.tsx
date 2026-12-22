import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth';
import Layout from './components/Layout';
import AdminCompaniesPage from './pages/AdminCompaniesPage';
import AdminUsersPage from './pages/AdminUsersPage';
import AuditPage from './pages/AuditPage';
import FiscalYearsPage from './pages/FiscalYearsPage';
import ForceChangePasswordPage from './pages/ForceChangePasswordPage';
import HomePage from './pages/HomePage';
import LoginPage from './pages/LoginPage';
import MembersPage from './pages/MembersPage';
import ProfilePage from './pages/ProfilePage';
import SelectCompanyPage from './pages/SelectCompanyPage';

export default function App() {
  const { me, loading, can } = useAuth();

  if (loading) return <div className="loading">Đang tải…</div>;
  if (!me) return <LoginPage />;
  if (me.mustChangePassword) return <ForceChangePasswordPage />;

  // Giao diện chỉ ẩn / hiện chức năng; quyền thật luôn được kiểm tra lại ở máy chủ.
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="chon-cong-ty" element={<SelectCompanyPage />} />
        <Route path="ho-so" element={<ProfilePage />} />
        {can('NAM_TAI_CHINH_XEM') && <Route path="nam-tai-chinh" element={<FiscalYearsPage />} />}
        {can('THANH_VIEN_QUAN_LY') && <Route path="thanh-vien" element={<MembersPage />} />}
        {can('NHAT_KY_XEM') && <Route path="nhat-ky" element={<AuditPage system={false} />} />}
        {me.systemAdmin && (
          <>
            <Route path="quan-tri/cong-ty" element={<AdminCompaniesPage />} />
            <Route path="quan-tri/nguoi-dung" element={<AdminUsersPage />} />
            <Route path="quan-tri/nhat-ky" element={<AuditPage system />} />
          </>
        )}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}

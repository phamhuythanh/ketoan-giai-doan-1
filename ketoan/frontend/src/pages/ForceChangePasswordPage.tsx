import { useAuth } from '../auth';
import ChangePasswordForm from '../components/ChangePasswordForm';
import { Alert } from '../components/ui';

export default function ForceChangePasswordPage() {
  const { me, refresh, logout } = useAuth();
  return (
    <div className="login-wrap">
      <div className="login-card">
        <h2>Đổi mật khẩu</h2>
        <Alert kind="info">
          Xin chào {me?.fullName}. Bạn đang dùng mật khẩu tạm, vui lòng đặt mật khẩu mới trước khi tiếp tục.
        </Alert>
        <ChangePasswordForm onDone={() => void refresh()} />
        <button type="button" className="btn btn-link btn-block" onClick={() => void logout()}>Đăng xuất</button>
      </div>
    </div>
  );
}

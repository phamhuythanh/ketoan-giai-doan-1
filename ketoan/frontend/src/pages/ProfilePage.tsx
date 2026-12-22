import { useState, type FormEvent } from 'react';
import QRCode from 'qrcode';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import ChangePasswordForm from '../components/ChangePasswordForm';
import { Alert, Field, PageHeader } from '../components/ui';

export default function ProfilePage() {
  const { me, refresh } = useAuth();
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [qr, setQr] = useState('');
  const [secret, setSecret] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  if (!me) return null;

  function reset() {
    setPassword('');
    setCode('');
    setQr('');
    setSecret('');
  }

  async function startSetup(e: FormEvent) {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      const res = await api<{ secret: string; otpauthUri: string }>('/api/profile/2fa/setup', {
        method: 'POST',
        body: { password },
      });
      setPassword('');
      setSecret(res.secret);
      setQr(await QRCode.toDataURL(res.otpauthUri, { margin: 1, width: 200 }));
    } catch (err) {
      setError(errorText(err));
    }
  }

  async function enable(e: FormEvent) {
    e.preventDefault();
    setError('');
    try {
      await api('/api/profile/2fa/enable', { method: 'POST', body: { code } });
      reset();
      setSuccess('Đã bật xác thực 2 lớp');
      await refresh();
    } catch (err) {
      setError(errorText(err));
    }
  }

  async function disable(e: FormEvent) {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await api('/api/profile/2fa/disable', { method: 'POST', body: { password, code } });
      reset();
      setSuccess('Đã tắt xác thực 2 lớp');
      await refresh();
    } catch (err) {
      setError(errorText(err));
    }
  }

  const otpInput = (
    <Field label="Mã 6 số trong ứng dụng xác thực">
      <input value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
             inputMode="numeric" autoComplete="one-time-code" required className="otp-input" />
    </Field>
  );

  return (
    <div>
      <PageHeader title="Hồ sơ cá nhân" />
      <div className="two-col">
        <div className="card">
          <h2>Đổi mật khẩu</h2>
          <ChangePasswordForm onDone={() => void refresh()} />
        </div>

        <div className="card">
          <h2>Xác thực 2 lớp (OTP)</h2>
          <p className="muted">
            Khi bật, mỗi lần đăng nhập cần thêm mã 6 số từ Google Authenticator hoặc Microsoft Authenticator trên điện thoại.
          </p>
          <Alert>{error}</Alert>
          <Alert kind="success">{success}</Alert>

          {me.totpEnabled ? (
            <form onSubmit={disable} className="form-narrow">
              <p>Trạng thái: <strong>đang bật</strong></p>
              <Field label="Mật khẩu">
                <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                       autoComplete="current-password" required />
              </Field>
              {otpInput}
              <button className="btn btn-danger" disabled={code.length !== 6}>Tắt xác thực 2 lớp</button>
            </form>
          ) : qr ? (
            <form onSubmit={enable} className="form-narrow">
              <p>1. Mở ứng dụng xác thực, quét mã QR:</p>
              <img src={qr} alt="Mã QR xác thực 2 lớp" className="qr" />
              <p className="muted small">Hoặc nhập khóa thủ công: <code className="secret">{secret}</code></p>
              <p>2. Nhập mã 6 số ứng dụng hiển thị để xác nhận:</p>
              {otpInput}
              <button className="btn btn-primary" disabled={code.length !== 6}>Xác nhận và bật</button>
              <button type="button" className="btn btn-link" onClick={reset}>Hủy</button>
            </form>
          ) : (
            <form onSubmit={startSetup} className="form-narrow">
              <p>Trạng thái: <strong>chưa bật</strong></p>
              <Field label="Nhập mật khẩu để bắt đầu cài đặt">
                <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                       autoComplete="current-password" required />
              </Field>
              <button className="btn btn-primary">Bắt đầu cài đặt</button>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}

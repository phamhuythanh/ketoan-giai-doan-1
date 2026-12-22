import { useState, type FormEvent } from 'react';
import { api, errorText } from '../api';
import { useAuth } from '../auth';
import { Alert, Field } from '../components/ui';

export default function LoginPage() {
  const { refresh } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [otpStep, setOtpStep] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submitPassword(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const res = await api<{ otpRequired: boolean }>('/api/auth/login', {
        method: 'POST',
        body: { username, password },
      });
      setPassword('');
      if (res.otpRequired) setOtpStep(true);
      else await refresh();
    } catch (err) {
      setError(errorText(err));
    } finally {
      setBusy(false);
    }
  }

  async function submitOtp(e: FormEvent) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await api('/api/auth/otp', { method: 'POST', body: { code } });
      await refresh();
    } catch (err) {
      setError(errorText(err));
      setCode('');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-wrap">
      <div className="login-card">
        <div className="login-brand">
          <div className="logo">KT</div>
          <div>
            <div className="login-title">Phần mềm kế toán</div>
            <div className="muted">Đăng nhập để tiếp tục</div>
          </div>
        </div>

        {!otpStep ? (
          <form onSubmit={submitPassword} autoComplete="on">
            <Field label="Tên đăng nhập">
              <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username"
                     maxLength={50} required autoFocus />
            </Field>
            <Field label="Mật khẩu">
              <input type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                     autoComplete="current-password" maxLength={128} required />
            </Field>
            <Alert>{error}</Alert>
            <button className="btn btn-primary btn-block" disabled={busy}>
              {busy ? 'Đang kiểm tra...' : 'Đăng nhập'}
            </button>
          </form>
        ) : (
          <form onSubmit={submitOtp}>
            <p className="muted">Nhập mã 6 số trong ứng dụng xác thực (Google / Microsoft Authenticator).</p>
            <Field label="Mã xác thực">
              <input value={code} onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                     inputMode="numeric" autoComplete="one-time-code" required autoFocus className="otp-input" />
            </Field>
            <Alert>{error}</Alert>
            <button className="btn btn-primary btn-block" disabled={busy || code.length !== 6}>
              {busy ? 'Đang kiểm tra...' : 'Xác nhận'}
            </button>
            <button type="button" className="btn btn-link btn-block"
                    onClick={() => { setOtpStep(false); setCode(''); setError(''); }}>
              Quay lại
            </button>
          </form>
        )}
      </div>
    </div>
  );
}

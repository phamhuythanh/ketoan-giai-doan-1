import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { api, ensureCsrf, onApiError } from './api';
import type { Me } from './types';

interface AuthState {
  me: Me | null;
  loading: boolean;
  refresh: () => Promise<void>;
  logout: () => Promise<void>;
  can: (permission: string) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);

  const refresh = useCallback(async () => {
    try {
      setMe(await api<Me>('/api/auth/me'));
    } catch {
      setMe(null);
    } finally {
      setLoading(false);
    }
  }, []);

  const logout = useCallback(async () => {
    try {
      await api<void>('/api/auth/logout', { method: 'POST' });
    } finally {
      setMe(null);
      await ensureCsrf(true);
    }
  }, []);

  useEffect(() => {
    // Hết phiên / bị khóa giữa chừng -> về màn hình đăng nhập; phải đổi mật khẩu -> tải lại thông tin
    onApiError((err) => {
      if (err.status === 401 && err.code !== 'DANG_NHAP_THAT_BAI' && err.code !== 'OTP_SAI') setMe(null);
      if (err.code === 'PHAI_DOI_MAT_KHAU') void refresh();
    });
    void ensureCsrf().then(refresh);
    return () => onApiError(null);
  }, [refresh]);

  const can = useCallback((permission: string) => !!me?.permissions.includes(permission), [me]);

  return <AuthContext.Provider value={{ me, loading, refresh, logout, can }}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth phải dùng bên trong AuthProvider');
  return ctx;
}

// Gọi API backend. Cookie phiên là HttpOnly (JavaScript không đọc được);
// mọi request thay đổi dữ liệu gửi kèm mã CSRF lấy từ cookie XSRF-TOKEN.

export class ApiError extends Error {
  status: number;
  code: string;
  fields?: Record<string, string>;

  constructor(status: number, code: string, message: string, fields?: Record<string, string>) {
    super(message);
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

type Listener = (err: ApiError) => void;
let errorListener: Listener | null = null;

/** Đăng ký xử lý chung (hết phiên, phải đổi mật khẩu...). */
export function onApiError(listener: Listener | null) {
  errorListener = listener;
}

function readCookie(name: string): string | null {
  const prefix = name + '=';
  for (const part of document.cookie.split(';')) {
    const c = part.trim();
    if (c.startsWith(prefix)) return decodeURIComponent(c.substring(prefix.length));
  }
  return null;
}

export async function ensureCsrf(force = false): Promise<void> {
  if (!force && readCookie('XSRF-TOKEN')) return;
  await fetch('/api/auth/csrf', { credentials: 'same-origin', headers: { Accept: 'application/json' } });
}

interface Options {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE';
  body?: unknown;
}

export async function api<T>(path: string, options: Options = {}, retried = false): Promise<T> {
  const method = options.method ?? 'GET';
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (method !== 'GET') {
    await ensureCsrf();
    const token = readCookie('XSRF-TOKEN');
    if (token) headers['X-XSRF-TOKEN'] = token;
  }
  if (options.body !== undefined) headers['Content-Type'] = 'application/json';

  const res = await fetch(path, {
    method,
    headers,
    credentials: 'same-origin',
    body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
  });

  if (res.status === 204) return undefined as T;

  const text = await res.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }

  if (!res.ok) {
    const d = (data ?? {}) as { code?: string; message?: string; fields?: Record<string, string> };
    // Mã CSRF hết hạn (ví dụ sau khi đăng xuất): lấy mã mới rồi thử lại đúng 1 lần
    if (res.status === 403 && d.code === 'TU_CHOI' && method !== 'GET' && !retried) {
      await ensureCsrf(true);
      return api<T>(path, options, true);
    }
    const err = new ApiError(res.status, d.code ?? 'LOI', d.message ?? `Lỗi máy chủ (${res.status})`, d.fields);
    errorListener?.(err);
    throw err;
  }
  return data as T;
}

/** Thông báo lỗi dễ đọc (kèm lỗi từng trường nếu có). */
export function errorText(err: unknown): string {
  if (err instanceof ApiError) {
    const fields = err.fields ? Object.values(err.fields) : [];
    return fields.length ? `${err.message}: ${fields.join('; ')}` : err.message;
  }
  return 'Không kết nối được máy chủ, vui lòng thử lại';
}

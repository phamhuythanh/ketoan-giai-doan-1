/** 2026-01-31 -> 31/01/2026 */
export function fmtDate(iso?: string): string {
  if (!iso) return '';
  const [y, m, d] = iso.substring(0, 10).split('-');
  return `${d}/${m}/${y}`;
}

/** Thời điểm -> 31/01/2026 08:05:09 (giờ Việt Nam) */
export function fmtDateTime(iso?: string): string {
  if (!iso) return '';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleString('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', hour12: false });
}

/** Tên hiển thị cho mã hành động trong nhật ký */
const ACTIONS: Record<string, string> = {
  DANG_NHAP: 'Đăng nhập',
  DANG_NHAP_THAT_BAI: 'Đăng nhập thất bại',
  DANG_XUAT: 'Đăng xuất',
  TAM_KHOA_TAI_KHOAN: 'Tạm khóa tài khoản',
  CHON_CONG_TY: 'Chọn công ty',
  DOI_MAT_KHAU: 'Đổi mật khẩu',
  BAT_2FA: 'Bật xác thực 2 lớp',
  TAT_2FA: 'Tắt xác thực 2 lớp',
  TAO_CONG_TY: 'Tạo công ty',
  SUA_CONG_TY: 'Sửa công ty',
  TAO_NGUOI_DUNG: 'Tạo người dùng',
  SUA_NGUOI_DUNG: 'Sửa người dùng',
  CAP_LAI_MAT_KHAU: 'Cấp lại mật khẩu',
  MO_KHOA_TAI_KHOAN: 'Mở khóa tài khoản',
  XOA_2FA: 'Xóa xác thực 2 lớp',
  THEM_THANH_VIEN: 'Thêm thành viên',
  GAN_THANH_VIEN: 'Gán thành viên (quản trị)',
  DOI_VAI_TRO: 'Đổi vai trò',
  GO_THANH_VIEN: 'Gỡ thành viên',
  TAO_NAM_TAI_CHINH: 'Tạo năm tài chính',
  SUA_NAM_TAI_CHINH: 'Sửa năm tài chính',
  KHOA_SO: 'Khóa sổ',
  MO_SO: 'Mở sổ',
};

export function actionName(code: string): string {
  return ACTIONS[code] ?? code;
}

# Phần mềm kế toán – Giai đoạn 1: Nền tảng

Java 21 + Spring Boot 3.5 (backend) · React 19 + TypeScript (giao diện) · PostgreSQL 16 · Docker.

Giai đoạn 1 gồm: nhiều công ty (dữ liệu tách biệt), đăng nhập + xác thực 2 lớp (OTP), phân quyền theo vai trò,
nhật ký thao tác, năm tài chính và chế độ kế toán **TT133 / TT200 / TT99**.

---

## 1. Cấu trúc thư mục

```
ketoan/
├── backend/            Spring Boot (API)
│   └── src/main/resources/db/migration/   Tạo bảng (Flyway)
├── frontend/           React + nginx (HTTPS, header bảo mật)
├── deploy/db-init/     Tạo user CSDL lần đầu
├── db-tests/           Kiểm thử bảo mật tầng CSDL
├── scripts/            Sao lưu, tạo chứng chỉ tự ký
├── docker-compose.yml
└── .env.example        Mẫu cấu hình (sao chép thành .env)
```

## 2. Cài đặt trên máy chủ riêng (Docker)

Yêu cầu: máy chủ Linux (hoặc Windows Server có Docker), Docker Engine + Docker Compose, mở cổng 80/443.

```bash
# 1. Cấu hình
cp .env.example .env
# Điền từng giá trị trong .env. Tạo chuỗi ngẫu nhiên bằng:
openssl rand -base64 32

# 2. Chứng chỉ HTTPS
#    - Mạng nội bộ / chạy thử: chứng chỉ tự ký (trình duyệt sẽ cảnh báo)
./scripts/tao_chung_chi_tu_ky.sh ketoan.congty.local
#    - Chạy thật qua Internet: đặt chứng chỉ thật vào certs/fullchain.pem và certs/privkey.pem

# 3. Chạy
docker compose up -d --build
docker compose logs -f backend      # xem log, đợi dòng "Started KeToanApplication"
```

Mở `https://<địa-chỉ-máy-chủ>` và đăng nhập bằng `APP_ADMIN_USERNAME` / `APP_ADMIN_PASSWORD`.
Hệ thống bắt đổi mật khẩu ngay. **Sau khi đổi xong, xóa dòng `APP_ADMIN_PASSWORD` trong `.env`.**

### Lần đầu sử dụng
1. **Quản trị → Người dùng**: tạo tài khoản. Hệ thống sinh **mật khẩu tạm**, chỉ hiện một lần; người dùng phải đổi khi đăng nhập lần đầu.
2. **Quản trị → Công ty**: tạo công ty, bấm **Gán thành viên** để chỉ định *Kế toán trưởng* hoặc *Quản trị công ty* đầu tiên.
3. Người được gán đăng nhập, chọn công ty, vào **Năm tài chính** để tạo năm và chọn chế độ kế toán.
4. Từ đó, *Quản trị công ty* hoặc *Kế toán trưởng* tự thêm thành viên khác ở mục **Thành viên**.
5. Khuyến khích mọi người bật **xác thực 2 lớp** ở **Hồ sơ cá nhân**.

### Vai trò

| Vai trò | Năm tài chính | Khóa / mở sổ | Thành viên | Nhật ký |
|---|---|---|---|---|
| Quản trị công ty | Xem | – | Quản lý | Xem |
| Kế toán trưởng | Xem, sửa | Có | Quản lý | Xem |
| Kế toán viên | Xem | – | – | – |
| Giám đốc | Xem | – | – | Xem |
| Chỉ xem | Xem | – | – | – |

*Quản trị hệ thống* (tạo công ty, người dùng) là quyền riêng. Quản trị hệ thống **không tự động** xem được dữ liệu kế toán
của công ty, mà phải được gán làm thành viên (tách bạch trách nhiệm).

### Chế độ kế toán
- **TT99/2025/TT-BTC**: năm tài chính bắt đầu từ 01/01/2026 (thay thế TT200).
- **TT200/2014/TT-BTC**: chỉ cho năm tài chính bắt đầu trước 01/01/2026 (số liệu các năm cũ).
- **TT133/2016/TT-BTC**: doanh nghiệp nhỏ và vừa.

Mỗi năm tài chính áp dụng nhất quán một chế độ, tối đa 15 tháng, không chồng ngày với năm khác.

## 3. Bảo mật đã áp dụng

| Nhóm | Biện pháp |
|---|---|
| Đăng nhập | Mật khẩu băm BCrypt (cost 12); quy tắc mật khẩu mạnh; khóa tạm 15 phút sau 5 lần sai; giới hạn 10 lần/phút/IP (backend + nginx); thông báo lỗi chung, không lộ tài khoản nào tồn tại; thời gian phản hồi như nhau |
| Xác thực 2 lớp | TOTP (RFC 6238) tương thích Google / Microsoft Authenticator; khóa bí mật mã hóa AES-256-GCM trong CSDL; mỗi mã chỉ dùng 1 lần |
| Phiên | Lưu phía máy chủ; cookie HttpOnly + Secure + SameSite=Strict; đổi mã phiên khi đăng nhập; hết hạn sau 30 phút không thao tác; khóa / vô hiệu tài khoản là phiên bị hủy ngay ở request kế tiếp |
| CSRF | Mã CSRF bắt buộc cho mọi request thay đổi dữ liệu (cookie XSRF-TOKEN + header X-XSRF-TOKEN) |
| Phân quyền | Kiểm tra ở máy chủ cho **mọi** API; đọc lại quyền từ CSDL mỗi request (thu hồi có hiệu lực ngay); không tự sửa vai trò của chính mình |
| Tách dữ liệu công ty | 2 lớp: (1) code luôn lọc theo công ty; (2) **Row-Level Security của PostgreSQL**: user ứng dụng không phải chủ bảng, chỉ đọc / ghi được dòng của công ty đang chọn, kể cả khi code có lỗi |
| CSDL | 3 user tách quyền (superuser / chủ bảng / ứng dụng); ứng dụng không có quyền xóa năm tài chính, không tắt được RLS; truy vấn tham số hóa (chống SQL injection); cổng CSDL không mở ra ngoài |
| Nhật ký | Ghi đăng nhập (cả thất bại), mọi thay đổi quản trị / dữ liệu; **chỉ ghi thêm**: không ai sửa, xóa, TRUNCATE được, kể cả chủ CSDL |
| Web | HTTPS bắt buộc, TLS 1.2+; CSP chặt (không cho script lạ); chống nhúng iframe; HSTS; không gửi Referrer; React tự chống XSS |
| Lỗi | Không trả stack trace / câu SQL ra ngoài; lỗi hệ thống có mã tra cứu trong log |
| Container | Backend chạy user thường (không root), hệ thống file chỉ đọc, `no-new-privileges` |
| Bí mật | Mọi mật khẩu / khóa đọc từ biến môi trường; ứng dụng không khởi động nếu thiếu khóa mã hóa |

## 4. Kiểm thử

```bash
# Kiểm thử đơn vị backend (OTP theo bộ số chuẩn RFC 6238, mã hóa, quy tắc mật khẩu)
cd backend && mvn test

# Quét thư viện có lỗ hổng đã công bố (CVE). Lần đầu tải dữ liệu NVD khá lâu.
cd backend && mvn -Pquet-lo-hong verify
cd frontend && npm audit

# Kiểm thử bảo mật tầng CSDL. Chạy trên CSDL THỬ NGHIỆM, không chạy trên dữ liệu thật,
# vì bài kiểm thử sẽ ghi thêm dữ liệu mẫu.
cd db-tests
PGHOST=localhost PGPORT=5432 OWNER_PW=... APP_PW=... ./kiem_thu_rls.sh
```

## 5. Chạy để phát triển (không dùng Docker)

```bash
# CSDL: tạo user + database theo deploy/db-init/01-tao-user.sh
# Backend (cổng 8080). HTTP thường nên tắt cờ Secure của cookie:
cd backend
DB_OWNER_PASSWORD=... DB_APP_PASSWORD=... APP_ENCRYPTION_KEY=$(openssl rand -base64 32) \
APP_ADMIN_PASSWORD='MatKhau-Manh-2026' APP_COOKIE_SECURE=false mvn spring-boot:run

# Giao diện (cổng 5173, tự chuyển /api sang 8080)
cd frontend && npm install && npm run dev
```

## 6. Sao lưu

```bash
./scripts/sao_luu.sh          # tạo sao-luu/ketoan_YYYYMMDD_HHMMSS.sql.gz, giữ 30 ngày
```
Đặt lịch chạy hằng ngày (cron) và **chép bản sao lưu ra ngoài máy chủ**. Lưu `APP_ENCRYPTION_KEY` ở nơi an toàn:
mất khóa này thì mọi người dùng phải cài lại xác thực 2 lớp.

Khôi phục (trên CSDL trống):
```bash
gunzip -c sao-luu/ketoan_....sql.gz | docker compose exec -T db psql -U postgres -d ketoan
```

## 7. Giới hạn hiện tại / việc nên làm thêm

- Bộ đếm giới hạn đăng nhập nằm trong bộ nhớ của 1 máy chủ. Nếu chạy nhiều máy chủ backend cần chuyển sang bộ đếm dùng chung (Redis).
- Spring Boot 3.5 hết hạn hỗ trợ miễn phí giữa năm 2026. Nên nâng lên Spring Boot 4.x ở một giai đoạn sau.
- Superuser PostgreSQL vẫn có toàn quyền (kể cả xóa trigger nhật ký). Giữ kín mật khẩu superuser, chỉ dùng khi bảo trì.
- Trước khi dùng dữ liệu thật: nên thuê đơn vị độc lập **kiểm thử xâm nhập (pentest)**.

## 8. Lộ trình

1. **Nền tảng** (bản này)
2. Lõi kế toán: hệ thống tài khoản theo chế độ, chứng từ, ghi sổ, sổ cái, bảng cân đối phát sinh, chuyển đổi TT200 → TT99
3. Mua / bán hàng, kho, công nợ
4. Hóa đơn điện tử (lớp kết nối chung, gắn nhà cung cấp khi cần)
5. Nhân sự, chấm công, tiền lương
6. Tài sản cố định
7. Giá thành
8. Báo cáo tài chính & thuế

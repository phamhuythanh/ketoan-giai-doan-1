#!/usr/bin/env bash
# Kiểm thử bảo mật tầng CSDL (Row-Level Security, nhật ký chỉ ghi thêm).
# Chạy SAU khi ứng dụng đã khởi động 1 lần (Flyway đã tạo bảng), trên CSDL THỬ NGHIỆM, không chạy trên dữ liệu thật.
# Cách dùng: PGHOST=localhost PGPORT=5432 OWNER_PW=... APP_PW=... ./kiem_thu_rls.sh
set -u
DB=${PGDATABASE:-ketoan}
OWNER=${OWNER_USER:-ketoan_owner}
APP=${APP_USER:-ketoan_app}
A=11111111-1111-1111-1111-111111111111
B=22222222-2222-2222-2222-222222222222
# Năm ngẫu nhiên để chạy lại nhiều lần không bị trùng
Y=$((2100 + RANDOM % 7000)); Y2=$((Y + 1))
o(){ PGPASSWORD=$OWNER_PW psql -U "$OWNER" -d "$DB" -q -t -A -c "$1" 2>&1; }
a(){ PGPASSWORD=$APP_PW psql -U "$APP" -d "$DB" -q -t -A -c "$1" 2>&1; }
check(){ # $1 tên, $2 kết quả, $3 chuỗi mong đợi
  if grep -q -- "$3" <<<"$2"; then echo "ĐẠT  - $1"; else echo "LỖI  - $1"; echo "$2" | sed 's/^/        /'; fi; }

o "INSERT INTO company(id,code,name) VALUES ('$A','TEST_A','Test A'),('$B','TEST_B','Test B') ON CONFLICT DO NOTHING;" >/dev/null
check "Ghi năm TC đúng công ty"            "$(a "SELECT set_config('app.company_id','$A',false); INSERT INTO fiscal_year(company_id,name,start_date,end_date,regime_code) VALUES ('$A','T${Y}','${Y}-01-01','${Y}-12-31','TT99'); SELECT 'ok';")" "ok"
check "Chặn ghi năm TC sang công ty khác"   "$(a "SELECT set_config('app.company_id','$A',false); INSERT INTO fiscal_year(company_id,name,start_date,end_date,regime_code) VALUES ('$B','T${Y}','${Y}-01-01','${Y}-12-31','TT99');")" "row-level security"
check "Không chọn công ty thì không thấy dữ liệu" "$(a "SELECT count(*) FROM fiscal_year;")" "^0$"
check "Công ty B không thấy dữ liệu công ty A"   "$(a "SELECT set_config('app.company_id','$B',false); SELECT count(*) FROM fiscal_year WHERE company_id='$A';")" "^0$"
check "Chặn chồng ngày năm TC"              "$(a "SELECT set_config('app.company_id','$A',false); INSERT INTO fiscal_year(company_id,name,start_date,end_date,regime_code) VALUES ('$A','T${Y}b','${Y}-06-01','${Y2}-05-31','TT99');")" "chồng ngày"
check "Ứng dụng không xóa được năm TC"      "$(a "DELETE FROM fiscal_year;")" "permission denied"
check "Ứng dụng không tắt được RLS"         "$(a "ALTER TABLE fiscal_year DISABLE ROW LEVEL SECURITY;")" "must be owner"
check "Chặn ghi nhật ký sang công ty khác"  "$(a "SELECT set_config('app.company_id','$A',false); INSERT INTO audit_log(company_id,action) VALUES ('$B','TEST');")" "row-level security"
check "Ứng dụng không sửa được nhật ký"     "$(a "UPDATE audit_log SET action='X';")" "permission denied"
o "INSERT INTO audit_log(action) VALUES ('KIEM_THU');" >/dev/null
check "Ứng dụng không sửa được nhật ký (có dữ liệu)" "$(a "UPDATE audit_log SET action='X';")" "permission denied"
check "Chủ CSDL cũng không sửa được nhật ký" "$(o "UPDATE audit_log SET action='X';")" "không được sửa"
check "Chủ CSDL cũng không xóa được nhật ký" "$(o "DELETE FROM audit_log;")" "không được sửa"
check "Không ai TRUNCATE được nhật ký" "$(o "TRUNCATE audit_log;")" "không được sửa"

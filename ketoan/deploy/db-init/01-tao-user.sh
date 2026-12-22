#!/bin/sh
# Chạy MỘT lần khi khởi tạo CSDL lần đầu (thư mục dữ liệu còn trống).
# Tạo 2 user tách biệt quyền:
#   ketoan_owner : chủ sở hữu CSDL, dùng để tạo / nâng cấp bảng (Flyway). Không phải superuser.
#   ketoan_app   : ứng dụng dùng hằng ngày. Không phải chủ bảng -> Row-Level Security luôn áp dụng.
set -e
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
     -v owner_pw="$DB_OWNER_PASSWORD" -v app_pw="$DB_APP_PASSWORD" <<'SQL'
CREATE ROLE ketoan_owner LOGIN PASSWORD :'owner_pw' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE ketoan_app   LOGIN PASSWORD :'app_pw'   NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE DATABASE ketoan OWNER ketoan_owner ENCODING 'UTF8' TEMPLATE template0;
REVOKE ALL ON DATABASE ketoan FROM PUBLIC;
GRANT CONNECT ON DATABASE ketoan TO ketoan_app;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname ketoan <<'SQL'
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO ketoan_owner;
SQL

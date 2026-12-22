-- =====================================================================
-- GIAI ĐOẠN 1 - NỀN TẢNG
-- Công ty, người dùng, thành viên (vai trò theo công ty), chế độ kế toán,
-- năm tài chính, nhật ký thao tác.
--
-- Bảo mật dữ liệu nhiều công ty:
--   * Ứng dụng chạy bằng user CSDL riêng (${app_user}), KHÔNG phải chủ sở hữu bảng,
--     KHÔNG phải superuser -> Row-Level Security (RLS) luôn được áp dụng.
--   * Mỗi kết nối được gán app.company_id; bảng dữ liệu của công ty chỉ thấy/ghi
--     được dòng của đúng công ty đó, kể cả khi code ứng dụng quên lọc.
--   * Nhật ký (audit_log) chỉ được ghi thêm, không sửa / xóa được.
-- =====================================================================

-- Công ty hiện hành của kết nối (NULL nếu chưa chọn)
CREATE FUNCTION app_current_company() RETURNS uuid
    LANGUAGE sql STABLE
AS $$ SELECT NULLIF(current_setting('app.company_id', true), '')::uuid $$;

-- Kết nối hiện hành có phải quản trị hệ thống không
CREATE FUNCTION app_is_system_admin() RETURNS boolean
    LANGUAGE sql STABLE
AS $$ SELECT COALESCE(current_setting('app.system_admin', true), '') = 'on' $$;

-- ---------------------------------------------------------------------
-- Công ty
-- ---------------------------------------------------------------------
CREATE TABLE company (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code        varchar(20)  NOT NULL UNIQUE,
    name        varchar(255) NOT NULL,
    tax_code    varchar(14),
    address     varchar(500),
    active      boolean      NOT NULL DEFAULT true,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    version     bigint       NOT NULL DEFAULT 0,
    CONSTRAINT company_code_format CHECK (code ~ '^[A-Z0-9_-]{2,20}$'),
    CONSTRAINT company_tax_code_format CHECK (tax_code IS NULL OR tax_code ~ '^[0-9]{10}(-[0-9]{3})?$')
);

-- ---------------------------------------------------------------------
-- Người dùng
-- ---------------------------------------------------------------------
CREATE TABLE app_user (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    username             varchar(50)  NOT NULL UNIQUE,
    full_name            varchar(150) NOT NULL,
    email                varchar(150),
    password_hash        varchar(100) NOT NULL,
    system_admin         boolean      NOT NULL DEFAULT false,
    active               boolean      NOT NULL DEFAULT true,
    must_change_password boolean      NOT NULL DEFAULT true,
    failed_attempts      integer      NOT NULL DEFAULT 0,
    locked_until         timestamptz,
    totp_secret_enc      varchar(255),
    totp_enabled         boolean      NOT NULL DEFAULT false,
    totp_last_step       bigint       NOT NULL DEFAULT 0,
    password_changed_at  timestamptz,
    created_at           timestamptz  NOT NULL DEFAULT now(),
    version              bigint       NOT NULL DEFAULT 0,
    CONSTRAINT app_user_username_lower CHECK (username = lower(username)),
    CONSTRAINT app_user_username_format CHECK (username ~ '^[a-z0-9._-]{3,50}$')
);

-- ---------------------------------------------------------------------
-- Thành viên: người dùng thuộc công ty nào, với vai trò gì
-- ---------------------------------------------------------------------
CREATE TABLE membership (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid        NOT NULL REFERENCES app_user (id),
    company_id  uuid        NOT NULL REFERENCES company (id),
    role        varchar(30) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint      NOT NULL DEFAULT 0,
    CONSTRAINT membership_unique UNIQUE (user_id, company_id),
    CONSTRAINT membership_role CHECK (role IN ('QUAN_TRI_CONG_TY', 'KE_TOAN_TRUONG', 'KE_TOAN_VIEN', 'GIAM_DOC', 'CHI_XEM'))
);
CREATE INDEX membership_company_idx ON membership (company_id);

-- ---------------------------------------------------------------------
-- Chế độ kế toán
-- ---------------------------------------------------------------------
CREATE TABLE accounting_regime (
    code          varchar(10)  PRIMARY KEY,
    name          varchar(255) NOT NULL,
    legal_basis   varchar(255) NOT NULL,
    -- Áp dụng cho năm tài chính bắt đầu trong khoảng [year_start_from, year_start_to]
    year_start_from date,
    year_start_to   date,
    sort_order    integer      NOT NULL
);

-- ---------------------------------------------------------------------
-- Năm tài chính (dữ liệu riêng của từng công ty -> RLS)
-- ---------------------------------------------------------------------
CREATE TABLE fiscal_year (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id   uuid        NOT NULL REFERENCES company (id),
    name         varchar(20) NOT NULL,
    start_date   date        NOT NULL,
    end_date     date        NOT NULL,
    regime_code  varchar(10) NOT NULL REFERENCES accounting_regime (code),
    status       varchar(10) NOT NULL DEFAULT 'OPEN',
    created_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint      NOT NULL DEFAULT 0,
    CONSTRAINT fiscal_year_dates CHECK (end_date > start_date),
    CONSTRAINT fiscal_year_max_len CHECK (end_date < start_date + INTERVAL '15 months'),
    CONSTRAINT fiscal_year_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT fiscal_year_unique_start UNIQUE (company_id, start_date),
    CONSTRAINT fiscal_year_unique_name UNIQUE (company_id, name)
);

ALTER TABLE fiscal_year ENABLE ROW LEVEL SECURITY;
CREATE POLICY fiscal_year_tenant ON fiscal_year
    USING (company_id = app_current_company())
    WITH CHECK (company_id = app_current_company());

-- Không cho 2 năm tài chính của cùng công ty chồng ngày lên nhau
CREATE FUNCTION fiscal_year_no_overlap() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM fiscal_year f
               WHERE f.company_id = NEW.company_id
                 AND f.id <> NEW.id
                 AND f.start_date <= NEW.end_date
                 AND NEW.start_date <= f.end_date) THEN
        RAISE EXCEPTION 'Năm tài chính bị chồng ngày với năm khác của công ty'
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER fiscal_year_no_overlap_trg
    BEFORE INSERT OR UPDATE ON fiscal_year
    FOR EACH ROW EXECUTE FUNCTION fiscal_year_no_overlap();

-- ---------------------------------------------------------------------
-- Nhật ký thao tác (chỉ ghi thêm)
-- ---------------------------------------------------------------------
CREATE TABLE audit_log (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    at          timestamptz NOT NULL DEFAULT now(),
    user_id     uuid,
    username    varchar(50),
    company_id  uuid,
    action      varchar(50) NOT NULL,
    entity      varchar(50),
    entity_id   varchar(50),
    detail      jsonb,
    ip          varchar(45)
);
CREATE INDEX audit_log_company_at_idx ON audit_log (company_id, at DESC);
CREATE INDEX audit_log_at_idx ON audit_log (at DESC);

ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
-- Xem: nhật ký của công ty đang chọn; nhật ký hệ thống (không gắn công ty) chỉ quản trị hệ thống xem
CREATE POLICY audit_log_select ON audit_log FOR SELECT
    USING (company_id = app_current_company()
           OR (company_id IS NULL AND app_is_system_admin()));
-- Ghi: chỉ ghi cho công ty đang chọn hoặc nhật ký hệ thống
CREATE POLICY audit_log_insert ON audit_log FOR INSERT
    WITH CHECK (company_id IS NULL OR company_id = app_current_company());

CREATE FUNCTION audit_log_readonly() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Nhật ký thao tác không được sửa hoặc xóa';
END $$;
CREATE TRIGGER audit_log_no_update
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_readonly();
CREATE TRIGGER audit_log_no_truncate
    BEFORE TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION audit_log_readonly();

-- ---------------------------------------------------------------------
-- Quyền cho user ứng dụng (tối thiểu cần thiết)
-- ---------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO ${app_user};
GRANT SELECT, INSERT, UPDATE ON company, app_user TO ${app_user};
GRANT SELECT, INSERT, UPDATE, DELETE ON membership TO ${app_user};
GRANT SELECT ON accounting_regime TO ${app_user};
GRANT SELECT, INSERT, UPDATE ON fiscal_year TO ${app_user};
GRANT SELECT, INSERT ON audit_log TO ${app_user};
GRANT EXECUTE ON FUNCTION app_current_company(), app_is_system_admin() TO ${app_user};

-- Chế độ kế toán doanh nghiệp
-- TT99/2025/TT-BTC thay thế TT200/2014/TT-BTC, áp dụng cho năm tài chính bắt đầu từ 01/01/2026.
-- TT200 chỉ còn dùng cho năm tài chính bắt đầu trước 01/01/2026 (số liệu các năm cũ).
INSERT INTO accounting_regime (code, name, legal_basis, year_start_from, year_start_to, sort_order) VALUES
    ('TT133', 'Chế độ kế toán doanh nghiệp nhỏ và vừa', 'Thông tư 133/2016/TT-BTC', NULL, NULL, 1),
    ('TT200', 'Chế độ kế toán doanh nghiệp (trước 2026)', 'Thông tư 200/2014/TT-BTC', NULL, DATE '2025-12-31', 2),
    ('TT99',  'Chế độ kế toán doanh nghiệp (từ 2026)', 'Thông tư 99/2025/TT-BTC', DATE '2026-01-01', NULL, 3);

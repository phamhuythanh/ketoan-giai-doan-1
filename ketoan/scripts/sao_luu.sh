#!/usr/bin/env bash
# Sao lưu CSDL (nén). Nên đặt lịch chạy hằng ngày (cron) và chép bản sao lưu ra NGOÀI máy chủ.
# Ví dụ cron 23:30 mỗi ngày:  30 23 * * * /duong-dan/ketoan/scripts/sao_luu.sh >> /var/log/ketoan-saoluu.log 2>&1
set -euo pipefail
cd "$(dirname "$0")/.."
THU_MUC=${THU_MUC_SAO_LUU:-./sao-luu}
GIU_NGAY=${GIU_NGAY:-30}
mkdir -p "$THU_MUC"
TEN="$THU_MUC/ketoan_$(date +%Y%m%d_%H%M%S).sql.gz"
docker compose exec -T db pg_dump -U postgres -d ketoan --no-owner | gzip > "$TEN"
chmod 600 "$TEN"
echo "$(date '+%F %T') Đã sao lưu: $TEN ($(du -h "$TEN" | cut -f1))"
find "$THU_MUC" -name 'ketoan_*.sql.gz' -mtime +"$GIU_NGAY" -delete

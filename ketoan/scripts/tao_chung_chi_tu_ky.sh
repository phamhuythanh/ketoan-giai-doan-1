#!/usr/bin/env bash
# Tạo chứng chỉ HTTPS TỰ KÝ để dùng trong mạng nội bộ / chạy thử.
# Trình duyệt sẽ cảnh báo vì chứng chỉ tự ký. Dùng thật qua Internet nên mua chứng chỉ hoặc dùng Let's Encrypt.
set -euo pipefail
cd "$(dirname "$0")/.."
TEN_MAY=${1:-ketoan.local}
mkdir -p certs
openssl req -x509 -nodes -newkey rsa:3072 -days 825 \
  -keyout certs/privkey.pem -out certs/fullchain.pem \
  -subj "/CN=$TEN_MAY" -addext "subjectAltName=DNS:$TEN_MAY,DNS:localhost,IP:127.0.0.1"
chmod 600 certs/privkey.pem
echo "Đã tạo certs/fullchain.pem và certs/privkey.pem cho $TEN_MAY"

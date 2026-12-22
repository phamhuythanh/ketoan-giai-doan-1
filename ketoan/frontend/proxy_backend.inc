proxy_pass http://backend:8080;
proxy_http_version 1.1;
proxy_set_header Host $host;
# Ghi đè (không nối thêm) để người dùng không giả mạo được IP
proxy_set_header X-Forwarded-For $remote_addr;
proxy_set_header X-Real-IP $remote_addr;
proxy_set_header X-Forwarded-Proto $scheme;
proxy_read_timeout 120s;

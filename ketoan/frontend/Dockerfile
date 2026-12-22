# ---- Build giao diện ----
FROM node:22-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Nginx phục vụ giao diện + chuyển /api sang backend ----
FROM nginx:1.27-alpine
COPY --from=build /src/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY proxy_backend.inc /etc/nginx/conf.d/proxy_backend.inc
EXPOSE 80 443

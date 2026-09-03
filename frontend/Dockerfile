# ---- Build (Node) ----
FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
# ng build mặc định = production (dùng environment.prod.ts -> apiBaseUrl '/api')
RUN npm run build

# ---- Serve (nginx chạy non-root) ----
# Image unprivileged: chạy bằng user nginx (uid 101), lắng nghe cổng 8080.
FROM nginxinc/nginx-unprivileged:1.27-alpine
COPY nginx.conf /etc/nginx/templates/default.conf.template
# Builder "application" của Angular xuất ra thư mục browser/
COPY --from=build /app/dist/jd-interview-frontend/browser /usr/share/nginx/html
EXPOSE 8080

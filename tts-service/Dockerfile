# ---- Build deps (có sẵn compiler nếu wheel musl thiếu) ----
FROM python:3.12-alpine AS build
RUN apk add --no-cache gcc musl-dev libffi-dev
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir --prefix=/install -r requirements.txt

# ---- Run (Alpine thuần, không kèm toolchain -> ảnh nhỏ) ----
FROM python:3.12-alpine
WORKDIR /app
COPY --from=build /install /usr/local
COPY app.py .
RUN adduser -D -u 1001 appuser
USER appuser
EXPOSE 8001
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8001"]

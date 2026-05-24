#!/usr/bin/env bash
# Генерация самоподписанного сертификата для демо (ЗИС.2 ФСТЭК).
# Для production используйте сертификат от доверенного УЦ (в т.ч. аккредитованного ФСТЭК).
set -euo pipefail
DIR="$(cd "$(dirname "$0")" && pwd)"
CERT_DIR="$DIR"

echo "[TLS] Генерация самоподписанного сертификата..."

openssl req -x509 -nodes -days 3650 \
  -newkey rsa:2048 \
  -keyout "$CERT_DIR/nginx-selfsigned.key" \
  -out  "$CERT_DIR/nginx-selfsigned.crt" \
  -subj "/C=RU/ST=Moscow/L=Moscow/O=GatewayDemo/CN=localhost" \
  -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"

echo "[TLS] Сертификат создан: $CERT_DIR/nginx-selfsigned.crt"
echo "[TLS] Ключ создан:       $CERT_DIR/nginx-selfsigned.key"
echo ""
echo "ВНИМАНИЕ: Самоподписанный сертификат предназначен только для разработки/демонстрации."
echo "Для объекта КИИ необходим сертификат от УЦ, аккредитованного ФСБ/ФСТЭК России."

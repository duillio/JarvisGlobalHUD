#!/usr/bin/env bash
set -euo pipefail

WATCH_SERIAL="${1:-}"
PHONE_SERIAL="${2:-}"
DIST_DIR="$(cd "$(dirname "$0")/.." && pwd)/dist"

echo "=== Dispositivos ADB detectados ==="
adb devices -l

if [[ -z "$WATCH_SERIAL" && -z "$PHONE_SERIAL" ]]; then
  echo ""
  echo "Uso seguro (informe o serial exato):"
  echo "  ./scripts/install-linux.sh <SERIAL_WATCH8> [SERIAL_S25]"
  exit 0
fi

if [[ -n "$WATCH_SERIAL" ]]; then
  echo "Instalando Watch Face no Galaxy Watch 8 ($WATCH_SERIAL)..."
  adb -s "$WATCH_SERIAL" install -r "$DIST_DIR/JarvisGlobalHUD-WatchFace.apk"
  echo "Instalando Wear Companion no Galaxy Watch 8 ($WATCH_SERIAL)..."
  adb -s "$WATCH_SERIAL" install -r "$DIST_DIR/JarvisGlobalHUD-WearCompanion.apk"
fi

if [[ -n "$PHONE_SERIAL" ]]; then
  echo "Instalando Mobile Companion no Smartphone ($PHONE_SERIAL)..."
  adb -s "$PHONE_SERIAL" install -r "$DIST_DIR/JarvisGlobalHUD-MobileCompanion.apk"
fi

echo "Instalacao concluida com sucesso!"

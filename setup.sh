#!/bin/bash
# Jalankan di dalam Debian (proot-distro), sekali saja.
set -e
apt-get update
apt-get install -y curl ca-certificates chromium ffmpeg g++ python3 python3-pip python3-numpy python3-scipy python3-opencv
curl -fsSL https://deb.nodesource.com/setup_22.x | bash -
apt-get install -y nodejs
cd "$(dirname "$0")"
PUPPETEER_SKIP_DOWNLOAD=1 npm install --no-audit --no-fund
pip install --break-system-packages playwright
echo "Selesai. Jalankan: bash start.sh"

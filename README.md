# Renderbox untuk Termux

Server Node.js lokal: project masuk, MP4 keluar. Engine: Remotion, HyperFrames, Puppeteer + Chromium, FFmpeg, Python, g++.

## Pasang (sekali)
Di Termux:

    pkg update && pkg install -y proot-distro git
    proot-distro install debian
    proot-distro login debian

Di dalam Debian:

    apt-get update && apt-get install -y git
    git clone https://github.com/tirtaargi-crypto/renderbox.git
    cd renderbox && bash setup.sh

## Jalankan
    proot-distro login debian
    cd renderbox && bash start.sh

Buka http://localhost:4321 di browser HP.

## Input
- .zip berisi Remotion, index.html (CSS, canvas, three.js), main.py, atau main.cpp
- .html, .py, .cpp satuan
- .glb dan sebagian mode lain lewat /browser.html (butuh internet)

Script Python/C++ menulis video ke path di env OUT.
Server menjalankan kode yang diupload. Pakai hanya source yang dipercaya.

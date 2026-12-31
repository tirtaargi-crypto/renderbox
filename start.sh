#!/bin/bash
cd "$(dirname "$0")"
export PIP_BREAK_SYSTEM_PACKAGES=1 PYTHONUNBUFFERED=1 PUPPETEER_SKIP_DOWNLOAD=1
export PRODUCER_HEADLESS_SHELL_PATH=/usr/bin/chromium
npm start

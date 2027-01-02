# RenderKode
Render HTML, CSS, three.js, Remotion, Python (`main.py`), dan C++ ke MP4 di HP.
Build: tab Actions, workflow "Build APK".

## Render Cloud (GitHub Actions dari APK)
1. Tekan **GitHub**, lalu **Buat token**, Generate, salin.
2. Tempel, tekan **Sambungkan**.
3. Pilih file, tekan **Render video**.

### Mode HP
- Dirender frame demi frame lewat GPU HP dengan jam virtual yang sama dengan Cloud, jadi tidak ada frame yang hilang.
- Kalau perkiraannya lebih dari 8 menit, app menyarankan Cloud.
- Tidak bisa di HP: Blender, dan skrip Python yang butuh build.py, OpenCV, SciPy, ffmpeg, atau Playwright.
- Video/GIF di dalam halaman tidak ikut bergerak (sama seperti Cloud).
- Butuh Android System WebView yang masih diperbarui.

### Kecepatan mode Cloud
- Halaman dengan `window.renderFrame(t)` + `window.DUR` (atau `window.__seek(t)`) dibagi sampai 20 mesin. Gambar harus ditentukan oleh `t` saja (tidak bergantung frame sebelumnya).
- Animasi HTML/CSS/DOM yang panjang juga dibagi. Canvas/WebGL lain dan Python tetap satu mesin, karena bisa bergantung pada frame sebelumnya.
- Audio bernama `audio`, `music`, atau `bgm` di dalam ZIP ikut digabung.
- Makin banyak mesin, makin banyak menit Actions terpakai (tiap mesin perlu waktu persiapan).

## Blender (mode Cloud)
Pilih `.blend`, skrip `.py` berisi `import bpy`, atau ZIP-nya. Blender 4.5 LTS, dirender di 20 job paralel.
Resolusi, fps, sampel, dan durasi mengikuti file. Pack tekstur ke dalam .blend, dan bake simulasi dulu.

# RenderKode
Render HTML, CSS, three.js, Remotion, Python (`main.py`), dan C++ ke MP4 di HP.
Build: tab Actions, workflow "Build APK".

## Render Cloud (GitHub Actions dari APK)
1. Tekan **GitHub**, lalu **Buat token**, Generate, salin.
2. Tempel, tekan **Sambungkan**.
3. Pilih file, tekan **Render video**.

## Blender (mode Cloud)
Pilih `.blend`, skrip `.py` berisi `import bpy`, atau ZIP-nya. Blender 4.5 LTS, dirender di 20 job paralel.
Resolusi, fps, sampel, dan durasi mengikuti file. Pack tekstur ke dalam .blend, dan bake simulasi dulu.

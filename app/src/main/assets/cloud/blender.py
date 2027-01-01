"""Dijalankan di dalam Blender: -- <folder job> <bagian> <jumlah bagian> <folder keluaran>.
Resolusi, fps, sampel, engine, dan efek mengikuti file user; tidak ada yang diturunkan."""
import json, os, pathlib, runpy, subprocess, sys
import bpy

job_dir, part, parts, out = sys.argv[sys.argv.index("--") + 1:]
job_dir, out = pathlib.Path(job_dir).resolve(), pathlib.Path(out).resolve()
part, parts = int(part), int(parts)
frames_dir = out.parent / "frames"
out.mkdir(parents=True, exist_ok=True)
frames_dir.mkdir(exist_ok=True)
entry = job_dir / "work" / json.loads((job_dir / "job.json").read_text())["entry"]

if entry.suffix.lower() == ".blend":
    bpy.ops.wm.open_mainfile(filepath=str(entry))
else:
    # Skrip hanya perlu menyusun scene. Panggilan render di dalam skrip dilewati
    # supaya tiap job cuma merender bagiannya sendiri.
    real = bpy.ops

    class Render:
        def __getattr__(self, name):
            return (lambda *a, **k: {"FINISHED"}) if name == "render" else getattr(real.render, name)

    class Ops:
        def __getattr__(self, name):
            return Render() if name == "render" else getattr(real, name)

    os.environ.setdefault("OUT", str(out.parent / "abaikan.mp4"))
    os.environ.setdefault("VIDEO_OUT", os.environ["OUT"])
    os.chdir(entry.parent)
    sys.path.insert(0, str(entry.parent))
    bpy.ops = Ops()
    try:
        runpy.run_path(str(entry), run_name="__main__")
    finally:
        bpy.ops = real

scene = bpy.context.scene
r = scene.render
if scene.camera is None:
    sys.exit("ERR: scene tidak punya kamera aktif")
hilang = [i.name for i in bpy.data.images
          if i.source == "FILE" and not i.packed_file and not os.path.exists(bpy.path.abspath(i.filepath))]
if hilang:
    sys.exit("ERR: tekstur tidak ada di zip: " + ", ".join(hilang[:5]) + " (pakai File > External Data > Pack Resources)")

frames = list(range(scene.frame_start, scene.frame_end + 1, scene.frame_step))
a, b = len(frames) * part // parts, len(frames) * (part + 1) // parts

editor = scene.sequence_editor
if part == 0 and editor:
    strips = editor.strips_all if hasattr(editor, "strips_all") else editor.sequences_all
    if any(s.type == "SOUND" for s in strips):
        bpy.ops.sound.mixdown(filepath=str(out / "audio.wav"), container="WAV", codec="PCM")

if a == b:
    print("Bagian ini tidak punya frame")
    sys.exit(0)

fps = r.fps / r.fps_base / scene.frame_step
scene.frame_start, scene.frame_end = frames[a], frames[b - 1]
if hasattr(r.image_settings, "media_type"):
    r.image_settings.media_type = "IMAGE"
r.image_settings.file_format = "PNG"
r.image_settings.color_mode = "RGB"
r.use_file_extension = True
r.use_overwrite = True
r.use_placeholder = False
r.use_persistent_data = True   # lebih cepat, hasil sama
r.filepath = str(frames_dir / "f_")
print(f"Bagian {part + 1}/{parts}: frame {frames[a]}-{frames[b - 1]}, engine {r.engine}", flush=True)
bpy.ops.render.render(animation=True)

subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-framerate", f"{fps:.6f}", "-pattern_type", "glob",
                "-i", str(frames_dir / "*.png"), "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:v", "libx264", "-crf", "16", "-pix_fmt", "yuv420p", str(out / f"part_{part:02d}.mp4")], check=True)

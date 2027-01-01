"""Dijalankan di GitHub Actions. Isi job: render.py, job.json, work/, assets/.

  python render.py plan    -> daftar bagian untuk matrix workflow
  python render.py         -> render bagian PART dari PARTS
  python render.py merge   -> gabungkan HASIL/part_*.mp4 jadi video.mp4
"""
import base64, json, math, mimetypes, multiprocessing, os, pathlib, re, runpy, subprocess, sys, time
from urllib.parse import unquote, urlsplit

ROOT = pathlib.Path(__file__).resolve().parent
JOB = json.loads((ROOT / "job.json").read_text())
HASIL = pathlib.Path(os.environ.get("HASIL", ROOT / "hasil")).resolve()
HASIL.mkdir(parents=True, exist_ok=True)
VIDEO = HASIL / "video.mp4"
BASE = "https://appassets.androidplatform.net"
ENC = ["-c:v", "libx264", "-crf", os.environ.get("CRF", "18"), "-pix_fmt", "yuv420p", "-movflags", "+faststart"]
PART, PARTS = int(os.environ.get("PART", 0)), int(os.environ.get("PARTS", 1))
MAX_PARTS = 20  # batas job bersamaan akun GitHub gratis

# jam virtual: tiap frame dihitung pas, tidak patah walau server lambat
CLOCK = """(()=>{let now=0,id=0,raf=new Map();const timers=new Map(),first=new WeakMap(),D=Date,epoch=__EPOCH__;
// Math.random berbenih tetap: semua bagian menghasilkan gambar yang sama
let seed=1234567;Math.random=()=>{seed=seed+0x6D2B79F5|0;let x=Math.imul(seed^seed>>>15,1|seed);x=x+Math.imul(x^x>>>7,61|x)^x;return((x^x>>>14)>>>0)/4294967296};
performance.now=()=>now;
window.Date=class extends D{constructor(...a){super(...(a.length?a:[epoch+now]))}static now(){return epoch+now}};
window.requestAnimationFrame=f=>{raf.set(++id,f);return id};window.cancelAnimationFrame=i=>raf.delete(i);
const add=(f,ms,a,every)=>{if(typeof f!=='function')return 0;timers.set(++id,{f,a,at:now+Math.max(+ms||0,1),every:every?Math.max(+ms||0,1):0});return id};
window.setTimeout=(f,ms,...a)=>add(f,ms,a,false);window.setInterval=(f,ms,...a)=>add(f,ms,a,true);
window.clearTimeout=window.clearInterval=i=>timers.delete(i);
const call=(f,a)=>{try{f(...a)}catch(e){console.error(e)}};
window.__step=ms=>{const end=now+ms;while(now<end-1e-6){const next=Math.min(end,now+1000/60);
 for(let guard=0;guard<1000;guard++){let k=null,t=null;for(const [i,x] of timers)if(x.at<=next&&(!t||x.at<t.at)){k=i;t=x}
  if(!t)break;now=Math.max(now,t.at);if(t.every)t.at+=t.every;else timers.delete(k);call(t.f,t.a)}
 now=next;const q=raf;raf=new Map();for(const f of q.values())call(f,[now])}
 for(const a of document.getAnimations()){if(!first.has(a))first.set(a,now-ms);a.pause();a.currentTime=now-first.get(a)}};
window.__anchor=()=>{for(const a of document.getAnimations()){first.set(a,now);a.pause();a.currentTime=0}};
const hold=()=>{const s=document.createElement('style');s.textContent='*,*::before,*::after{animation-play-state:paused!important}';document.documentElement.appendChild(s)};
if(document.documentElement)hold();else new MutationObserver((_,o)=>{if(document.documentElement){o.disconnect();hold()}}).observe(document,{childList:true});
})()"""


def ffmpeg(*args):
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", *map(str, args)], check=True)


def python_job():
    script = ROOT / "work" / JOB["entry"]
    code = script.read_text(errors="ignore")
    frames = HASIL / "frames"
    # skrip lama menulis langsung ke OUT=video.mp4, skrip app menulis PNG ke folder OUT
    png = ".png" in code.lower()
    if png:
        frames.mkdir(exist_ok=True)
    os.environ["OUT"] = str(frames if png else VIDEO)
    os.chdir(script.parent)
    sys.path.insert(0, str(script.parent))
    try:
        runpy.run_path(str(script), run_name="__main__")
    except subprocess.CalledProcessError as e:
        # tampilkan error asli dari proses anak supaya masuk catatan
        print(str(e.stderr or "")[-3000:], flush=True)
        raise
    images = sorted(frames.glob("*.png")) if frames.is_dir() else []
    if images:
        listing = HASIL / "frames.txt"
        listing.write_text("".join(f"file '{p}'\nduration {1 / JOB['fps']}\n" for p in images))
        ffmpeg("-f", "concat", "-safe", "0", "-i", listing, "-vf",
               f"fps={JOB['fps']},scale=trunc(iw/2)*2:trunc(ih/2)*2", *ENC, VIDEO)
    elif not VIDEO.is_file():
        found = sorted(script.parent.rglob("*.mp4"), key=lambda p: p.stat().st_mtime)
        if not found:
            sys.exit("main.py tidak menghasilkan PNG di OUT maupun file MP4")
        VIDEO.write_bytes(found[-1].read_bytes())


def serve(route):
    path = unquote(urlsplit(route.request.url).path).lstrip("/")
    f = (ROOT / path).resolve()
    if path.split("/")[0] not in ("work", "assets") or not f.is_relative_to(ROOT) or not f.is_file():
        return route.fulfill(status=404, body="")
    kind = {".js": "text/javascript", ".mjs": "text/javascript", ".wasm": "application/wasm"}.get(
        f.suffix) or mimetypes.guess_type(f.name)[0] or "application/octet-stream"
    route.fulfill(path=str(f), content_type=kind, headers={"Access-Control-Allow-Origin": "*"})


def sources():
    """Semua kode milik project (bukan library) untuk menentukan cara render."""
    work = ROOT / "work"
    files = [p for p in work.rglob("*") if p.is_file() and (p.suffix.lower() in (".html", ".htm", ".js", ".mjs", ".jsx", ".tsx", ".ts")
             or p.name == "comp.txt") and "node_modules" not in p.parts and not p.name.endswith(".min.js") and p.stat().st_size < 2_000_000]
    return "\n".join(p.read_text(errors="ignore") for p in files)


def analyze():
    """seek   = halaman bisa lompat ke waktu mana pun (paling cepat)
       replay = animasi HTML/CSS/DOM: dimajukan tanpa screenshot sampai awal bagian (murah)
       serial = canvas/WebGL/video yang mungkin menyimpan keadaan: satu proses, urut dari awal"""
    if JOB["type"] != "web":
        return "serial"
    code = sources()
    if re.search(r"window\.__seek\s*=", code) or (re.search(r"window\.renderFrame\s*=", code) and re.search(r"window\.DUR\s*=", code)):
        return "seek"
    if re.search(r"getContext\s*\(|<canvas|createElement\(\s*['\"]canvas|WebGL|\bTHREE\b|from\s+['\"]three|\bPIXI\b|\bp5\b|OffscreenCanvas|<video|<animate|\.gif\b", code):
        return "serial"
    return "replay"


def plan():
    mode = analyze()
    if mode == "serial":
        return [0]
    seconds = JOB["seconds"]
    found = re.search(r"\bDUR\s*=\s*([\d.]+)", sources())
    if JOB.get("auto") and mode == "seek" and found:
        seconds = float(found.group(1))
    # seek biasanya halaman berat (WebGL): bagian lebih kecil. replay ringan per frame.
    per_part = 90 if mode == "seek" else 240
    return list(range(min(MAX_PARTS, max(1, math.ceil(seconds * JOB["fps"] / per_part)))))


def capture(first, last, mode, out_file):
    """Render frame [first, last) ke out_file. last=None berarti sampai akhir (diukur dari halaman)."""
    from playwright.sync_api import sync_playwright
    w, h, fps = JOB["width"], JOB["height"], JOB["fps"]
    scale = min(w, h) / 360  # sama dengan layar virtual di HP
    with sync_playwright() as p:
        browser = p.chromium.launch(args=["--use-gl=angle", "--use-angle=swiftshader",
                                          "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        page = browser.new_page(viewport={"width": round(w / scale), "height": round(h / scale)},
                                device_scale_factor=scale)
        errors = []
        page.on("pageerror", lambda e: (errors.append(str(e)), print("JS:", e, flush=True)))
        page.on("console", lambda m: m.type == "error" and print("console:", m.text, flush=True))
        page.route(BASE + "/**", serve)
        page.add_init_script(CLOCK.replace("__EPOCH__", str(int(JOB.get("epoch") or 1_700_000_000_000))))
        entry = JOB["entry"]
        if mode == "seek":
            entry += ("&" if "?" in entry else "?") + "render=1"
        page.goto(BASE + "/" + entry, wait_until="load", timeout=300_000)
        page.evaluate("document.fonts.ready.then(()=>1)")
        slow = 1
        if page.evaluate("window.__wait === 1"):
            limit = time.time() + 300
            while True:
                title = page.title()
                if title.startswith("ERR:"):
                    sys.exit(title)
                if title.startswith("READY"):
                    number = title.partition(":")[2]
                    slow = int(number) if number.isdigit() else 1
                    break
                if time.time() > limit:
                    sys.exit("Halaman tidak pernah siap. " + " | ".join(errors[-3:]))
                page.evaluate("__step(16)")
                page.wait_for_timeout(10)
        else:
            page.evaluate("__anchor()")
        draw = None
        if mode == "seek":
            page.wait_for_function("window.ready !== false", timeout=300_000)
            draw = page.evaluate("typeof window.__seek==='function' ? '__seek' : "
                                 "typeof window.renderFrame==='function' && typeof window.DUR==='number' ? 'renderFrame' : null")
        seconds = JOB["seconds"]
        if JOB.get("auto") and draw == "renderFrame":
            seconds = page.evaluate("window.DUR")  # durasi persis milik halaman
        total = round(seconds * fps)
        if last is None:
            first, last = total * PART // PARTS, total * (PART + 1) // PARTS
        elif last < 0:  # sub-bagian untuk proses paralel: -(index+1), first = jumlah proses
            index, count = -last - 1, first
            a, b = total * PART // PARTS, total * (PART + 1) // PARTS
            first, last = a + (b - a) * index // count, a + (b - a) * (index + 1) // count
        if first >= last:
            browser.close()
            return
        fit = (f"scale={w}:{h}:force_original_aspect_ratio=decrease,pad={w}:{h}:(ow-iw)/2:(oh-ih)/2,setsar=1"
               if draw == "renderFrame" else f"scale={w}:{h}")
        enc = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", str(fps),
                                "-i", "-", "-vf", fit, *ENC, str(out_file)], stdin=subprocess.PIPE)
        if not draw:
            for _ in range(first):  # maju tanpa screenshot sampai awal bagian
                page.evaluate("ms => __step(ms)", 1000 * slow / fps)
        for i in range(first, last):
            url = None
            if draw:
                url = page.evaluate("""async ([name, t]) => {
                    for (const a of document.getAnimations()) { a.pause(); a.currentTime = t * 1000; }
                    const r = await window[name](t);
                    return typeof r === 'string' && r.startsWith('data:image/') ? r : null }""", [draw, i / fps])
            else:
                page.evaluate("ms => __step(ms)", 1000 * slow / fps)
            enc.stdin.write(base64.b64decode(url.split(",", 1)[1]) if url else page.screenshot(type="jpeg", quality=95))
            if (i - first) % fps == 0:
                print(f"frame {i}/{total} (bagian {PART + 1}/{PARTS})", flush=True)
        enc.stdin.close()
        if enc.wait():
            sys.exit("ffmpeg gagal")
        browser.close()


def concat(pieces, target, extra=()):
    listing = target.with_suffix(".txt")
    listing.write_text("".join(f"file '{p.resolve()}'\n" for p in pieces))
    ffmpeg("-f", "concat", "-safe", "0", "-i", listing, *extra, "-c:v", "copy", "-movflags", "+faststart", target)
    listing.unlink()


def add_audio(video):
    """audio.* / music.* / bgm.* di project ikut digabung, sama seperti di app."""
    found = sorted((p for p in (ROOT / "work").rglob("*") if p.is_file() and p.stem.lower() in ("audio", "music", "bgm")
                    and p.suffix.lower() in (".mp3", ".m4a", ".aac", ".wav", ".ogg", ".flac", ".opus")), key=lambda p: str(p))
    if not found:
        return
    def length(f):
        return float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(f)],
                                    check=True, capture_output=True, text=True).stdout)
    seconds = length(video)
    # fade out hanya kalau audio dipotong atau diulang
    fade = ["-af", f"afade=t=out:st={max(0, seconds - 1):.3f}:d=1"] if abs(length(found[0]) - seconds) > 0.5 else []
    mixed = video.with_name("with_audio.mp4")
    ffmpeg("-i", video, "-stream_loop", "-1", "-i", found[0], "-map", "0:v", "-map", "1:a", "-c:v", "copy", *fade,
           "-c:a", "aac", "-b:a", "192k", "-t", f"{seconds:.3f}", "-movflags", "+faststart", mixed)
    mixed.replace(video)


def web_job():
    mode = analyze()
    workers = 1 if mode == "serial" else max(1, int(os.environ.get("WORKERS") or min(4, os.cpu_count() or 1)))
    target = VIDEO if PARTS == 1 else HASIL / f"part_{PART:02d}.mp4"
    print(f"Mode {mode}, {workers} proses, bagian {PART + 1}/{PARTS}", flush=True)
    if workers == 1:
        capture(0, None, mode, target)
    else:
        ctx = multiprocessing.get_context("spawn")
        pieces = [HASIL / f"sub_{PART:02d}_{k}.mp4" for k in range(workers)]
        jobs = [ctx.Process(target=capture, args=(workers, -(k + 1), mode, f)) for k, f in enumerate(pieces)]
        for j in jobs:
            j.start()
        while any(j.is_alive() for j in jobs):
            if any(j.exitcode not in (None, 0) for j in jobs):
                for j in jobs:
                    j.terminate()
                break
            time.sleep(1)
        for j in jobs:
            j.join()
        if any(j.exitcode for j in jobs):
            sys.exit("Render gagal, lihat pesan di atas")
        made = [f for f in pieces if f.is_file()]
        if not made:
            return
        concat(made, target)
        for f in made:
            f.unlink()
    if PARTS == 1:
        add_audio(VIDEO)


def merge():
    pieces = sorted(HASIL.glob("part_*.mp4"))
    if not pieces:
        sys.exit("Tidak ada bagian video")
    concat(pieces, VIDEO)
    add_audio(VIDEO)


if __name__ == "__main__":
    command = sys.argv[1] if len(sys.argv) > 1 else "render"
    if command == "plan":
        print(json.dumps(plan(), separators=(",", ":")))
        sys.exit(0)
    if command == "merge":
        merge()
    else:
        python_job() if JOB["type"] == "python" else web_job()
    print("Selesai:", VIDEO if VIDEO.is_file() else HASIL)

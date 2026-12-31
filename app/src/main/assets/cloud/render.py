"""Dijalankan di GitHub Actions. Isi job: render.py, job.json, work/, assets/."""
import json, mimetypes, os, pathlib, runpy, subprocess, sys, time
from urllib.parse import unquote, urlsplit

ROOT = pathlib.Path(__file__).resolve().parent
JOB = json.loads((ROOT / "job.json").read_text())
HASIL = pathlib.Path(os.environ.get("HASIL", ROOT / "hasil")).resolve()
HASIL.mkdir(parents=True, exist_ok=True)
VIDEO = HASIL / "video.mp4"
BASE = "https://appassets.androidplatform.net"
ENC = ["-c:v", "libx264", "-crf", "18", "-pix_fmt", "yuv420p", "-movflags", "+faststart"]

# jam virtual: tiap frame dihitung pas, tidak patah walau server lambat
CLOCK = """(()=>{let now=0,id=0,raf=new Map();const timers=new Map(),first=new WeakMap(),D=Date,epoch=D.now();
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


def web_job():
    from playwright.sync_api import sync_playwright
    w, h, fps, seconds = JOB["width"], JOB["height"], JOB["fps"], JOB["seconds"]
    scale = min(w, h) / 360  # sama dengan layar virtual di HP
    with sync_playwright() as p:
        browser = p.chromium.launch(args=["--use-gl=angle", "--use-angle=swiftshader",
                                          "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        page = browser.new_page(viewport={"width": round(w / scale), "height": round(h / scale)},
                                device_scale_factor=scale)
        errors = []
        page.on("pageerror", lambda e: (errors.append(str(e)), print("JS:", e)))
        page.on("console", lambda m: m.type == "error" and print("console:", m.text))
        page.route(BASE + "/**", serve)
        page.add_init_script(CLOCK)
        page.goto(BASE + "/" + JOB["entry"], wait_until="load", timeout=300_000)
        page.evaluate("document.fonts.ready.then(()=>1)")
        slow = 1
        if page.evaluate("window.__wait === 1"):
            limit = time.time() + 300
            while True:
                title = page.title()
                if title.startswith("ERR:"):
                    sys.exit(title)
                if title.startswith("READY"):
                    part = title.partition(":")[2]
                    slow = int(part) if part.isdigit() else 1
                    break
                if time.time() > limit:
                    sys.exit("Halaman tidak pernah siap. " + " | ".join(errors[-3:]))
                page.evaluate("__step(16)")
                page.wait_for_timeout(10)
        else:
            page.evaluate("__anchor()")
        enc = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", str(fps),
                                "-i", "-", "-vf", f"scale={w}:{h}", *ENC, str(VIDEO)], stdin=subprocess.PIPE)
        total = seconds * fps
        for i in range(total):
            page.evaluate("ms => __step(ms)", 1000 * slow / fps)
            enc.stdin.write(page.screenshot(type="jpeg", quality=95))
            if i % fps == 0:
                print(f"frame {i}/{total}", flush=True)
        enc.stdin.close()
        if enc.wait():
            sys.exit("ffmpeg gagal")
        browser.close()


if __name__ == "__main__":
    python_job() if JOB["type"] == "python" else web_job()
    print("Selesai:", VIDEO)

import os, sys, glob, json, shutil, subprocess, zipfile, pathlib
src, W, H, FPS, SEC = sys.argv[1], *map(int, sys.argv[2:6])
job = pathlib.Path('job').resolve(); shutil.rmtree(job, ignore_errors=True); (job/'src').mkdir(parents=True)
out = str(job.parent/'video.mp4')
if os.path.exists(out): os.remove(out)
if src.endswith('.zip'): zipfile.ZipFile(src).extractall(job/'src')
else: shutil.copy(src, job/'src')
files = sorted((p for p in (job/'src').rglob('*') if p.is_file() and not {'node_modules','__MACOSX'} & set(p.parts)), key=lambda p: len(p.parts))
def first(test): return next((p for p in files if test(p)), None)
def text(p): return p.read_text(errors='ignore')
def run(cmd, cwd): print('>', ' '.join(map(str, cmd)), flush=True); subprocess.run(list(map(str, cmd)), cwd=cwd, check=True, env={**os.environ, 'OUT': out, 'FFMPEG': shutil.which('ffmpeg'), 'WIDTH': str(W), 'HEIGHT': str(H), 'FPS': str(FPS), 'SECONDS': str(SEC)})

pkg = first(lambda p: p.name == 'package.json' and '"remotion"' in text(p))
entry = first(lambda p: p.suffix in ('.ts','.tsx','.js','.jsx') and 'registerRoot(' in text(p))
html = first(lambda p: p.name == 'index.html') or first(lambda p: p.suffix == '.html')
blend = first(lambda p: p.suffix == '.blend')
manim = first(lambda p: p.suffix == '.py' and 'from manim' in text(p))
py = first(lambda p: p.name == 'main.py') or first(lambda p: p.suffix == '.py')
cpp = first(lambda p: p.name == 'main.cpp') or first(lambda p: p.suffix == '.cpp')

if entry or pkg:
    root = pkg.parent if pkg else entry.parent.parent
    if not (root/'package.json').exists():
        (root/'package.json').write_text(json.dumps({'dependencies': {k: '4.0.550' for k in ('remotion','@remotion/cli')} | {'react':'19.1.1','react-dom':'19.1.1'}}))
    run(['npm','install','--no-audit','--no-fund'], root)
    ids = subprocess.check_output(['npx','remotion','compositions','-q'], cwd=root, text=True).strip().splitlines()[-1].split()
    run(['npx','remotion','render', ids[0], out], root)
elif html and 'data-composition-id' in text(html):
    run(['npx','--yes','hyperframes@0.10.46','render','.','--output', out], html.parent)
elif html:
    from playwright.sync_api import sync_playwright
    clock = """(()=>{let n=0,q=[];const s=Date.now();performance.now=()=>n;Date.now=()=>s+n;requestAnimationFrame=f=>q.push(f);
    window.__seek=async t=>{n=t;const r=q;q=[];r.forEach(f=>f(t));document.getAnimations().forEach(a=>{a.pause();a.currentTime=t});if(window.renderFrame)await window.renderFrame(t/1000)}})()"""
    with sync_playwright() as p:
        b = p.chromium.launch(args=['--no-sandbox','--allow-file-access-from-files','--use-gl=angle','--enable-unsafe-swiftshader'])
        page = b.new_page(viewport={'width': W, 'height': H}); page.add_init_script(clock); page.goto(html.as_uri(), wait_until='networkidle')
        ff = subprocess.Popen(['ffmpeg','-loglevel','error','-y','-f','image2pipe','-framerate',str(FPS),'-i','-','-c:v','libx264','-pix_fmt','yuv420p',out], stdin=subprocess.PIPE)
        for i in range(FPS*SEC):
            page.evaluate('t=>__seek(t)', i*1000/FPS); ff.stdin.write(page.screenshot(type='jpeg', quality=95))
        ff.stdin.close(); assert ff.wait() == 0; b.close()
elif blend:
    if not shutil.which('blender'): run(['bash','-c','apt-get update -qq && apt-get install -y -qq blender >/dev/null'], job)
    run(['blender','-b', blend, '--python-expr', "import bpy;s=bpy.context.scene;s.render.engine='CYCLES';s.cycles.samples=32;s.render.image_settings.file_format='PNG'", '-o', job/'f_####', '-a'], blend.parent)
    run(['ffmpeg','-y','-framerate', FPS, '-pattern_type','glob','-i', job/'f_*.png','-vf','pad=ceil(iw/2)*2:ceil(ih/2)*2','-pix_fmt','yuv420p', out], job)
elif manim:
    run(['bash','-c','apt-get install -y -qq libcairo2-dev libpango1.0-dev >/dev/null && pip -q install manim'], job)
    run([sys.executable,'-m','manim','-qm','-a','--media_dir', job/'media', manim.name], manim.parent)
    vids = [p for p in (job/'media'/'videos').rglob('*.mp4') if 'partial_movie_files' not in p.parts]; shutil.copy(max(vids, key=os.path.getmtime), out)
elif py: run([sys.executable, py.name], py.parent)
elif cpp:
    run(['g++','-O2','-std=c++17', cpp.name,'-o', job/'app'], cpp.parent); run([job/'app'], cpp.parent)
else: sys.exit('Gak ada source yang dikenali.')
assert os.path.exists(out), 'Video tidak terbentuk'
print('SELESAI', out)


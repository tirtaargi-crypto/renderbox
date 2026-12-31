import express from 'express';
import multer from 'multer';
import extract from 'extract-zip';
import puppeteer from 'puppeteer-core';
import { spawn } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ffmpeg = process.env.FFMPEG_PATH || '/usr/bin/ffmpeg';
const CHROME = process.env.CHROME || '/usr/bin/chromium';
const BROWSER_FLAGS = [`--browser-executable=${CHROME}`, '--chrome-mode=chrome-for-testing'];
const ROOT = path.dirname(fileURLToPath(import.meta.url));
const JOBS = path.join(ROOT, 'jobs');
const PORT = Number(process.env.PORT) || 4321;
const jobs = new Map();
fs.mkdirSync(JOBS, { recursive: true });

const app = express();
// Hanya terima request dari komputer ini.
app.use((req, res, next) => {
  const okHost = [`localhost:${PORT}`, `127.0.0.1:${PORT}`].includes(req.headers.host);
  if (!okHost || (req.method === 'POST' && req.headers['x-renderbox'] !== '1')) return res.sendStatus(403);
  next();
});
app.use(express.static(path.join(ROOT, 'public')));

const upload = multer({ dest: JOBS, limits: { fileSize: 500 * 1024 * 1024 } });
let queue = Promise.resolve();

app.post('/render', upload.single('source'), (req, res) => {
  if (!req.file) return res.status(400).json({ error: 'File belum dipilih.' });
  const id = randomUUID();
  const int = (v, d, min, max) => Math.min(max, Math.max(min, parseInt(v) || d));
  const opts = {
    width: int(req.body.width, 1080, 16, 3840) & ~1,
    height: int(req.body.height, 1920, 16, 3840) & ~1,
    fps: int(req.body.fps, 30, 1, 60),
    seconds: int(req.body.seconds, 10, 1, 600),
    comp: /^[\w-]+$/.test(req.body.comp || '') ? req.body.comp : '',
  };
  const job = { status: 'antre', progress: 0, log: '', error: '' };
  jobs.set(id, job);
  queue = queue.then(() => run(id, job, req.file, opts)).catch((e) => {
    job.status = 'gagal';
    job.error = e.message;
  });
  res.json({ id });
});

app.get('/jobs/:id', (req, res) => {
  const job = jobs.get(req.params.id);
  job ? res.json(job) : res.sendStatus(404);
});
app.get('/video/:id', (req, res) => {
  if (jobs.get(req.params.id)?.status !== 'selesai') return res.sendStatus(404);
  res.sendFile(path.join(JOBS, req.params.id, 'out.mp4'));
});

function find(dir, name, depth = 0) {
  if (fs.existsSync(path.join(dir, name))) return dir;
  if (depth > 3) return null;
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (!e.isDirectory() || ['node_modules', '__MACOSX'].includes(e.name)) continue;
    const hit = find(path.join(dir, e.name), name, depth + 1);
    if (hit) return hit;
  }
  return null;
}

function sh(cmd, args, cwd, job, env) {
  return new Promise((resolve, reject) => {
    const p = spawn(cmd, args, { cwd, env, shell: process.platform === 'win32' && /^np[mx]$/.test(cmd) });
    let out = '';
    const read = (d) => {
      out += d;
      job.log = (job.log + d).slice(-4000);
      const m = [...String(d).matchAll(/Rendered (\d+)\/(\d+)/g)].pop();
      if (m) job.progress = Math.round((m[1] / m[2]) * 95);
      const hf = [...String(d).matchAll(/"pct":(\d+)/g)].pop();
      if (hf) job.progress = Number(hf[1]);
    };
    p.stdout.on('data', read);
    p.stderr.on('data', read);
    p.on('error', reject);
    p.on('close', (code) => (code === 0 ? resolve(out) : reject(new Error(`${cmd} berhenti (kode ${code}). Cek log.`))));
  });
}

async function run(id, job, file, opts) {
  const dir = path.join(JOBS, id);
  const src = path.join(dir, 'src');
  const out = path.join(dir, 'out.mp4');
  fs.mkdirSync(src, { recursive: true });
  job.status = 'membuka file';
  const single = { '.html': 'index.html', '.htm': 'index.html', '.py': 'main.py', '.cpp': 'main.cpp' }[path.extname(file.originalname).toLowerCase()];
  if (single) fs.renameSync(file.path, path.join(src, single));
  else {
    await extract(file.path, { dir: src });
    fs.rmSync(file.path);
  }

  const pkgDir = find(src, 'package.json');
  const pkg = pkgDir ? JSON.parse(fs.readFileSync(path.join(pkgDir, 'package.json'))) : {};
  if ({ ...pkg.dependencies, ...pkg.devDependencies }.remotion) {
    job.status = 'install dependensi';
    await sh('npm', ['install', '--no-audit', '--no-fund'], pkgDir, job);
    let comp = opts.comp;
    if (!comp) {
      job.status = 'mencari composition';
      const list = await sh('npx', ['remotion', 'compositions', '-q', ...BROWSER_FLAGS], pkgDir, job);
      comp = list.trim().split('\n').pop().trim().split(/\s+/)[0];
    }
    job.status = 'merender';
    await sh('npx', ['remotion', 'render', comp, path.relative(pkgDir, out), ...BROWSER_FLAGS], pkgDir, job);
  } else if (find(src, 'main.py') || find(src, 'main.cpp')) {
    job.status = 'merender';
    const env = { ...process.env, OUT: out, FFMPEG: ffmpeg, WIDTH: opts.width, HEIGHT: opts.height, FPS: opts.fps, SECONDS: opts.seconds };
    const py = find(src, 'main.py');
    if (py) await sh(process.platform === 'win32' ? 'python' : 'python3', ['main.py'], py, job, env);
    else {
      const cwd = find(src, 'main.cpp');
      const exe = path.join(dir, process.platform === 'win32' ? 'app.exe' : 'app');
      await sh('g++', ['-O2', '-std=c++17', 'main.cpp', '-o', path.relative(cwd, exe)], cwd, job, env);
      await sh(path.relative(cwd, exe), [], cwd, job, env);
    }
    if (!fs.existsSync(out)) throw new Error('Script selesai tapi tidak menulis video ke variabel OUT.');
  } else {
    const htmlDir = find(src, 'index.html');
    if (!htmlDir) throw new Error('Tidak ada project Remotion atau index.html di dalam file ini.');
    if (fs.readFileSync(path.join(htmlDir, 'index.html'), 'utf8').includes('data-composition-id')) {
      const env = { ...process.env };
      const key = Object.keys(env).find((k) => k.toLowerCase() === 'path') || 'PATH';
      env[key] = path.dirname(ffmpeg) + path.delimiter + env[key];
      job.status = 'merender HyperFrames';
      await sh('npx', ['--no-install', 'hyperframes', 'render', path.relative(ROOT, htmlDir), '--output', path.relative(ROOT, out)], ROOT, job, env);
    } else await renderHtml(path.join(htmlDir, 'index.html'), out, job, opts);
  }
  job.progress = 100;
  job.status = 'selesai';
}

// Jam palsu: tiap frame dimajukan manual, jadi hasilnya mulus di laptop lambat juga.
function fakeClock() {
  let now = 0, queue = [];
  const start = Date.now();
  performance.now = () => now;
  Date.now = () => start + now;
  window.requestAnimationFrame = (fn) => queue.push(fn);
  window.__seek = async (t) => {
    now = t;
    const run = queue; queue = [];
    run.forEach((fn) => fn(t));
    document.getAnimations().forEach((a) => { a.pause(); a.currentTime = t; });
    if (window.renderFrame) await window.renderFrame(t / 1000);
  };
}

async function renderHtml(index, out, job, { width, height, fps, seconds }) {
  job.status = 'merender';
  const browser = await puppeteer.launch({ executablePath: CHROME, args: ['--no-sandbox', '--allow-file-access-from-files', '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const enc = spawn(ffmpeg, ['-y', '-f', 'image2pipe', '-framerate', String(fps), '-i', '-',
    '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '18', '-pix_fmt', 'yuv420p', out], { stdio: ['pipe', 'ignore', 'ignore'] });
  const done = new Promise((ok, no) => {
    enc.on('error', no);
    enc.on('close', (c) => (c === 0 ? ok() : no(new Error('ffmpeg gagal.'))));
  });
  done.catch(() => {});
  enc.stdin.on('error', () => {});
  try {
    const page = await browser.newPage();
    await page.setViewport({ width, height });
    await page.evaluateOnNewDocument(fakeClock);
    await page.goto(new URL(`file://${index.replace(/\\/g, '/')}`).href, { waitUntil: 'networkidle0' });
    const total = fps * seconds;
    for (let i = 0; i < total; i++) {
      await page.evaluate((t) => window.__seek(t), (i / fps) * 1000);
      const frame = await page.screenshot({ type: 'jpeg', quality: 95 });
      if (!enc.stdin.write(frame)) await Promise.race([new Promise((r) => enc.stdin.once('drain', r)), done]);
      job.progress = Math.round((i / total) * 98);
    }
    enc.stdin.end();
    await done;
  } finally {
    enc.kill();
    await browser.close();
  }
}

app.listen(PORT, '127.0.0.1', () => console.log(`Renderbox jalan di http://localhost:${PORT}`));

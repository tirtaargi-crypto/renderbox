import React, {useEffect, useRef} from 'react';
import {createRoot} from 'react-dom/client';
import * as Remotion from 'remotion';
import {Player} from '@remotion/player';
import {transform} from 'sucrase';

const fail = (e) => { document.title = 'ERR:Remotion: ' + String((e && e.message) || e).slice(0, 250); };
window.addEventListener('error', (e) => fail(e.error || e.message));
// ukur waktu per frame; pilih perlambatan sekecil mungkin tanpa kehilangan frame
async function calibrate(draw, fps) {
  const d = []; let last = await new Promise(requestAnimationFrame);
  for (let i = 0; i < 33; i++) { draw(i / 33); const n = await new Promise(requestAnimationFrame); if (i > 2) d.push(n - last); last = n; }
  d.sort((a, b) => a - b);
  return Math.min(4, Math.max(1, Math.ceil(fps * d[Math.floor(d.length * 0.9)] * 0.95 / 1000)));
}

function App({component, cfg}) {
  const ref = useRef(null);
  useEffect(() => {
    let start, slow = 1;
    const loop = (n) => {
      start ??= n;
      ref.current?.seekTo(Math.min(cfg.durationInFrames - 1, Math.floor(((n - start) * cfg.fps) / 1000 / slow)));
      requestAnimationFrame(loop);
    };
    calibrate((u) => ref.current?.seekTo(Math.floor(u * (cfg.durationInFrames - 1))), cfg.fps).then((s) => {
      slow = s; ref.current?.seekTo(0); document.title = 'READY:' + s; requestAnimationFrame(loop);
    });
  }, []);
  return <Player ref={ref} component={component} durationInFrames={cfg.durationInFrames} fps={cfg.fps}
    compositionWidth={cfg.width} compositionHeight={cfg.height} style={{width: '100vw', height: '100vh'}}
    initiallyMuted acknowledgeRemotionLicense errorFallback={({error}) => { fail(error); return null; }} />;
}

(async () => {
  try {
    const src = await (await fetch('/work/comp.txt')).text();
    const js = transform(src, {transforms: ['typescript', 'jsx', 'imports'], production: true}).code;
    const mod = {exports: {}};
    const need = (n) => {
      if (n === 'react') return React;
      if (n === 'remotion') return Remotion;
      throw new Error('Import belum didukung: ' + n);
    };
    new Function('require', 'module', 'exports', 'React', js)(need, mod, mod.exports, React);
    if (!mod.exports.default) throw new Error('Butuh export default komponen');
    const cfg = {...(await (await fetch('/work/cfg.json')).json()), ...mod.exports.config};
    document.body.style.margin = 0;
    createRoot(document.getElementById('root')).render(<App component={mod.exports.default} cfg={cfg} />);
  } catch (e) { fail(e); }
})();

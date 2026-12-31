import React, {useEffect, useRef} from 'react';
import {createRoot} from 'react-dom/client';
import * as Remotion from 'remotion';
import {Player} from '@remotion/player';
import {transform} from 'sucrase';

const fail = (e) => { document.title = 'ERR:Remotion: ' + String((e && e.message) || e).slice(0, 250); };
window.addEventListener('error', (e) => fail(e.error || e.message));
const slow = +new URLSearchParams(location.search).get('slow') || 1;

function App({component, cfg}) {
  const ref = useRef(null);
  useEffect(() => {
    let start;
    const loop = (n) => {
      start ??= n;
      ref.current?.seekTo(Math.min(cfg.durationInFrames - 1, Math.floor(((n - start) * cfg.fps) / 1000 / slow)));
      requestAnimationFrame(loop);
    };
    requestAnimationFrame(() => requestAnimationFrame((n) => { document.title = 'READY'; loop(n); }));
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

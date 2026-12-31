import React from 'react';
import * as Remotion from 'remotion';
import {renderMediaOnWeb} from '@remotion/web-renderer';
import {transform} from 'sucrase';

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
    const component = mod.exports.default;
    if (!component) throw new Error('Butuh export default komponen');
    const cfg = {...await (await fetch('/work/cfg.json')).json(), ...mod.exports.config};
    const {getBlob} = await renderMediaOnWeb({
      composition: {id: 'main', component, ...cfg},
      inputProps: {},
      onProgress: (p) => Android.progress(p.encodedFrames + '/' + cfg.durationInFrames),
    });
    const blob = await getBlob();
    for (let i = 0; i < blob.size; i += 524288) {
      const url = await new Promise((ok) => {
        const r = new FileReader();
        r.onload = () => ok(r.result);
        r.readAsDataURL(blob.slice(i, i + 524288));
      });
      Android.chunk(url.split(',')[1]);
    }
    Android.done();
  } catch (e) {
    Android.fail(String(e.message || e));
  }
})();

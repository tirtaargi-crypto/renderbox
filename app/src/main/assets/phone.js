// Pengendali render mode HP. Dipasang setelah cloud/clock.js, sebelum kode halaman.
(()=>{
const reset='all:initial!important;display:block!important;';
let box,a,b;
// penanda 4x2 px di pojok: app tahu gambar yang diterima sudah frame yang benar (lalu pojoknya ditambal)
const mark=c=>{
 if(!box){box=document.createElement('rk-m');a=document.createElement('rk-b');b=document.createElement('rk-b');
  box.style.cssText=reset+'position:fixed!important;right:0!important;bottom:0!important;width:4px!important;height:2px!important;z-index:2147483647!important;pointer-events:none!important';
  box.append(a,b)}
 if(!box.isConnected)document.documentElement.appendChild(box);
 const paint=(e,on,x)=>{e.style.cssText=reset+'position:absolute!important;top:0!important;width:2px!important;height:2px!important;left:'+x+'px!important;background:'+(on?'#fff':'#000')+'!important'};
 paint(a,c&2,0);paint(b,c&1,2);
};
const fail=e=>{document.title='ERR:'+String(e&&e.message||e).slice(0,250)};
const after=(run,then)=>{try{const r=run();if(r&&typeof r.then==='function')r.then(then,fail);else then(r)}catch(e){fail(e)}};
window.__rk={
 // dipanggil berulang sampai halaman siap; '' berarti belum
 poll(seek){
  if(window.__wait===1){const t=document.title;
   if(t.startsWith('ERR:'))return t;
   if(t.startsWith('READY'))return seek&&window.ready===false?'':t;
   __step(16);return ''}
  if(document.fonts.status!=='loaded'||(seek&&window.ready===false))return '';
  __anchor();return 'OK'},
 info(seek){
  const dur=typeof window.DUR==='number'&&window.DUR>0?window.DUR:0;let mode='step';
  if(seek){if(typeof window.__seek==='function')mode='seek';else if(typeof window.renderFrame==='function'&&dur)mode='data'}
  const n=/^READY:(\d+)/.exec(document.title);
  return JSON.stringify({mode,dur,slow:n?+n[1]:1})},
 step(ms,c){__step(ms);mark(c)},
 seek(t,c){for(const x of document.getAnimations()){x.pause();x.currentTime=t*1000}
  after(()=>(window.__seek||window.renderFrame)(t),()=>mark(c))},
 data(i,t){after(()=>window.renderFrame(t),r=>RKBridge.frame(i,typeof r==='string'&&r.startsWith('data:image/')?r:''))}
};
})();

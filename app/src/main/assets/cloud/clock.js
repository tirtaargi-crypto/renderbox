// jam virtual, dipakai Cloud (render.py) dan mode HP: tiap frame dihitung pas
(()=>{let now=0,id=0,raf=new Map();const timers=new Map(),first=new WeakMap(),D=Date,epoch=__EPOCH__;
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
})()

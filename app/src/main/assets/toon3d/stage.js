'use strict';
/* Compositor: plate + 2D rigs + light, shadow, reflection, acting springs, auto framing, post.
   A film file defines FILM={lead, shots:[{dur, plate, light:'golden'|'sunset'|'night', reflect, focus:[x,y,z], zoom:[a,b], draw(u,d)}]} */
let T=0,FR=0,AMP=[],SHAKE=0,VIEW={Z:1,ox:0,oy:0},SUN=[.66,.42,.5],SUNC=[255,236,200],REFL=0,REC=false,FIT=null,SHOT=-1;
const FP=960*22/18,EZ=6,IMG={},MEM=new Map(),FITS=new Map();
const LIGHTS={golden:[[.66,.42,.5],[255,220,160]],sunset:[[-.72,.30,.55],[255,170,90]],night:[[.4,.7,.45],[140,175,255]]};
const mouth=()=>clamp((AMP[Math.min(AMP.length-1,FR+1)]||0)*1.4), blink=seed=>((T+seed*1.7)%3.3)<.1;
window.load=async names=>{for(const n of names){const i=new Image();i.src=n+'.jpg';await i.decode();IMG[n]=i;const t=new Image();t.src=n+'_t.png';try{await t.decode();IMG[n+'_t']=t;}catch(e){}}};
function plate(sh,u){ENV={fog:[180,150,140],near:14,far:120,sun:norm([.6,.7,.45]),sunC:[.6,.5,.4],amb:[.6,.55,.7]};
 [SUN,SUNC]=LIGHTS[sh.light||'golden'];REFL=sh.reflect||0;
 const t=sh.focus||[0,1.1,0],k=ease(u/sh.dur)*.94+u/sh.dur*.06,dz=Math.max(1,EZ-t[2]);let Z=lerp(sh.zoom[0],sh.zoom[1],k);
 const sx=W/2+t[0]*FP/dz,sy=H/2-(t[1]-1.6)*FP/dz;if(FIT&&!REC)Z=Math.max(1,Math.min(Z,W*.9/(FIT.R-FIT.L)));
 let bx=W/2-sx*Z,by=H/2-sy*Z;if(FIT&&!REC){bx=clamp(bx,W*.04-FIT.L*Z,W*.96-FIT.R*Z);by=Math.max(by,H*.07-FIT.top*Z);}
 const ox=clamp(bx,W-W*Z,0)+Math.sin(T*71)*SHAKE*14,oy=clamp(by,H-H*Z,0)+Math.cos(T*59)*SHAKE*11;
 CAM={pos:[0,1.6,EZ],f:[0,0,-1],r:[1,0,0],u:[0,1,0],F:FP*Z,cx:W/2*Z+ox,cy:H/2*Z+oy};VIEW={Z,ox,oy};
 const n=sh.plate;g.drawImage(IMG[n],ox,oy,W*Z,H*Z);
 if(Z>1.3&&IMG[n+'_t']){g.globalAlpha=clamp((Z-1.3)/.3);g.drawImage(IMG[n+'_t'],ox+270*Z,oy+480*Z,540*Z,960*Z);g.globalAlpha=1;}}
const rimC=mk(900,1300),rc=rimC.getContext('2d'),sm=mk(225,325),smc=sm.getContext('2d');
const NZ=mk(256,256);{const c=NZ.getContext('2d'),d=c.createImageData(256,256);for(let i=0;i<65536;i++){const v=128+(hash(i)-.5)*90;d.data.set([v,v,v,255],i*4);}c.putImageData(d,0,0);}
const NP=o.createPattern(NZ,'repeat');
function edge(col,dx,dy,a){rc.globalCompositeOperation='copy';rc.drawImage(off,0,0);rc.globalCompositeOperation='destination-out';rc.drawImage(off,dx,dy);rc.globalCompositeOperation='source-in';rc.fillStyle=col;rc.fillRect(0,0,900,1300);
 o.globalCompositeOperation='source-atop';o.globalAlpha=a;o.drawImage(rimC,0,0);o.globalAlpha=1;}
/* rig billboard: sun shadow, contact AO, grain, key/fill shading, subsurface warmth, Fresnel rim, floor reflection */
function actor(s,x,z,p={},y=0){const foot=P([x,y,z]);if(!foot||REC)return;const d=foot[2],k=s.h*CAM.F/d/1000*1.02,fy=p.floor??0;
 if(p.lite){Q.push({d,fn:()=>{disc(x,fy,z,.3*s.h/1.6,'rgba(25,8,40,.34)');g.save();g.translate(foot[0],foot[1]);g.scale(k*(p.flip?-1:1),k);drawBody(g,s,p);g.restore();}});return;}
 Q.push({d,fn:()=>{const paint=c=>{c.setTransform(1,0,0,1,0,0);c.globalCompositeOperation='source-over';c.clearRect(0,0,900,1300);c.setTransform(1,0,0,1,450,1200);drawBody(c,s,p);c.setTransform(1,0,0,1,0,0);};
  paint(o);const sx=k*(p.flip?-1:1)*(1+(p.squash||0)*.25),sy=k*(1-(p.squash||0)*.15);
  smc.globalCompositeOperation='copy';smc.drawImage(off,0,0,225,325);smc.globalCompositeOperation='source-in';smc.fillStyle='rgb(28,10,48)';smc.fillRect(0,0,225,325);
  const f0=P([x,fy,z]),len=s.h/SUN[1]*.8,tip=P([x-SUN[0]*len,fy,z-SUN[2]*len]);
  if(f0&&tip){g.save();g.globalAlpha=.42;g.transform(sx,0,(f0[0]-tip[0])/1000,(f0[1]-tip[1])/1000,f0[0],f0[1]);g.drawImage(sm,-450,-1200,900,1300);g.restore();}
  disc(x,fy,z,.3*s.h/1.6,'rgba(25,8,40,.22)');disc(x,fy,z,.17*s.h/1.6,'rgba(20,5,30,.34)');
  o.globalAlpha=.3;o.globalCompositeOperation='soft-light';o.fillStyle=NP;o.fillRect(0,0,900,1300);o.globalAlpha=1;
  paint(rc);o.globalCompositeOperation='destination-in';o.drawImage(rimC,0,0);
  const L=SUN[0]>0?1:-1;o.globalCompositeOperation='source-atop';const gr=o.createLinearGradient(450-L*230,0,450+L*230,0);gr.addColorStop(0,'rgba(45,25,110,.38)');gr.addColorStop(.55,'rgba(80,45,130,0)');gr.addColorStop(1,rgb(SUNC,.14));o.fillStyle=gr;o.fillRect(0,0,900,1300);
  edge('rgb(255,95,75)',22*L,0,.16);edge(rgb(SUNC),-8*L,7,.6);if(p.rim)edge(rgb(p.rim[0]),-26*(p.rim[2]||1),8,p.rim[1]);
  if(REFL&&f0){g.save();g.globalAlpha=REFL;g.translate(f0[0],f0[1]+(f0[1]-foot[1]));g.scale(sx,-sy);g.drawImage(off,-450,-1200);g.restore();}
  g.save();g.translate(foot[0],foot[1]);g.rotate(p.roll||0);g.scale(sx,sy);g.drawImage(off,-450,-1200);g.restore();}});}
/* acting layer: breathing, weight shift, spring-damped pose changes, blink on expression change, auto-framing record */
function spring(m,k,target,stiff=210,damp=21){if(m[k]===undefined)m[k]=[target,0];const v=m[k];for(let i=0;i<3;i++){v[1]+=((target-v[0])*stiff-v[1]*damp)/90;v[0]+=v[1]/90;}return v[0];}
function act(id,s,x,z,p={},y=0){if(REC){const dz=Math.max(1,EZ-z),b=W/2+x*FP/dz,w=.34*s.h*FP/dz,top=H/2-(s.h+.08-1.6+y)*FP/dz,seen=b*VIEW.Z+VIEW.ox;
  if(seen>-.12*W&&seen<1.12*W){FIT.L=Math.min(FIT.L,b-w);FIT.R=Math.max(FIT.R,b+w);FIT.top=Math.min(FIT.top,top);}return;}
 const seed=s.h*7+x,br=Math.sin(T*2.2+seed)*7,sw=Math.sin(T*1.3+seed*2),lh=p.lh||[-190+sw*9,-430+br],rh=p.rh||[190+sw*9,-430+br];
 let m=MEM.get(id);if(!m||m.shot!==SHOT){m={shot:SHOT};MEM.set(id,m);}
 p={...p,t:T,lh:[spring(m,'a',lh[0]),spring(m,'b',lh[1])],rh:[spring(m,'c',rh[0]),spring(m,'d',rh[1])]};
 for(const key of['sit','lean','squash','tilt','stance'])p[key]=spring(m,key,(p[key]||0)+(key==='tilt'?sw*.022:key==='squash'?br*.0012:0),170,19);
 p.mouth=spring(m,'mo',p.mouth||0,900,48);if(p.blink===undefined)p.blink=blink(s.h);
 if(m.expr&&p.expr!==m.expr)m.pop=T;m.expr=p.expr;if(m.pop&&T-m.pop<.09&&p.expr!=='shock')p.blink=true;
 actor(s,x,z,p,y);}
const small=mk(270,480),sg=small.getContext('2d'),prev=mk(W,H),pc=prev.getContext('2d'),last=mk(W,H),lc=last.getContext('2d');
const vig=mk(W,H);{const v=vig.getContext('2d'),gr=v.createRadialGradient(W/2,H*.47,H*.28,W/2,H*.5,H*.66);gr.addColorStop(0,'rgba(30,5,60,0)');gr.addColorStop(1,'rgba(30,5,60,.42)');v.fillStyle=gr;v.fillRect(0,0,W,H);}
let CUTAT=0;
window.frame=function(f){FR=f;T=f/30+(FILM.lead||0);let a=0,i=0;while(i<FILM.shots.length-1&&T>=a+FILM.shots[i].dur)a+=FILM.shots[i++].dur;const sh=FILM.shots[i],u=clamp(T-a,0,sh.dur);
 if(i!==SHOT){pc.drawImage(last,0,0);CUTAT=f;SHOT=i;}
 if(!FITS.has(i)){const F={L:1e9,R:-1e9,top:1e9},t0=T;FIT=F;REC=true;for(let k=0;k<9;k++){const uu=sh.dur*(k+.5)/9;T=a+uu;Q=[];plate(sh,uu);sh.draw(uu,sh.dur);}Q=[];REC=false;T=t0;FITS.set(i,F.R>F.L?F:null);}
 FIT=FITS.get(i);g.setTransform(1,0,0,1,0,0);g.globalAlpha=1;g.globalCompositeOperation='source-over';Q=[];plate(sh,u);sh.draw(u,sh.dur);flush();
 sg.globalCompositeOperation='copy';sg.filter='brightness(.72) contrast(2.6) blur(5px)';sg.drawImage(cv,0,0,270,480);sg.filter='none';
 g.save();g.globalCompositeOperation='lighter';g.globalAlpha=.22;g.drawImage(small,0,0,W,H);g.restore();g.drawImage(vig,0,0);
 lc.drawImage(cv,0,0);const age=f-CUTAT;if(!sh.hardCut&&CUTAT>0&&age<7){g.save();g.globalAlpha=1-ease((age+1)/8);g.drawImage(prev,0,0);g.restore();}
 return cv.toDataURL('image/jpeg',.93);};

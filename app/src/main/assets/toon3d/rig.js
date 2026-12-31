'use strict';
const W=1080,H=1920,TAU=Math.PI*2;
const cv=document.getElementById('c'),g=cv.getContext('2d');
const mk=(w,h)=>{const c=document.createElement('canvas');c.width=w;c.height=h;return c;};
const clamp=(v,a=0,b=1)=>v<a?a:v>b?b:v, lerp=(a,b,t)=>a+(b-a)*t;
const ease=t=>{t=clamp(t);return t*t*t*(t*(t*6-15)+10);};
const seg=(t,a,b)=>ease((t-a)/(b-a));
const back=t=>{t=clamp(t);const c=1.7;return 1+(c+1)*Math.pow(t-1,3)+c*Math.pow(t-1,2);};
const hash=n=>{const s=Math.sin(n*127.1+311.7)*43758.5453;return s-Math.floor(s);};
const noise=x=>{const i=Math.floor(x),f=x-i,u=f*f*(3-2*f);return lerp(hash(i),hash(i+1),u);};
const rgb=(c,a=1)=>`rgba(${c[0]|0},${c[1]|0},${c[2]|0},${a})`;
const mix=(a,b,t)=>[lerp(a[0],b[0],t),lerp(a[1],b[1],t),lerp(a[2],b[2],t)];

/* ---------- camera + 3D ---------- */
let CAM,ENV;
const sub=(a,b)=>[a[0]-b[0],a[1]-b[1],a[2]-b[2]],dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
const norm=a=>{const l=Math.hypot(...a)||1;return [a[0]/l,a[1]/l,a[2]/l];};
function setCam(pos,tgt,fov){const f=norm(sub(tgt,pos)),r=norm(cross(f,[0,1,0])),u=cross(r,f);
 CAM={pos,f,r,u,F:(H/2)/Math.tan(fov*Math.PI/360)};}
const toCam=p=>{const d=sub(p,CAM.pos);return [dot(d,CAM.r),dot(d,CAM.u),dot(d,CAM.f)];};
const scr=c=>[CAM.cx+c[0]*CAM.F/c[2],CAM.cy-c[1]*CAM.F/c[2],c[2]];
const P=p=>{const c=toCam(p);return c[2]<.15?null:scr(c);};
function clip(cs){const o=[],N=.15;for(let i=0;i<cs.length;i++){const a=cs[i],b=cs[(i+1)%cs.length];
 if(a[2]>=N)o.push(a);if((a[2]>=N)!==(b[2]>=N)){const t=(N-a[2])/(b[2]-a[2]);o.push([lerp(a[0],b[0],t),lerp(a[1],b[1],t),N]);}}return o;}
function lit(col,n,d,emis){if(emis)return mix(col,ENV.fog,clamp(d/ENV.far)*.4);
 const k=Math.max(0,dot(n,ENV.sun));let c=[0,1,2].map(i=>col[i]*(ENV.amb[i]+ENV.sunC[i]*k));
 return mix(c,ENV.fog,clamp((d-ENV.near)/(ENV.far-ENV.near)));}
function fillPoly(pts,style,stroke){const cs=clip(pts.map(toCam));if(cs.length<3)return;
 g.beginPath();cs.forEach((c,i)=>{const s=scr(c);i?g.lineTo(s[0],s[1]):g.moveTo(s[0],s[1]);});g.closePath();
 g.fillStyle=style;g.fill();g.strokeStyle=stroke||style;g.lineWidth=stroke?2:1;g.stroke();}
let Q=[];
function quad(pts,col,emis,a=1,bias=0){const n=norm(cross(sub(pts[1],pts[0]),sub(pts[3]||pts[2],pts[0])));
 const c=pts.reduce((s,p)=>[s[0]+p[0]/pts.length,s[1]+p[1]/pts.length,s[2]+p[2]/pts.length],[0,0,0]);
 let nn=n;if(dot(n,sub(CAM.pos,c))<0)nn=[-n[0],-n[1],-n[2]];
 const d=toCam(c)[2];Q.push({d:d+bias,fn:()=>fillPoly(pts,rgb(lit(col,nn,d,emis),a))});}
function box(x,y,z,w,h,d,col,o={}){const x0=x-w/2,x1=x+w/2,z0=z-d/2,z1=z+d/2,y1=y+h,C=CAM.pos;
 const faces=[];if(C[2]>z1)faces.push([[x0,y,z1],[x1,y,z1],[x1,y1,z1],[x0,y1,z1]]);
 if(C[2]<z0)faces.push([[x1,y,z0],[x0,y,z0],[x0,y1,z0],[x1,y1,z0]]);
 if(C[0]>x1)faces.push([[x1,y,z1],[x1,y,z0],[x1,y1,z0],[x1,y1,z1]]);
 if(C[0]<x0)faces.push([[x0,y,z0],[x0,y,z1],[x0,y1,z1],[x0,y1,z0]]);
 if(C[1]>y1)faces.push([[x0,y1,z1],[x1,y1,z1],[x1,y1,z0],[x0,y1,z0]]);
 const dc=toCam([x,y+Math.min(h/2,3),z])[2]+(o.bias||0);
 Q.push({d:dc,fn:()=>{for(const f of faces){const n=norm(cross(sub(f[1],f[0]),sub(f[3],f[0])));
   const c=[(f[0][0]+f[2][0])/2,(f[0][1]+f[2][1])/2,(f[0][2]+f[2][2])/2],dd=toCam(c)[2];
   fillPoly(f,rgb(lit(col,n,dd,o.emis)));
   if(o.win&&Math.abs(n[1])<.5&&dd<o.winFar){const rows=Math.min(16,Math.floor(h/o.win)),cols=Math.max(2,Math.floor((Math.abs(n[0])>.5?d:w)/1.6));
    const at=(u,v)=>[lerp(f[0][0],f[1][0],u),lerp(f[0][1],f[3][1],v),lerp(f[0][2],f[1][2],u)];
    for(let r=0;r<rows;r++)for(let k=0;k<cols;k++){const u=(k+.18)/cols,u2=(k+.82)/cols,v=(r+.25)/rows,v2=(r+.8)/rows,hh=hash(x*7+z*3+r*13+k);
     fillPoly([at(u,v),at(u2,v),at(u2,v2),at(u,v2)],rgb(lit(hh>.82?[255,214,150]:mix([70,110,150],[190,220,235],r/rows*.7+hh*.2),n,dd,hh>.82)));}}}}});}
function flush(){Q.sort((a,b)=>b.d-a.d);for(const q of Q)q.fn();Q=[];}
function disc(x,y,z,r,style,stroke,lw){const pts=[];for(let i=0;i<28;i++){const a=i/28*TAU;pts.push([x+Math.cos(a)*r,y,z+Math.sin(a)*r]);}
 const cs=clip(pts.map(toCam));if(cs.length<3)return;g.beginPath();cs.forEach((c,i)=>{const s=scr(c);i?g.lineTo(s[0],s[1]):g.moveTo(s[0],s[1]);});g.closePath();
 if(style){g.fillStyle=style;g.fill();}if(stroke){g.strokeStyle=stroke;g.lineWidth=lw||4;g.stroke();}}
function glow(x,y,r,col,a=1){if(r<=0||a<=0)return;const gr=g.createRadialGradient(x,y,0,x,y,r);gr.addColorStop(0,rgb(col,a));gr.addColorStop(.35,rgb(col,a*.4));gr.addColorStop(1,rgb(col,0));
 g.save();g.globalCompositeOperation='lighter';g.fillStyle=gr;g.fillRect(x-r,y-r,r*2,r*2);g.restore();}
function glow3(p,r,col,a){const s=P(p);if(s)glow(s[0],s[1],r*CAM.F/s[2],col,a);}
function sky(top,bot){const hz=clamp(H/2+CAM.F*(CAM.f[1]/Math.hypot(CAM.f[0],CAM.f[2])),-H,2*H);
 const gr=g.createLinearGradient(0,hz-1300,0,hz+100);gr.addColorStop(0,rgb(top));gr.addColorStop(1,rgb(bot));g.fillStyle=gr;g.fillRect(0,0,W,H);return hz;}
function ground(col,cell,line,size=60){const hz=sky(ENV.skyT,ENV.fog);
 const gr=g.createLinearGradient(0,hz,0,H);gr.addColorStop(0,rgb(ENV.fog));gr.addColorStop(.18,rgb(mix(ENV.fog,col,.75)));gr.addColorStop(1,rgb(col.map(v=>v*.85)));
 g.fillStyle=gr;g.fillRect(0,Math.max(0,hz),W,H);
 const cx=Math.round(CAM.pos[0]/cell)*cell,cz=Math.round(CAM.pos[2]/cell)*cell,N=Math.ceil(size/cell/2);
 for(let i=-N;i<N;i++)for(let j=-N;j<N;j++){const x=cx+i*cell,z=cz+j*cell,d=toCam([x,0,z])[2];if(d<-cell||d>34)continue;
  const h=hash(x*3.1+z*7.7),c=col.map(v=>v*(.93+h*.14));
  fillPoly([[x,0,z],[x+cell,0,z],[x+cell,0,z+cell],[x,0,z+cell]],rgb(lit(c,[0,1,0],Math.max(1,d),false)),rgb(lit(line,[0,1,0],Math.max(1,d),false)));}}

const INK='#1d1218';
const HAIRS=['#3a2418','#b0752f','#14121a','#8c3b2a','#d5a94e','#5a4a86'],STY=['zig','slick','spike','bun','bob','curl'],
 COATS=[[196,92,70],[78,128,92],[118,96,160],[210,160,60],[62,120,170],[170,70,110]];
function person(i,o={}){return Object.assign({uni:['blazer','sailor','vest','track','hood','blazer','vest'][i%7],acc:[['glasses'],['phones'],['cap'],['pin','earring'],['scarf'],[],['glasses','pin']][(i*3+2)%7],
 hair:HAIRS[(i*5+1)%6],style:STY[(i*7+2)%6],coat:COATS[(i*11+3)%6],trim:'#f4e9d0',pants:'#2b2a3a',shoe:'#3a2c30',h:1.5+hash(i*3)*.3},o);}
const off=mk(900,1300),o=off.getContext('2d');
function path(c,pts){c.beginPath();pts.forEach((p,i)=>i?c.lineTo(p[0],p[1]):c.moveTo(p[0],p[1]));}
function limb(c,a,m,b,w){c.strokeStyle=INK;c.lineWidth=w;c.lineCap='round';c.beginPath();c.moveTo(...a);c.quadraticCurveTo(...m,...b);c.stroke();}
function ell(c,x,y,rx,ry,fill,lw=12,rot=0){c.beginPath();c.ellipse(x,y,rx,ry,rot,0,TAU);if(fill){c.fillStyle=fill;c.fill();}if(lw){c.strokeStyle=INK;c.lineWidth=lw;c.stroke();}}
/* pose: lh,rh hand targets (local, feet at 0, height 1000), walk, sit, expr, mouth, look, blink, tilt, turn, burn, rim, eyesGlow */
function drawBody(c,s,p){
 const bob=p.walk!=null?-Math.abs(Math.sin(p.walk*Math.PI))*16:0,sq=p.squash||0,sit=p.sit||0;
 const hipY=p.chair?-285:-440+sit*190+bob,neckY=hipY-270*(1-sq*.5),lean=p.lean||0;
 const nx=lean*90,headY=neckY-135+sq*30;
 if(s.cape){const w=Math.sin((p.t||0)*3.1)*(p.wind||.3)*60;c.fillStyle='#2a2735';c.strokeStyle=INK;c.lineWidth=14;c.beginPath();c.moveTo(nx-90,neckY+20);c.quadraticCurveTo(-190-w,-300,-175-w*1.6,-60);c.quadraticCurveTo(0,-110+w,175-w*.6,-60);c.quadraticCurveTo(190-w*.4,-300,nx+90,neckY+20);c.closePath();c.fill();c.stroke();}
 for(const sd of [-1,1]){const ph=p.walk!=null?Math.sin(p.walk*Math.PI+(sd>0?Math.PI:0)):0;
  const hip=[sd*48,hipY-10],foot=sit?[sd*120,-8]:[sd*(62+(p.stance||0))+ph*75,-14-Math.max(0,Math.cos(p.walk*Math.PI+(sd>0?Math.PI:0))||0)*(p.walk!=null?42:0)];
  if(p.chair){const hy=-285;const kn=[sd*105,hy+60],ft=[sd*100,-14];limb(c,[sd*50,hy],[sd*85,hy+20],kn,34);limb(c,kn,[sd*108,-130],ft,29);ell(c,ft[0]+sd*20,-10,48,22,s.shoe,11);continue;}
  const knee=sit?[sd*170,hipY+30]:[(hip[0]+foot[0])/2+sd*(10+sq*90),(hip[1]+foot[1])/2];
  limb(c,hip,knee,foot,27);ell(c,foot[0]+sd*24,foot[1]+2,48,22,s.shoe,11);}
 // torso
 const co=s.coat,gr=c.createLinearGradient(nx-130,0,130,0);
 gr.addColorStop(0,rgb(co.map(v=>Math.min(255,v*1.35+20))));gr.addColorStop(.55,rgb(co));gr.addColorStop(1,rgb([co[0]*.55,co[1]*.45,co[2]*.75]));
 c.fillStyle=gr;c.strokeStyle=INK;c.lineWidth=16;c.beginPath();c.moveTo(nx-78,neckY);
 c.bezierCurveTo(nx-150,neckY+30,-150,hipY+20,-85,hipY+32);c.quadraticCurveTo(0,hipY+52,85,hipY+32);
 c.bezierCurveTo(150,hipY+20,nx+150,neckY+30,nx+78,neckY);c.closePath();c.fill();c.stroke();
 const tx=(p.turn||0)*55;c.save();c.clip();
 c.strokeStyle=s.trim;c.lineWidth=10;path(c,[[nx+tx,neckY],[tx,hipY+50]]);c.stroke();
 c.fillStyle=s.pants;c.fillRect(-160,hipY-8,320,34);c.fillStyle=s.trim;c.fillRect(tx-22,hipY-10,44,38);
 if(s.uni==='hood'){c.strokeStyle=s.trim;c.lineWidth=8;for(const d of[-1,1]){path(c,[[nx+tx+d*32,neckY+25],[tx+d*40,neckY+120]]);c.stroke();}
  c.strokeStyle='#7a4b2b';c.lineWidth=26;path(c,[[nx-110,neckY],[110,hipY]]);c.stroke();}
 if(s.cape||s.bag){ell(c,tx+62,neckY+95,26,26,s.trim,8);ell(c,tx+72,neckY+88,21,21,'#2a2030',0);}
 if(s.bolt){c.fillStyle=s.trim;path(c,[[tx+78,neckY+45],[tx+35,neckY+125],[tx+62,neckY+125],[tx+40,neckY+190],[tx+100,neckY+100],[tx+70,neckY+100],[tx+95,neckY+45]]);c.fill();}
 c.fillStyle='rgba(255,255,255,.38)';c.beginPath();c.ellipse(nx-80,neckY+105,15,75,.18,0,TAU);c.fill();
 if(p.burn){c.fillStyle='rgba(20,8,8,.85)';path(c,[[20,hipY+60],[45,hipY-15],[65,hipY+5],[90,hipY-45],[100,hipY-5],[140,hipY-30],[140,hipY+60]]);c.fill();c.strokeStyle='#ff8a2a';c.lineWidth=5;c.stroke();}
 outfit(c,s,neckY,hipY,nx,tx);
 c.restore();
 // head
 c.save();c.translate(nx,headY);c.rotate(p.tilt||0);const L=(p.look||[0,0])[0]*26,T=(p.look||[0,0])[1]*16;
 backHair(c,s);headBase(c);frontHair(c,s,L*.3);
 c.fillStyle='rgba(255,255,255,.55)';c.beginPath();c.ellipse(-92,-100,34,11,-.6,0,TAU);c.fill();
 // face
 const e=p.expr||'calm',fx=L,fy=T+8;c.strokeStyle=INK;c.lineCap='round';
 const bro={calm:[0,0],happy:[-8,0],sad:[-6,-16],angry:[6,18],shock:[-24,0],nervous:[-10,-14],smug:[0,10],det:[4,13],close:[-4,-8]}[e];
 for(const d of[-1,1]){const bx=fx+d*58,by=fy-48+bro[0]-(s.brow?3:0)+(e==='smug'&&d>0?-20:0);c.lineWidth=s.brow?24:19;path(c,[[bx-d*30,by+bro[1]*.6],[bx+d*30,by-bro[1]*.5]]);c.stroke();}
 for(const d of[-1,1]){const ex=fx+d*58,ey=fy-4;c.lineWidth=13;
  if(e==='happy'){c.beginPath();c.arc(ex,ey+12,25,Math.PI*1.12,Math.PI*1.88);c.stroke();}
  else if(e==='close'||p.blink){c.beginPath();c.arc(ex,ey-14,26,Math.PI*.22,Math.PI*.78);c.stroke();}
  else if(e==='shock'){ell(c,ex,ey,23,27,'#fff',10);ell(c,ex,ey,8,9,INK,0);}
  else{const n=e==='smug'||e==='angry'||e==='det';ell(c,ex,ey,17,n?15:24,p.eyesGlow?'#38d9ff':INK,0);ell(c,ex+6,ey-(n?5:9),6,7,'#fff',0);ell(c,ex-6,ey+(n?5:9),3,3,'#fff',0);
   if(n){c.lineWidth=11;path(c,[[ex-25,ey-15-(e==='smug'?0:d*6)],[ex+25,ey-15+(e==='smug'?0:d*6)]]);c.stroke();}
   if(e==='sad'){c.fillStyle='rgba(130,200,255,.85)';c.beginPath();c.ellipse(ex,ey+25,19,7,0,0,TAU);c.fill();}
   if(p.eyesGlow){c.save();c.globalAlpha=.35;ell(c,ex,ey,34,34,'#7fe9ff',0);c.restore();}}}
 c.fillStyle='rgba(240,130,130,.3)';for(const d of[-1,1]){c.beginPath();c.ellipse(fx+d*96,fy+34,24,13,0,0,TAU);c.fill();}
 const m=p.mouth||0,my=fy+52;
 if(m>.08||e==='shock'){const mh=e==='shock'?36:10+m*48,mw=e==='shock'?30:44;c.fillStyle='#3a1c24';c.beginPath();if(e==='shock')c.ellipse(fx,my+12,mw,mh,0,0,TAU);else{c.moveTo(fx-mw,my);c.lineTo(fx+mw,my);c.bezierCurveTo(fx+mw,my+mh*1.35,fx-mw,my+mh*1.35,fx-mw,my);}c.fill();c.lineWidth=9;c.stroke();ell(c,fx,my+(e==='shock'?32:mh*.72),mw*.45,mh*.22,'#e0767c',0);if(e==='angry'||e==='det'){c.fillStyle='#fff';c.fillRect(fx-mw+6,my+3,mw*2-12,13);}}
 else{c.lineWidth=11;c.beginPath();
  if(e==='happy'){c.fillStyle='#3a1c24';c.moveTo(fx-48,my-2);c.lineTo(fx+48,my-2);c.bezierCurveTo(fx+44,my+56,fx-44,my+56,fx-48,my-2);c.fill();c.stroke();ell(c,fx,my+30,22,9,'#e0767c',0);}
  else{if(e==='sad')c.arc(fx,my+36,30,Math.PI*1.25,Math.PI*1.75);else if(e==='angry'){c.moveTo(fx-34,my+16);c.lineTo(fx+34,my+8);}else if(e==='nervous'){c.moveTo(fx-40,my+12);for(let i=1;i<=6;i++)c.lineTo(fx-40+i*13.3,my+12+(i%2?-9:7));}
   else if(e==='smug'){c.moveTo(fx-32,my+14);c.quadraticCurveTo(fx+10,my+24,fx+40,my-4);}else if(e==='det'){c.moveTo(fx-28,my+10);c.lineTo(fx+28,my+10);}else c.arc(fx,my-14,32,Math.PI*.25,Math.PI*.75);c.stroke();}}
 if(e==='nervous'){c.fillStyle='#9fdcf5';c.beginPath();c.moveTo(128,-42);c.quadraticCurveTo(152,0,128,8);c.quadraticCurveTo(104,0,128,-42);c.fill();c.lineWidth=5;c.stroke();}
 accessories(c,s,L,T);
 c.restore();
 // arms
 for(const d of[-1,1]){const sh=[nx+d*92,neckY+52],hand=(d<0?p.lh:p.rh)||[d*190,hipY-10];
  const h=[hand[0],hand[1]+bob],mx=(sh[0]+h[0])/2+d*62,my2=(sh[1]+h[1])/2+22;
  limb(c,sh,[mx,my2],h,29);sleeve(c,s,sh,[mx,my2],h);if(p.open){const a=Math.atan2(h[1]-my2,h[0]-mx);for(let q=-2;q<=1;q++){const an=a+q*.48+.24;limb(c,h,[h[0]+Math.cos(an)*30,h[1]+Math.sin(an)*30],[h[0]+Math.cos(an)*55,h[1]+Math.sin(an)*55],19);c.strokeStyle='#fbf3ee';c.lineWidth=7;c.beginPath();c.moveTo(h[0],h[1]);c.lineTo(h[0]+Math.cos(an)*53,h[1]+Math.sin(an)*53);c.stroke();}}
  ell(c,h[0],h[1],33,31,'#fbf3ee',12);if(!p.open){c.lineWidth=6;c.strokeStyle=INK;c.beginPath();c.arc(h[0],h[1]-2,15,.2,2.4);c.stroke();}}
}
const shd=(col,k)=>{const n=parseInt(col.slice(1),16);return `rgb(${Math.min(255,(n>>16)*k)|0},${Math.min(255,((n>>8)&255)*k)|0},${Math.min(255,(n&255)*k)|0})`;};
function shape(c,fill,d,lw=8){const p=new Path2D(d);c.fillStyle=fill;c.fill(p);if(lw){c.strokeStyle=INK;c.lineWidth=lw;c.lineJoin='round';c.stroke(p);}}
function headBase(c){const hg=c.createRadialGradient(-50,-55,15,-5,-5,215);hg.addColorStop(0,'#ffffff');hg.addColorStop(.55,'#fbf1ea');hg.addColorStop(.85,'#e3d3de');hg.addColorStop(1,'#b7a4c9');
 ell(c,-158,12,24,32,'#eaded9',11);ell(c,158,12,24,32,'#cdbdd0',11);ell(c,0,0,165,150,hg,17);}
function backHair(c,s){const col=s.hair;if(s.style==='bun')ell(c,0,-176,62,52,col,13);
 if(s.style==='bob')shape(c,shd(col,.8),'M-168,-40 C-215,70 -185,150 -120,150 L-95,100 L95,100 L120,150 C185,150 215,70 168,-40 Z',14);
 if(s.style==='curl')for(let i=0;i<9;i++){const a=Math.PI*(1.0+i/8);ell(c,Math.cos(a)*158,Math.sin(a)*132,40,40,col,11);}}
/* one smooth hair shell with even locks: tidy silhouette, soft shading, shine band */
const HAIR={zig:'M-172,8 C-196,-112 -108,-188 6,-186 C120,-186 198,-108 172,8 C158,-14 150,-36 140,-54 C112,-52 86,-66 72,-86 C54,-64 22,-60 -6,-78 C-30,-58 -66,-60 -90,-82 C-102,-60 -126,-46 -146,-48 C-156,-30 -162,-12 -172,8 Z',
 slick:'M-170,6 C-200,-130 -90,-196 30,-190 C130,-184 196,-100 170,6 C160,-30 148,-56 122,-74 C70,-108 -10,-84 -62,-112 C-78,-76 -124,-62 -148,-50 C-158,-34 -166,-14 -170,6 Z',
 spike:'M-172,6 C-190,-70 -170,-112 -150,-132 L-188,-160 L-118,-164 L-112,-214 L-58,-176 L-22,-232 L18,-184 L70,-226 L88,-172 L150,-192 L138,-140 L188,-132 C190,-90 188,-44 172,6 C156,-28 146,-50 130,-66 L96,-52 L74,-90 L36,-60 L8,-96 L-30,-62 L-56,-92 L-92,-58 L-116,-80 C-144,-58 -162,-30 -172,6 Z',
 bun:'M-170,0 C-190,-108 -100,-180 0,-180 C100,-180 190,-108 170,0 C150,-66 80,-104 4,-112 C-80,-106 -148,-70 -170,0 Z',
 bob:'M-176,60 C-204,-100 -112,-188 2,-188 C118,-188 204,-100 176,60 C158,40 150,-10 142,-52 C80,-50 20,-72 -14,-104 C-42,-70 -96,-50 -140,-50 C-150,-10 -156,40 -176,60 Z',
 curl:'M-170,0 C-196,-110 -104,-188 0,-186 C104,-188 196,-110 170,0 C162,-34 146,-44 130,-48 C124,-74 98,-80 78,-70 C66,-96 34,-98 12,-80 C-6,-100 -42,-98 -56,-74 C-82,-88 -112,-72 -114,-50 C-142,-52 -164,-32 -170,0 Z'};
function frontHair(c,s,L){c.save();c.translate(L,0);const p=new Path2D(HAIR[s.style]),gr=c.createLinearGradient(-130,-190,110,-20);gr.addColorStop(0,shd(s.hair,1.5));gr.addColorStop(.45,s.hair);gr.addColorStop(1,shd(s.hair,.6));
 c.save();c.translate(-4,13);c.fillStyle='rgba(70,35,90,.22)';c.fill(p);c.restore();c.fillStyle=gr;c.fill(p);
 c.save();c.clip(p);c.lineCap='round';
 /* combed strands: all flow from one parting, evenly spaced and thin */
 for(let i=0;i<=16;i++){const q=i/16,ex=-188+q*376,ey=-52+Math.pow(Math.abs(q-.5)*2,2)*62;
  c.strokeStyle='rgba(35,14,10,.2)';c.lineWidth=3.5;c.beginPath();c.moveTo(34,-192);c.quadraticCurveTo(34+(ex-34)*.72,-188+Math.abs(q-.5)*20,ex,ey);c.stroke();
  c.strokeStyle='rgba(255,232,196,.13)';c.lineWidth=2.5;c.beginPath();c.moveTo(38,-192);c.quadraticCurveTo(38+(ex-28)*.72,-184+Math.abs(q-.5)*20,ex+9,ey);c.stroke();}
 const sg=c.createLinearGradient(0,-178,0,-104);sg.addColorStop(0,'rgba(255,255,255,0)');sg.addColorStop(.5,'rgba(255,248,230,.34)');sg.addColorStop(1,'rgba(255,255,255,0)');
 c.strokeStyle=sg;c.lineWidth=20;c.beginPath();c.ellipse(-8,-20,128,126,0,Math.PI*1.16,Math.PI*1.72);c.stroke();c.restore();
 c.strokeStyle=INK;c.lineWidth=12;c.lineJoin='round';c.stroke(p);c.restore();}
function outfit(c,s,n,h,nx,tx){const u=s.uni,T_=s.trim,dark=rgb(s.coat.map(v=>v*.5)),x=nx+tx*.5,m=(n+h)/2;
 const V_=(w,d,fill)=>shape(c,fill,`M${x-w},${n-6} L${x},${n+d} L${x+w},${n-6} Z`,8);
 if(u==='blazer'){V_(52,135,'#f6f1ea');shape(c,dark,`M${x-72},${n} L${x-10},${n+140} L${x-52},${n+96} L${x-34},${n+78} Z`);shape(c,dark,`M${x+72},${n} L${x+10},${n+140} L${x+52},${n+96} L${x+34},${n+78} Z`);
  shape(c,T_,`M${x-13},${n+18} L${x+13},${n+18} L${x+8},${n+44} L${x+20},${n+128} L${x},${n+152} L${x-20},${n+128} L${x-8},${n+44} Z`,7);for(let i=0;i<2;i++)ell(c,x+18,n+168+i*42,9,9,T_,5);}
 else if(u==='sailor'){shape(c,'#f4efe6',`M${x-86},${n-4} L${x-96},${n+66} L${x},${n+132} L${x+96},${n+66} L${x+86},${n-4} L${x},${n+92} Z`);shape(c,'#d8434f',`M${x},${n+100} L${x-44},${n+150} L${x-10},${n+140} L${x},${n+186} L${x+10},${n+140} L${x+44},${n+150} Z`,7);}
 else if(u==='vest'){V_(56,108,'#f6f1ea');shape(c,dark,`M${x-92},${n+10} L${x-56},${n} L${x},${n+122} L${x+56},${n} L${x+92},${n+10} L${x+104},${h+4} L${x-104},${h+4} Z`,8);for(let i=0;i<3;i++)ell(c,x,n+140+i*32,7,7,T_,4);}
 else if(u==='track'){shape(c,dark,`M${x-44},${n-14} L${x+44},${n-14} L${x+34},${n+34} L${x-34},${n+34} Z`);c.strokeStyle='#f4efe6';c.lineWidth=13;for(const d of[-1,1]){c.beginPath();c.moveTo(x+d*70,n+14);c.quadraticCurveTo(x+d*124,m,x+d*96,h);c.stroke();}ell(c,x,n+62,9,17,T_,5);}
 else if(u==='general'){shape(c,dark,`M${x-70},${n-16} L${x},${n+52} L${x+70},${n-16} L${x+58},${n+40} L${x},${n+86} L${x-58},${n+40} Z`);for(const d of[-1,1]){shape(c,T_,`M${x+d*52},${n+4} L${x+d*128},${n+38} L${x+d*120},${n+72} L${x+d*56},${n+34} Z`,7);for(let i=0;i<3;i++)ell(c,x+d*38,n+120+i*44,10,10,T_,5);}}
 else if(u==='fighter'){shape(c,'#10162c',`M${x-96},${n} L${x-52},${n-8} L${x+100},${h} L${x+48},${h+6} Z`);shape(c,T_,`M${x-132},${n+44} C${x-124},${n-6} ${x-70},${n-18} ${x-46},${n+4} L${x-68},${n+62} Z`);for(const y of[n+116,h-34]){c.strokeStyle=T_;c.lineWidth=8;c.beginPath();c.moveTo(x-134,y);c.quadraticCurveTo(x,y+24,x+134,y);c.stroke();}}
 else if(u==='hood'){shape(c,dark,`M${x-64},${h-78} L${x+64},${h-78} L${x+88},${h-18} L${x-88},${h-18} Z`,7);}
 /* cylinder shading, cloth folds, head shadow */
 const cy=c.createLinearGradient(nx-150,0,nx+150,0);cy.addColorStop(0,'rgba(20,5,45,.42)');cy.addColorStop(.22,'rgba(255,255,255,.14)');cy.addColorStop(.45,'rgba(255,255,255,0)');cy.addColorStop(1,'rgba(20,5,45,.5)');c.fillStyle=cy;c.fillRect(-190,n-40,380,h-n+110);
 c.fillStyle='rgba(30,8,50,.34)';c.beginPath();c.ellipse(nx,n-4,112,46,0,0,TAU);c.fill();c.strokeStyle='rgba(20,5,40,.3)';c.lineWidth=7;c.lineCap='round';
 for(const [a,b,d,e] of[[-108,-70,-56,-36],[110,-64,62,-30],[-92,-118,-58,-92]]){c.beginPath();c.moveTo(a,h+b);c.quadraticCurveTo((a+d)/2,h+e+20,d,h+e);c.stroke();}}
function sleeve(c,s,sh,m,h){const q=t=>[0,1].map(i=>(1-t)*(1-t)*sh[i]+2*t*(1-t)*m[i]+t*t*h[i]),col=rgb(s.coat);
 const line=(a,b,w,st)=>{c.strokeStyle=st;c.lineWidth=w;c.lineCap='round';c.beginPath();for(let i=0;i<=8;i++){const p=q(a+(b-a)*i/8);i?c.lineTo(p[0],p[1]):c.moveTo(p[0],p[1]);}c.stroke();};
 line(0,.6,58,INK);line(0,.6,40,col);line(.03,.55,11,'rgba(255,255,255,.22)');line(.54,.62,50,INK);line(.55,.61,34,s.trim);
 if(s.acc&&s.acc.includes('watch')&&h[0]<sh[0]){line(.8,.86,46,INK);line(.81,.85,30,'#ffd45c');}
 if(s.acc&&s.acc.includes('glove')){line(.72,.9,52,INK);line(.73,.89,34,'#22283f');}}
function accessories(c,s,L,T){const a=s.acc||[];
 if(a.includes('band')){shape(c,'#ffd738','M-166,-66 C-80,-104 80,-104 166,-66 L162,-42 C80,-76 -80,-76 -162,-42 Z',8);}
 if(a.includes('cap')){shape(c,rgb(s.coat.map(v=>v*.75)),'M-164,-70 C-160,-226 160,-226 164,-70 C70,-108 -70,-108 -164,-70 Z',13);shape(c,rgb(s.coat),`M-112,-92 C-20,-122 120,-112 206,-58 C110,-72 0,-72 -112,-92 Z`,11);ell(c,0,-188,15,11,s.trim,6);}
 if(a.includes('glasses')){c.strokeStyle='#3b2d4a';c.lineWidth=9;for(const d of[-1,1]){c.fillStyle='rgba(170,220,255,.18)';c.beginPath();c.roundRect(L+d*58-44,T-32,88,66,22);c.fill();c.stroke();c.save();c.strokeStyle='rgba(255,255,255,.75)';c.lineWidth=7;c.beginPath();c.moveTo(L+d*58-24,T+16);c.lineTo(L+d*58+2,T-18);c.stroke();c.restore();}path(c,[[L-14,T-6],[L+14,T-6]]);c.stroke();}
 if(a.includes('earring')){c.strokeStyle='#ffd45c';c.lineWidth=9;c.beginPath();c.arc(-160,56,17,0,TAU);c.stroke();}
 const can=(x,y)=>{ell(c,x,y,32,48,'#2b2a3c',11);ell(c,x,y,15,28,s.trim,0);};
 if(a.includes('phones')){c.strokeStyle=INK;c.lineWidth=34;c.beginPath();c.arc(0,-6,180,Math.PI*1.08,Math.PI*1.92);c.stroke();c.strokeStyle='#4a4866';c.lineWidth=18;c.stroke();can(-168,6);can(168,6);}
 if(a.includes('neckphones')){c.strokeStyle=INK;c.lineWidth=30;c.beginPath();c.arc(0,92,112,Math.PI*.12,Math.PI*.88);c.stroke();c.strokeStyle='#e8603c';c.lineWidth=15;c.stroke();can(-106,122);can(106,122);}
 if(a.includes('scarf')){shape(c,'#d8434f','M-112,110 C-50,152 50,152 112,110 L122,150 C60,200 -60,200 -122,150 Z',12);shape(c,'#b8323f','M52,170 L98,166 L112,268 L66,274 Z',11);}
 if(a.includes('medal')||a.includes('pin')){const y=a.includes('medal')?225:215;ell(c,-58,y,22,22,'#ffd45c',7);ell(c,-58,y,9,9,'#fff3c4',0);}}

'use strict';
/* VFX library: screen or world space. Deterministic in T so chunked renders match. */
const tmp=mk(W,H),tg=tmp.getContext('2d');
function bolt(a,b,seed,w=14,prog=1,br=true,col=[120,200,255]){if(!a||!b||prog<=0)return;const n=14,pts=[[a[0],a[1]]],len=Math.hypot(b[0]-a[0],b[1]-a[1]),nx=-(b[1]-a[1])/(len||1),ny=(b[0]-a[0])/(len||1);
 for(let i=1;i<=n;i++){const t=i/n*Math.min(1,prog),j=i===n&&prog>=1?0:(hash(seed+i*7.3)-.5)*len*.13;pts.push([lerp(a[0],b[0],t)+nx*j,lerp(a[1],b[1],t)+ny*j]);}
 g.save();g.globalCompositeOperation='lighter';g.lineCap='round';g.lineJoin='round';
 for(const [lw,al,c] of[[w*4,.14,col],[w*1.8,.4,col],[w*.7,1,[235,250,255]]]){g.strokeStyle=rgb(c,al);g.lineWidth=lw;path(g,pts);g.stroke();}g.restore();
 if(br)for(let k=0;k<4;k++){const p=pts[2+k*3];if(!p)continue;bolt(p,[p[0]+(hash(seed+k)-.5)*len*.35,p[1]+(hash(seed+k+4)-.5)*len*.3],seed+k*31+5,w*.35,1,false,col);}}
function arcs(p,r,n,t,w=6){const s=P(p);if(!s)return;const R0=r*CAM.F/s[2],k=Math.floor(t*14);glow(s[0],s[1],R0*1.8,[90,170,255],.55);
 for(let i=0;i<n;i++){const a=hash(k+i*5)*TAU,l=R0*(.5+hash(k*2+i));bolt(s,[s[0]+Math.cos(a)*l,s[1]+Math.sin(a)*l],k*9+i,w,1,false);}}
function fire(p,size,t,seed=0){glow3([p[0],p[1]+size*.5,p[2]],size*2,[255,130,40],.55);const s0=P(p);if(!s0)return;const u=size*CAM.F/s0[2];g.save();g.globalCompositeOperation='lighter';
 for(let i=0;i<34;i++){const l=(t*1.6+hash(i+seed))%1,x=s0[0]+Math.sin(l*7+i+t*3)*u*.28*l+(hash(i*3+seed)-.5)*u*.7*(1-l),y=s0[1]-l*u*1.7,r=u*.27*(1-l)+2;
  g.fillStyle=l<.3?'rgba(255,230,130,.55)':l<.65?'rgba(255,128,35,.45)':'rgba(200,45,40,.3)';g.beginPath();g.ellipse(x,y,r*.75,r*1.25,0,0,TAU);g.fill();}g.restore();}
function smoke(p,size,u,n=22,col=[110,96,128],a=.5){const s=P(p);if(!s||u<0)return;const R0=size*CAM.F/s[2],fade=a*clamp(1-u/6);if(fade<=0)return;
 for(let i=0;i<n;i++){const an=hash(i)*TAU,d=R0*(1-Math.exp(-u*2.5))*(.4+hash(i+7)),x=s[0]+Math.cos(an)*d+Math.sin(u*1.3+i)*R0*.1,y=s[1]+Math.sin(an)*d*.45-u*R0*.12*hash(i+3),r=R0*(.2+hash(i+2)*.22)*(.6+u*.22);
  const gr=g.createRadialGradient(x,y,0,x,y,r);gr.addColorStop(0,rgb(col,fade));gr.addColorStop(1,rgb(col,0));g.fillStyle=gr;g.fillRect(x-r,y-r,2*r,2*r);}}
function debris(p,u,n,power,seed=1,col='#5d4c66'){if(u<0||u>2.5)return;for(let i=0;i<n;i++){const a=hash(seed+i)*TAU,v=(.3+hash(seed+i*3))*power,vy=2+hash(seed+i*5)*power;
 let y=p[1]+vy*u-4.9*u*u;if(y<0)y=Math.abs(y)*Math.exp(-u*5)*.2;const s=P([p[0]+Math.cos(a)*v*Math.min(u,1.1),y,p[2]+Math.sin(a)*v*Math.min(u,1.1)]);if(!s)continue;
 const r=(.03+hash(i)*.06)*CAM.F/s[2];g.save();g.translate(s[0],s[1]);g.rotate(u*8*(hash(i)-.5)+i);g.fillStyle=col;g.fillRect(-r,-r*.6,r*2,r*1.2);g.restore();}}
function sparks(p,u,n,power,col=[255,220,120]){if(u<0||u>1.2)return;g.save();g.globalCompositeOperation='lighter';g.lineCap='round';
 for(let i=0;i<n;i++){const a=hash(i)*TAU,b=hash(i+4)*2-.6,v=(.4+hash(i+8))*power,at=q=>P([p[0]+Math.cos(a)*v*q,p[1]+b*v*q-3*q*q,p[2]+Math.sin(a)*v*q]);const s=at(u),s0=at(Math.max(0,u-.06));
  if(s&&s0){g.strokeStyle=rgb(col,clamp(1-u));g.lineWidth=5;path(g,[s0,s]);g.stroke();}}g.restore();}
function motes(p,rad,t,n,col,a=1){g.save();g.globalCompositeOperation='lighter';for(let i=0;i<n;i++){const h=hash(i),an=h*TAU+t*(1+h)+noise(t*.7+i)*3,r=rad*(.3+hash(i+2))*(1+.25*Math.sin(t*2+i));
 const s=P([p[0]+Math.cos(an)*r,p[1]+Math.sin(an*1.3+i)*r*.8,p[2]+Math.sin(an)*r]);if(s){const q=(.012+hash(i+5)*.025)*CAM.F/s[2];g.fillStyle=rgb(col,a*(.5+.5*Math.sin(t*5+i)));g.beginPath();g.arc(s[0],s[1],q,0,TAU);g.fill();}}g.restore();}
function ribbons(p,r,t,col,n=3,a=.8){g.save();g.globalCompositeOperation='lighter';g.lineCap='round';for(let k=0;k<n;k++){const pts=[];for(let i=0;i<30;i++){const q=i/29,an=t*3+k*TAU/n+q*4;const s=P([p[0]+Math.cos(an)*r*(1-q*.3),p[1]+q*1.6-.8,p[2]+Math.sin(an)*r*(1-q*.3)]);if(s)pts.push(s);}
 if(pts.length>2){g.strokeStyle=rgb(col,a*.35);g.lineWidth=20;path(g,pts);g.stroke();g.strokeStyle=rgb([240,255,255],a*.8);g.lineWidth=4;g.stroke();}}g.restore();}
function shock(x,y,z,u,max,col='rgba(255,245,230,'){if(u<0||u>1)return;const r=max*(1-Math.pow(1-u,3));disc(x,y,z,r,null,col+(1-u)*.9+')',22*(1-u)+2);disc(x,y,z,r*.75,null,col+(1-u)*.4+')',10);
 for(let i=0;i<20;i++){const a=i/20*TAU,s=P([x+Math.cos(a)*r,y+.1,z+Math.sin(a)*r]);if(s){g.fillStyle=`rgba(176,150,160,${.4*(1-u)})`;g.beginPath();g.arc(s[0],s[1],(.12+u*.3)*CAM.F/s[2],0,TAU);g.fill();}}}
function warp(x,y,r,amt,t,chroma){if(r<5||amt<=0)return;tg.clearRect(0,0,W,H);tg.drawImage(cv,0,0);
 for(let i=7;i>=1;i--){const q=i/7,z=1+amt*Math.sin(q*9-t*12)*(1-q*.6);g.save();g.beginPath();g.arc(x,y,r*q,0,TAU);g.clip();g.translate(x,y);g.rotate(amt*Math.sin(t*5+i)*.5);g.scale(z,z);g.translate(-x,-y);g.drawImage(tmp,0,0);g.restore();}
 if(chroma){g.save();g.globalCompositeOperation='lighter';[[1,[255,60,120]],[1.05,[60,255,230]],[1.1,[120,120,255]]].forEach(q=>{g.strokeStyle=rgb(q[1],amt*3);g.lineWidth=9;g.beginPath();g.ellipse(x,y,r*q[0],r*q[0]*.98,0,0,TAU);g.stroke();});g.restore();}}
function shield(x,y,z,R0,build,pulse,hit){const c=P([x,y,z]);if(!c||build<=0)return;const r=R0*CAM.F/c[2];warp(c[0],c[1],r*1.05,.025*build,T,false);
 g.save();g.globalCompositeOperation='lighter';const gr=g.createRadialGradient(c[0],c[1],r*.3,c[0],c[1],r);gr.addColorStop(0,'rgba(60,255,220,.02)');gr.addColorStop(1,`rgba(110,255,225,${.3*build})`);g.fillStyle=gr;g.beginPath();g.arc(c[0],c[1],r,0,TAU);g.fill();
 const h=r/5.2;let n=0;for(let i=-6;i<=6;i++)for(let j=-6;j<=6;j++){const px=i*h*1.5,py=(j+(i&1)*.5)*h*1.732,d=Math.hypot(px,py);if(d>r-h*.5)continue;n++;if(hash(n*3.7)>build*1.05)continue;
  const w=.3+.35*Math.max(0,Math.sin(d/h*1.4-T*5))+pulse+(hit?Math.exp(-Math.pow((d-hit*r*2.5)/(h),2)):0);
  g.beginPath();for(let k=0;k<6;k++){const a=k*TAU/6;const X=c[0]+px+Math.cos(a)*h*.92,Y=c[1]+py+Math.sin(a)*h*.92;k?g.lineTo(X,Y):g.moveTo(X,Y);}g.closePath();g.strokeStyle=`rgba(150,255,230,${clamp(w)*build})`;g.lineWidth=4;g.stroke();}
 g.strokeStyle=`rgba(255,238,170,${build})`;g.lineWidth=9;g.beginPath();g.arc(c[0],c[1],r,0,TAU);g.stroke();g.restore();}
function star(x,y,r,a,col){g.save();g.globalCompositeOperation='lighter';g.fillStyle=rgb(col,a);g.beginPath();for(let i=0;i<8;i++){const an=i*Math.PI/4+T,q=i%2?r*.25:r;g.lineTo(x+Math.cos(an)*q,y+Math.sin(an)*q);}g.fill();g.restore();glow(x,y,r*2.5,col,a*.7);}

package com.renderkode

val TEMPLATES = mapOf(
  "Mograph" to """<style>body{margin:0;height:100vh;display:grid;place-items:center;background:#101418;font:700 48px sans-serif;color:#fff}
h1{animation:in 1.2s cubic-bezier(.2,.8,.2,1) both}@keyframes in{from{opacity:0;transform:translateY(80px) scale(.8)}}</style><h1>Judul lu</h1>""",
  "3D" to """const r = new THREE.WebGLRenderer({antialias:true}); r.setSize(innerWidth, innerHeight); r.setPixelRatio(devicePixelRatio);
document.body.appendChild(r.domElement);
const s = new THREE.Scene(), c = new THREE.PerspectiveCamera(50, innerWidth/innerHeight); c.position.z = 6;
const m = new THREE.Mesh(new THREE.TorusKnotGeometry(1.2, .4, 160, 24), new THREE.MeshNormalMaterial()); s.add(m);
r.setAnimationLoop(t => { m.rotation.set(t*.0005, t*.0008, 0); r.render(s, c); });""",
  "Remotion" to """import {useCurrentFrame, AbsoluteFill} from 'remotion';
export default () => {
  const f = useCurrentFrame();
  return <AbsoluteFill style={{background:'#101418', color:'white', fontSize:90, justifyContent:'center', alignItems:'center'}}>Frame {f}</AbsoluteFill>;
};""",
  "C++" to """void draw(uint32_t* px, int w, int h, float t) {
  for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
    int v = 128 + 127 * sinf(x * 0.02f + y * 0.01f + t * 3);
    px[y * w + x] = 0xFF000000 | (v << 8) | (255 - v);
  }
}""",
  "Python" to """import os
from PIL import Image, ImageDraw
for i in range(90):
    img = Image.new("RGB", (720, 1280), "#101418")
    ImageDraw.Draw(img).ellipse([i*7, 590, i*7+100, 690], fill="#ff4d4f")
    img.save(os.path.join(os.environ["OUT"], f"{i:04}.png"))
""")

package com.renderkode

/** Shader GLSL dijalankan; bahasa lain ditampilkan sebagai video kode yang diketik. */
object Extra {
  private val SHOW = setOf("java", "kt", "go", "rs", "php", "rb", "sh", "swift", "sql", "cs", "lua", "dart", "json", "yml", "yaml", "md", "txt", "xml")
  private val HINT = Regex("(?m)^\\s*(package |fun main|public (static |final )?class |func |fn main|<\\?php|SELECT |#!/|using System|def \\w+\\((?!.*ctx))")

  private fun markup(code: String) = code.trimStart().let { it.startsWith("<") && !it.startsWith("<?php") }

  fun isShader(code: String, ext: String) = ext == "glsl" || ext == "frag" ||
    (ext == "" && !markup(code) && "getContext" !in code && "THREE" !in code && ("void mainImage" in code || "gl_FragColor" in code))

  fun isShowOnly(code: String, ext: String) = ext in SHOW ||
    (ext == "" && !markup(code) && "def draw(" !in code && "void draw(" !in code && HINT.containsMatchIn(code))

  val SHADER = """
<style>body{margin:0;background:#000}canvas{width:100vw;height:100vh}</style><canvas id="c"></canvas>
<script>window.__wait=1;
(async()=>{try{
 let s=await (await fetch('source.txt')).text();
 if(s.includes('void mainImage'))s='precision highp float;uniform float iTime;uniform vec3 iResolution;\n'+s+'\nvoid main(){mainImage(gl_FragColor,gl_FragCoord.xy);}';
 const c=document.getElementById('c');c.width=innerWidth*devicePixelRatio;c.height=innerHeight*devicePixelRatio;
 const g=c.getContext('webgl'),p=g.createProgram();
 for(const [t,src] of [[g.VERTEX_SHADER,'attribute vec2 a;void main(){gl_Position=vec4(a,0,1);}'],[g.FRAGMENT_SHADER,s]]){
  const h=g.createShader(t);g.shaderSource(h,src);g.compileShader(h);
  if(!g.getShaderParameter(h,g.COMPILE_STATUS))throw new Error(g.getShaderInfoLog(h));g.attachShader(p,h);}
 g.linkProgram(p);g.useProgram(p);g.bindBuffer(g.ARRAY_BUFFER,g.createBuffer());
 g.bufferData(g.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),g.STATIC_DRAW);g.enableVertexAttribArray(0);g.vertexAttribPointer(0,2,g.FLOAT,false,0,0);
 const u=n=>g.getUniformLocation(p,n);let start;
 const draw=t=>{g.uniform1f(u('iTime'),t);g.uniform1f(u('u_time'),t);
  g.uniform3f(u('iResolution'),c.width,c.height,1);g.uniform2f(u('u_resolution'),c.width,c.height);g.drawArrays(g.TRIANGLES,0,3)};
 window.__seek=draw;
 function loop(n){start??=n;draw((n-start)/1000);requestAnimationFrame(loop)}
 document.title='READY';requestAnimationFrame(loop);
}catch(e){document.title='ERR:'+String(e.message).slice(0,300)}})();
</script>"""

  val TYPING = """
<style>body{margin:0;background:#0d0d12;color:#e8edf2}pre{margin:0;padding:6vw;height:100vh;box-sizing:border-box;overflow:hidden;white-space:pre-wrap;word-break:break-all;font:3.6vmin/1.5 monospace}</style><pre id="p"></pre>
<script>window.__wait=1;
(async()=>{const s=await (await fetch('source.txt')).text(),d=+new URLSearchParams(location.search).get('d')||10;let start;
 const draw=ms=>{p.textContent=s.slice(0,Math.ceil(s.length*Math.min(1,ms/(d*800))))+'▌';p.scrollTop=p.scrollHeight};
 window.__seek=t=>draw(t*1000);
 function loop(n){start??=n;draw(n-start);requestAnimationFrame(loop)}
 document.title='READY';requestAnimationFrame(loop)})();
</script>"""
}

import * as THREE from 'three';
import {GLTFLoader} from 'three/examples/jsm/loaders/GLTFLoader.js';
import {RoomEnvironment} from 'three/examples/jsm/environments/RoomEnvironment.js';
window.playGLB=(b64,W,H)=>{
  window.createImageBitmap=undefined;
  const r=new THREE.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});r.setSize(W,H);r.toneMapping=THREE.ACESFilmicToneMapping;document.body.append(r.domElement);
  const scene=new THREE.Scene();scene.background=new THREE.Color(0x20242e);
  scene.environment=new THREE.PMREMGenerator(r).fromScene(new RoomEnvironment(),.04).texture;
  const ready=new GLTFLoader().parseAsync(Uint8Array.from(atob(b64),c=>c.charCodeAt(0)).buffer,'').then(g=>{
    scene.add(g.scene);const mixer=new THREE.AnimationMixer(g.scene);g.animations.forEach(a=>mixer.clipAction(a).play());
    const box=new THREE.Box3().setFromObject(g.scene),mid=box.getCenter(new THREE.Vector3()),rad=box.getSize(new THREE.Vector3()).length()/2||1;
    const own=g.cameras[0],cam=own||new THREE.PerspectiveCamera(35,W/H,rad/100,rad*100);
    if(cam.isPerspectiveCamera){cam.aspect=W/H;cam.updateProjectionMatrix()}
    const dist=rad/Math.sin(THREE.MathUtils.degToRad(35)/2)/Math.min(1,W/H);
    return t=>{mixer.setTime(t);if(!own){const a=t*.6+.6;cam.near=dist/100;cam.far=dist*10;cam.updateProjectionMatrix();cam.position.set(mid.x+Math.sin(a)*dist,mid.y+dist*.25,mid.z+Math.cos(a)*dist);cam.lookAt(mid)}r.render(scene,cam)};
  });
  window.renderFrame=async t=>(await ready)(t);
};

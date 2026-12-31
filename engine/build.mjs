import {build} from 'esbuild';import fs from 'node:fs';
const pack=async f=>(await build({entryPoints:[f],bundle:true,minify:true,format:'iife',write:false,define:{'process.env.NODE_ENV':'"production"'}})).outputFiles[0].text.replaceAll('</script','<\\/script').replaceAll('<!--','<\\!--');
const three=await pack('three-engine.js'),engine=await pack('remotion-engine.js');
fs.writeFileSync('renderbox.html',fs.readFileSync('index.html','utf8').replace('__THREE__',()=>three).replace('__ENGINE__',()=>engine));

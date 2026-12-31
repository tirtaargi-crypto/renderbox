const A=person(1,{uni:'hood',acc:['neckphones','watch'],h:1.65}),B=person(4,{uni:'blazer',acc:['glasses'],h:1.8});
const FILM={lead:0,shots:[
 {dur:3.5,plate:'street',light:'golden',focus:[0,1.1,0],zoom:[1,1.25],draw:(u)=>{
   const k=ease(u/2.2);
   act('a',A,lerp(-2.2,-.65,k),0,u<2.2?{expr:'happy',walk:u*7}:{expr:'happy',rh:[230,-760],open:true});
   act('b',B,.75,-.3,{expr:u>2.4?'happy':'calm'});}},
 {dur:2.5,plate:'street',light:'golden',focus:[.1,1.35,0],zoom:[1.6,1.9],draw:(u)=>{
   act('a',A,-.6,0,{expr:u>1.2?'det':'smug',rh:u>1?[200,-620]:null,open:u>1});
   act('b',B,.7,-.2,{expr:u>1.2?'shock':'calm'});
   flush(); if(u>1.2) sparks([-.2,1.1,.1],u-1.2,40,2.5);}},
 {dur:4,plate:'street',light:'golden',reflect:.15,focus:[0,1.2,0],zoom:[1.7,1.3],draw:(u)=>{
   SHAKE=u<.5?(.5-u):0;
   act('a',A,0,.1,{expr:u>2.8?'happy':'det',open:true,lh:[-150,-580],rh:[150,-580],rim:[[120,255,225],.5,1]});
   act('b',B,1.05,-.6,{expr:u>2.8?'happy':'shock'});
   flush(); shock(0,.02,.1,u/1.1,2.5); shield(0,.95,.2,1,ease(u/1.2),0,0);
   motes([0,1,.2],1,T,40,[150,255,225]);}}]};

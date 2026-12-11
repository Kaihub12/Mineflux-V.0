// Standalone textured cuboid inspector. Painter's algorithm; not Minecraft's renderer.
const AS=/*__ASSET_DATA__*/null;
const assetCanvas=$("assetCanvas"),ac=assetCanvas.getContext("2d"),assetPick=$("assetPick"),assetPose=$("assetPose");
let assetYaw=.6,assetPitch=.25,assetZoom=1,assetDrag=null;
const texImages={};
for(const [key,t] of Object.entries(AS.textures)){let im=new Image();im.onload=redraw;im.src=t.image;texImages[key]=im;}
for(const i of AS.items){let o=document.createElement("option");o.value="item:"+i.id;o.textContent=i.name;assetPick.append(o);}
for(const n of AS.npcs){let o=document.createElement("option");o.value="npc:"+n.id;o.textContent="NPC · "+n.id;assetPick.append(o);}
assetPick.onchange=()=>{assetYaw=.6;assetPitch=.25;assetZoom=1;redraw();};
assetPose.onchange=redraw;
$("assetReset").onclick=()=>{assetYaw=.6;assetPitch=.25;assetZoom=1;redraw();};
assetCanvas.onpointerdown=e=>{assetCanvas.setPointerCapture(e.pointerId);assetDrag=[e.clientX,e.clientY];};
assetCanvas.onpointerup=assetCanvas.onpointercancel=()=>assetDrag=null;
assetCanvas.onpointermove=e=>{if(!assetDrag)return;assetYaw+=(e.clientX-assetDrag[0])*.012;assetPitch=Math.max(-1.5,Math.min(1.5,assetPitch+(e.clientY-assetDrag[1])*.012));assetDrag=[e.clientX,e.clientY];redraw();};
assetCanvas.addEventListener("wheel",e=>{e.preventDefault();assetZoom=Math.max(.4,Math.min(4,assetZoom*Math.exp(-e.deltaY*.001)));redraw();},{passive:false});
function rotatePoint(p,axis,angle,origin=[0,0,0],rescale=false){
 let a=angle*Math.PI/180,c=Math.cos(a),s=Math.sin(a),v=p.map((x,i)=>x-origin[i]),i=axis==="x"?1:axis==="y"?2:0,j=axis==="x"?2:axis==="y"?0:1;
 let x=v[i],y=v[j],k=rescale?1/Math.max(.001,Math.abs(c)):1;v[i]=(x*c-y*s)*k;v[j]=(x*s+y*c)*k;return v.map((x,i)=>x+origin[i]);
}
function npcGeometry(n){
 const elements=[],phase=elapsed/50*.08+AS.npcs.indexOf(n)*1.1;
 for(const part of n.parts){
  const [x,y,z,w,h,d]=part.box,[u,v]=part.uv,[ox,oy,oz]=part.offset;
  const uv={west:[u,v+d,u+d,v+d+h],north:[u+d,v+d,u+d+w,v+d+h],east:[u+d+w,v+d,u+2*d+w,v+d+h],south:[u+2*d+w,v+d,u+2*d+2*w,v+d+h],up:[u+d,v,u+d+w,v+d],down:[u+d+w,v,u+d+2*w,v+d]};
  let offset=[ox,oy,oz],deform=part.deform||0;
  let rotation=part.part==="rightArm"?Math.sin(phase)*2.3-(n.id==="guide"?7:n.id==="engineer"?12:0):part.part==="leftArm"?-Math.sin(phase)*2.3-(n.id==="engineer"?9:0):0;
  if(assetPose.value==="action"&&/Arm/.test(part.part))rotation-=Math.sin(elapsed/200)*22;
  elements.push({from:[x,y,z].map((a,i)=>a+offset[i]-deform),to:[x+w,y+h,z+d].map((a,i)=>a+offset[i]+deform),shade:!deform,rotation:{axis:"x",angle:rotation,origin:offset},faces:Object.fromEntries(Object.entries(uv).map(([key,a])=>[key,{texture:"#skin",uv:a.map(v=>v/4)}]))});
 }
 return {elements,textures:{skin:n.texture},npc:true};
}
function itemFrame(item){
 const frames=item.frames,pose=assetPose.value;
 let subset=frames.filter(f=>pose==="idle"?/_idle/.test(f.name):pose==="action"?/mining|channel|charged|bite|strike|pulse|recoil|surge|break/.test(f.name):false);
 if(pose==="static"||!subset.length)return frames[0].name;
 return subset[Math.floor(elapsed/100)%subset.length].name;
}
function faceUv(name,e,f){
 if(f.uv)return f.uv;
 let [x,y,z]=e.from,[X,Y,Z]=e.to;
 return name==="north"?[16-X,16-Y,16-x,16-y]:name==="south"?[x,16-Y,X,16-y]:name==="east"?[16-Z,16-Y,16-z,16-y]:name==="west"?[z,16-Y,Z,16-y]:name==="up"?[x,z,X,Z]:[x,16-Z,X,16-z];
}
function textureRef(m,f){let ref=f.texture;for(let i=0;i<10&&ref?.startsWith("#");i++)ref=m.textures[ref.slice(1)];return ref;}
function triTexture(im,src,dst,light){
 const [a,b,c]=src,[p,q,r]=dst,dx=b[0]-a[0],dy=b[1]-a[1],ex=c[0]-a[0],ey=c[1]-a[1],den=dx*ey-dy*ex;
 if(Math.abs(den)<1e-8)return;
 let A=((q[0]-p[0])*ey-(r[0]-p[0])*dy)/den,B=((q[1]-p[1])*ey-(r[1]-p[1])*dy)/den,C=((r[0]-p[0])*dx-(q[0]-p[0])*ex)/den,D=((r[1]-p[1])*dx-(q[1]-p[1])*ex)/den;
 ac.save();ac.beginPath();ac.moveTo(...p.slice(0,2));ac.lineTo(...q.slice(0,2));ac.lineTo(...r.slice(0,2));ac.closePath();ac.clip();
 ac.transform(A,B,C,D,p[0]-A*a[0]-C*a[1],p[1]-B*a[0]-D*a[1]);ac.imageSmoothingEnabled=false;ac.drawImage(im,0,0);ac.restore();
 if(light<.99){ac.fillStyle="rgba(0,0,0,"+(1-light)*.48+")";ac.beginPath();ac.moveTo(p[0],p[1]);ac.lineTo(q[0],q[1]);ac.lineTo(r[0],r[1]);ac.closePath();ac.fill();}
}
function drawAssets(){
 let w=Math.max(1,Math.round(assetCanvas.clientWidth*Math.min(2,devicePixelRatio||1))),h=Math.max(1,Math.round(assetCanvas.clientHeight*Math.min(2,devicePixelRatio||1)));if(assetCanvas.width!==w)assetCanvas.width=w;if(assetCanvas.height!==h)assetCanvas.height=h;
 ac.fillStyle="#0e1521";ac.fillRect(0,0,w,h);
 const [kind,id]=assetPick.value.split(":");let model,name,frame;
 if(kind==="npc"){const n=AS.npcs.find(n=>n.id===id);if(!n)return;model=npcGeometry(n);name="NPC · "+n.id;frame="UV Steve · base e sobreposições · 128×128";}
 else{const i=AS.items.find(t=>t.id===id);if(!i)return;let ref=itemFrame(i);model=AS.models[ref];name=i.name;frame=ref.split("/").pop();}
 const bounds=[Infinity,Infinity,Infinity,-Infinity,-Infinity,-Infinity];
 for(const e of model.elements)for(let i=0;i<3;i++){bounds[i]=Math.min(bounds[i],e.from[i]);bounds[i+3]=Math.max(bounds[i+3],e.to[i]);}
 const center=bounds.slice(0,3).map((x,i)=>(x+bounds[i+3])/2),span=Math.max(...center.map((_,i)=>bounds[i+3]-bounds[i]),1),scale=Math.min(w,h)*.62/span*assetZoom;
 const project=p=>{let v=p.map((x,i)=>x-center[i]);if(model.npc)v[1]=-v[1];v=rotatePoint(v,"y",assetYaw*180/Math.PI);v=rotatePoint(v,"x",assetPitch*180/Math.PI);return [w/2+v[0]*scale,h*.52-v[1]*scale,v[2]];};
 let quads=[];
 for(const e of model.elements)for(let j=0;j<faces.length;j++){
  let name=faceNames[j],f=e.faces[name];if(!f)continue;let [_,corners,light]=faces[j];
  let pts=corners.map(c=>c.map((v,k)=>e.from[k]+v*(e.to[k]-e.from[k]))).map(p=>e.rotation?rotatePoint(p,e.rotation.axis,e.rotation.angle,e.rotation.origin,e.rotation.rescale):p).map(project);
  // Canvas screen winding; invert for humanoid coordinate convention.
  let area=(pts[1][0]-pts[0][0])*(pts[2][1]-pts[0][1])-(pts[1][1]-pts[0][1])*(pts[2][0]-pts[0][0]);
  if((model.npc?area:-area)<=0)continue;
  quads.push({pts,z:pts.reduce((s,p)=>s+p[2],0)/4,light:e.shade===false?1:light,uv:faceUv(name,e,f),rotation:f.rotation||0,ref:textureRef(model,f)});
 }
 quads.sort((a,b)=>a.z-b.z);
 for(const q of quads){let im=texImages[q.ref],m=AS.textures[q.ref],p=q.pts;
  if(im?.complete&&im.naturalWidth){let [a,b,c,d]=q.uv,frameH=im.naturalHeight,offset=0;
   if(m.animation&&im.naturalHeight>=im.naturalWidth*2){frameH=im.naturalWidth;let count=Math.floor(im.naturalHeight/frameH),time=m.animation.frametime||1;offset=(Math.floor(elapsed/(time*50))%count)*frameH;}
   let uv=[[a,d],[a,b],[c,b],[c,d]].map(([x,y])=>[x/16*im.naturalWidth,offset+y/16*frameH]);for(let k=0;k<q.rotation/90;k++)uv.push(uv.shift());
   triTexture(im,[uv[0],uv[1],uv[2]],[p[0],p[1],p[2]],q.light);triTexture(im,[uv[0],uv[2],uv[3]],[p[0],p[2],p[3]],q.light);
  }else{const c=colorOf(q.ref||"minecraft:stone");ac.fillStyle="rgb("+c.map(v=>Math.round(v*q.light*255)).join(",")+")";ac.beginPath();for(let i=0;i<4;i++)i?ac.lineTo(p[i][0],p[i][1]):ac.moveTo(p[i][0],p[i][1]);ac.closePath();ac.fill();}
 }
 ac.textAlign="center";ac.fillStyle="#e5d9f7";ac.font="600 "+Math.max(16,h*.032)+"px system-ui";ac.fillText(name,w/2,h*.075);
 ac.font=Math.max(11,h*.019)+"px system-ui";ac.fillStyle="#a7b7ca";ac.fillText(frame,w/2,h*.12);
 $("assetDetails").textContent=model.elements.length+" cuboides · arraste para girar · roda para zoom";
}

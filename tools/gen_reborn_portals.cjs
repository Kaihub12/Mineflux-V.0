/** Recria os 8 quadros de 256 px por portal. Uso: node tools/gen_reborn_portals.cjs */
const fs=require('node:fs');
const names=["iron","crystal","magma","glacial","radioactive","abyssal","cosmic","flux"];
const palette=[[202,221,238],[187,85,255],[255,97,16],[93,211,255],[154,255,49],[37,170,209],[182,100,255],[80,235,255]];
function png(i){
 const N=256,frames=8,c=palette[i],a=[],u32=n=>[(n>>>24)&255,(n>>>16)&255,(n>>>8)&255,n&255],gauss=x=>Math.exp(-x*x);
 function chunk(name,data){let type=Array.from(name,x=>x.charCodeAt(0)),crc=0xffffffff;for(const b of type.concat(data)){crc^=b;for(let j=0;j<8;j++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);}return u32(data.length).concat(type,data,u32((crc^0xffffffff)>>>0));}
 const pl=[];for(let k=0;k<256;k++){let v=k/255;for(let j=0;j<3;j++)pl.push(Math.round(v<.72?8+(c[j]-8)*Math.pow(v/.72,1.4):c[j]+(255-c[j])*((v-.72)/.28)));}
 for(let frame=0;frame<frames;frame++){
 let phase=frame*2*Math.PI/frames,sign=i%2===0?1:-1;
 for(let y=0;y<N;y++){a.push(0);for(let x=0;x<N;x++){
 let X=(x+.5-N/2)/(N/2),Y=(y+.5-N/2)/(N/2),r=Math.hypot(X,Y),t=Math.atan2(Y,X),phi=t*(i===7?2:3)+r*(i===0?19:24)+i*.7+phase*sign;
 let spiral=Math.pow(.5+.5*Math.cos(phi+1.1*Math.sin(5*r+t)),7),ring=gauss((r-.91)/.032)*(.85+.15*Math.cos(phase)),core=gauss(r*Math.sqrt(13)),mist=.5+.5*Math.sin(9*X+5*Y+2*Math.sin(8*Y)+.3*Math.sin(phase)),detail=0;
 switch(i){case 0:detail=Math.pow(.5+.5*Math.cos(r*51-phase),13)*.4;break;case 1:detail=Math.pow(.5+.5*Math.cos(6*t+phase),15)*r*.65;break;case 2:detail=Math.pow(.5+.5*Math.sin(phi*2+4*Math.sin(12*X)),12)*.65;break;case 3:detail=Math.pow(.5+.5*Math.cos(6*t+4*r-phase),18)*.55;break;case 4:detail=Math.pow(.5+.5*Math.cos(3*t-10*r+phase),10)*.7;break;case 5:detail=Math.pow(.5+.5*Math.sin(4*t+12*r-phase),9)*.65;break;case 6:detail=Math.pow(.5+.5*Math.sin(t*2+10*r+phase),12)*.5;break;case 7:detail=gauss((X-.32*Math.sin(8*Y+phase))/.07)*.7+gauss((X+.32*Math.sin(8*Y+phase))/.07)*.7;}
 let h=((x*73856093)^(y*19349663)^(i*83492791))>>>0,stars=h%997===0?.55+.15*Math.sin(phase+h%17):0;
 let v=.10+.09*mist+.40*spiral*(1-.3*Math.min(r,1))+.25*core+.55*ring+detail*.42+stars;a.push(Math.round(255*Math.max(0,Math.min(1,v))));
 }}}
 const z=[0x78,0x01];let s1=1,s2=0;for(const b of a){s1=(s1+b)%65521;s2=(s2+s1)%65521;}
 for(let p=0;p<a.length;p+=65535){let len=Math.min(65535,a.length-p);z.push(p+len===a.length?1:0,len&255,len>>>8,(~len)&255,((~len)>>>8)&255);for(let q=p;q<p+len;q++)z.push(a[q]);}
 z.push(...u32((s2<<16)|s1));return [137,80,78,71,13,10,26,10].concat(chunk("IHDR",u32(N).concat(u32(N*frames),[8,3,0,0,0])),chunk("PLTE",pl),chunk("IDAT",z),chunk("IEND",[]));
}
const dir="src/main/resources/assets/mineflux/textures/item/portals_reborn";fs.mkdirSync(dir,{recursive:true});names.forEach((n,i)=>{fs.writeFileSync(dir+'/'+n+'.png',Buffer.from(png(i)));fs.writeFileSync(dir+'/'+n+'.png.mcmeta',"{\n  \"animation\": {\n    \"frametime\": 3,\n    \"interpolate\": true\n  }\n}\n");});

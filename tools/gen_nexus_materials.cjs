// Original MineFlux pixel materials. Run with Node 22+ from the repository root.
const fs = require('node:fs');
const { crc32, deflateSync } = require('node:zlib');
const assets = 'src/main/resources/assets/mineflux';
function chunk(name, bytes) {
    const body = Buffer.concat([Buffer.from(name), bytes]);
    const out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(bytes.length);
    body.copy(out, 4);
    out.writeUInt32BE(crc32(body), body.length + 4);
    return out;
}
function png(size, pixel) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size);
    header.writeUInt32BE(size, 4);
    header.set([8,6], 8);
    const stride = size*4+1, data = Buffer.alloc(size*stride);
    for(let y=0;y<size;y++) for(let x=0;x<size;x++)
        data.set(pixel(x,y), y*stride+1+x*4);
    return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),
        chunk('IDAT',deflateSync(data,{level:9})),chunk('IEND',Buffer.alloc(0))]);
}

const iron=[65,74,86], slate=[45,51,63], carbon=[32,37,46], black=[15,20,28];
const brass=[181,122,64], copper=[142,73,46], patina=[42,92,91];
const cyan=[39,203,220], ice=[175,249,255], violet=[121,82,178];
const shade=(c,n)=>c.map(v=>Math.min(255,Math.max(0,v+n)));
const mod=(n,m)=>(n%m+m)%m;
const bulk=['dark_bricks','dark_panels','steel_block','steel_tiles','reactor_shell','machine_casing'];
const names=[...bulk,'beam','reinforced_frame','pipe','gear_block','hazard_panel',
    'conduit','core_glass','core_block','arcane_lamp','rune_tile','prism_block',
    'crystal_cluster','library_panel','market_trim','sanctuary_trim','garden_stone'];

// Half-resolution coordinates keep silhouettes readable at normal playing distance.
function face(name, variant, x, y) {
    const u=x-15.5, v=y-15.5, a=Math.abs(u), b=Math.abs(v);
    const r=Math.hypot(u,v), d=a+b, edge=Math.max(a,b);
    function grain(i,j) {
        let k=Math.imul(i+731*variant,374761393)+Math.imul(j,668265263);
        k=Math.imul(k^(k>>>13),1274126177);
        return ((k^(k>>>16))>>>0)%9-4;
    }
    const brushed=grain(x>>3,y)+grain(x>>2,y>>2);
    function bevel(c,i,j,w,h,contrast=10) {
        return shade(c, i===w-1||j===h-1?-contrast:i===0||j===0?contrast:0);
    }
    function stud(cx,cy) {
        const dx=Math.abs(a-cx), dy=Math.abs(b-cy);
        if(dx+dy<=1)return dy===0&&dx===0?shade(iron,29):black;
    }
    let c;
    switch(name) {
    case 'dark_bricks':
    case 'garden_stone': {
        const row=y>>3, i=mod(x+row*12+variant*8,16), j=y%8;
        const base=name==='garden_stone'?[52,77,75]:slate;
        c=bevel(shade(base,grain((x+row*12)>>4,row)*2),i,j,16,8,11);
        if(j===1 && grain(i,row)>2)c=shade(c,6);
        break;
    }
    case 'steel_tiles': {
        const i=mod(x+(y>>4)*16+variant*8,32);
        c=bevel(shade(iron,(y<16?1:-1)*(variant-1)*4),i,y%16,32,16,9);
        if(i>3 && i<10 && y%16===3)c=shade(c,4);
        break;
    }
    case 'steel_block':
    case 'dark_panels':
    case 'machine_casing':
    case 'reactor_shell': {
        const base={steel_block:iron,dark_panels:slate,machine_casing:[58,57,60],reactor_shell:carbon}[name];
        c=shade(base,[0,-3,3][variant]+(mod(x+y*2+variant*11,32)<9?2:0));
        if(name==='reactor_shell'){
            c=bevel(c,x,1,32,3,9);
            if(a===12.5)c=slate;
            if(a===11.5)c=black;
        } else if(name==='machine_casing'){
            c=bevel(c,1,y,3,32,13);
            if(variant===1 && x>=18 && x<29 && y>=5 && y<12)
                c=[black,iron,carbon][(y-5)%3];
            if(variant===2 && y===27 && x>3 && x<10)c=copper;
        } else if(name==='dark_panels'){
            c=bevel(c,1,y,3,32,8);
            if(variant===2 && x>=6 && x<=13 && y===28)c=carbon;
        } else if(variant===1 && x<7 && y===4)c=shade(c,8);
        break;
    }
    case 'beam':
    case 'reinforced_frame':
        c=a>13?carbon:a>11?iron:a>10?black:a>8?shade(iron,22):slate;
        if(name==='reinforced_frame'){
            if(b>10)c=bevel(iron,x,y,32,32,19);
            c=stud(10.5,12.5)||c;
            if(b===9.5 && a<8)c=copper;
        }
        break;
    case 'pipe':
    case 'conduit': {
        const energy=name==='conduit';
        c=a>10?carbon:a>8?black:shade(energy?patina:copper,Math.round(42-6*a-3*u));
        if(u===-4.5)c=energy?shade(patina,38):shade(brass,27);
        if(energy && a<3)c=a<1?ice:cyan;
        if(b<2)c=b<1?shade(iron,Math.round(30-4*a)):black;
        if(b<2 && a>11)c=carbon;
        if(b<1 && a<4)c=energy?cyan:brass;
        break;
    }
    case 'gear_block': {
        const angle=Math.atan2(v,u);
        const tooth=Math.cos(angle*10)>-.2;
        const metal=r<5 || (r>=9 && r<(tooth?14:11)) || Math.cos(angle*5)>.63 && r<10;
        c=r<2?black:metal?shade(brass,Math.round(-2*v+u)):r<14?black:slate;
        if(r>=5 && r<6)c=copper;
        break;
    }
    case 'hazard_panel':
        c=b<6?(mod(x+y,16)<8?[211,145,46]:carbon):b<7?black:slate;
        c=stud(12.5,10.5)||c;
        break;
    case 'core_glass':
        // Transparent edges avoid a bright grid across a multi-block chamber.
        return [120,215,231,mod(x+y,32)<2 && y<10?47:16];
    case 'core_block':
    case 'prism_block':
    case 'crystal_cluster': {
        const purple=name==='crystal_cluster';
        const t=mod(x+(y>>1),16);
        c=shade(purple?violet:name==='core_block'?cyan:patina,
            (t<2?41:t<8?12:-15)+(mod(y-x,24)<8?18:-6));
        if(name==='core_block' && d<10)c=d<6?ice:shade(cyan,27);
        if(purple && Math.abs(u+v)<1 && a<7)c=[217,175,249];
        break;
    }
    case 'arcane_lamp':
        c=edge>13?carbon:d>19?iron:d>17?brass:d>14?black:d>10?patina:d>6?cyan:ice;
        if(a<1||b<1)c=edge>11?brass:ice;
        break;
    case 'rune_tile':
        c=d===13?brass:d===12?black:carbon;
        if((Math.abs(a+Math.abs(v+3)-5)<1)||(a<1 && b<10)||(a<4 && v===5.5))c=violet;
        break;
    case 'library_panel': {
        const book=mod(x+(y>>4)*2,4), k=grain(x>>2,y>>4)+4;
        c=[copper,patina,[78,47,69],slate][k%4];
        if(book===0)c=carbon;
        if(y%16===12 && book>0)c=brass;
        if(y%16<2 || y%16<3+k%4)c=black;
        if(y%16>13)c=y%16===14?copper:[75,45,38];
        break;
    }
    case 'market_trim':
    case 'sanctuary_trim':
        c=b>12?carbon:b>10?brass:b>8?black:name==='market_trim'?copper:[62,45,84];
        if(name==='sanctuary_trim' && (d===7 || (b<1 && a>=7)))c=brass;
        if(name==='market_trim' && mod(x+y,16)<3 && b<9)c=shade(copper,19);
        break;
    default: throw Error(name);
    }
    return [...shade(c,brushed),255];
}

const tiles=[];
for(const name of names){
    const models=[];
    for(let i=0;i<(bulk.includes(name)?3:1);i++){
        const id='flux_'+name+(i?'_'+i:'');
        const pixel=(x,y)=>face(name,i,x>>1,y>>1);
        fs.writeFileSync(assets+'/textures/block/'+id+'.png',png(64,pixel));
        if(!i)tiles.push(pixel);
        const model='mineflux:block/'+id;
        models.push({model,weight:i?1:4});
        if(i)fs.writeFileSync(assets+'/models/block/'+id+'.json',
            JSON.stringify({parent:'minecraft:block/cube_all',textures:{all:model}},null,2)+'\n');
    }
    if(models.length>1)fs.writeFileSync(assets+'/blockstates/flux_'+name+'.json',
        JSON.stringify({variants:{'':models}},null,2)+'\n');
}
// Contact sheet including a tiled floor and a casing wall at the bottom.
fs.writeFileSync('docs/materiais_nexus.png',png(672,(x,y)=>{
    const col=Math.floor(x/112), row=Math.floor(y/112);
    if(row>=4){
        const left=x<336;
        return face(left?'steel_tiles':'machine_casing',mod((x>>6)+2*(y>>6),3),x%64>>1,y%64>>1);
    }
    const sample=tiles[row*6+col];
    const bg=[17,21,30,255];
    if(!sample || x%112<8 || y%112<8 || x%112>=104 || y%112>=104)return bg;
    const p=sample(Math.floor((x%112-8)/3)*2,Math.floor((y%112-8)/3)*2);
    return p[3]===255?p:[...p.slice(0,3).map((v,i)=>bg[i]+(v-bg[i])*p[3]/255),255];
}));

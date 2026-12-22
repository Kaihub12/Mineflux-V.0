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

const iron=[216,230,231], slate=[148,197,211], carbon=[74,133,158], black=[43,79,104];
const brass=[255,185,58], copper=[234,117,73], patina=[53,192,163];
const cyan=[21,211,248], ice=[225,255,251], violet=[181,132,252];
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
    const glint=[-12,-6,0,7,18,7,0,0][mod((x>>2)+(y>>3)+variant,8)];
    const bronze=[163,83,60], honey=[255,225,125], silver=[250,248,223];
    // O selo do Fluxo usa duas garras de latão em torno de um losango fendido.
    function seal(base,scale,light) {
        const q=a+Math.floor(b*.75);
        if(a<1 && b<scale+3)return b<scale-1?ice:light;
        if(q<scale-1)return u<0?light:shade(light,-48);
        if(q<scale+1)return black;
        if(q<scale+3 && b<scale-1)return v<0?honey:brass;
        if(q<scale+4 && b<scale)return bronze;
        return base;
    }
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
        const base=name==='garden_stone'?[156,215,153]:[238,180,127];
        const tone=grain((x+row*12+variant*8)>>4,row);
        c=bevel(shade(base,tone*2),i,j,16,8,15);
        if(i+j<2 || i-j>13 || j-i>5)c=carbon;
        if(j===1 && i>2 && i<7+tone)c=shade(c,9);
        if(j===6 && i>8+tone)c=shade(c,-7);
        if(name==='garden_stone' && tone>1 && j<3 && i>8)c=patina;
        break;
    }
    case 'steel_tiles': {
        const i=mod(x+(y>>4)*16+variant*8,32);
        const j=y%16;
        c=bevel(shade(iron,(y<16?1:-1)*(variant-1)*4),i,j,32,16,13);
        const corner=Math.min(i,31-i)+Math.min(j,15-j);
        if(corner<3)c=corner===2?iron:slate;
        if(j===2 && i>=5 && i<13+variant*3)c=shade(iron,12);
        if(j===13 && i>18 && i<28)c=slate;
        if(i===3 && j===3 || i===28 && j===12)c=carbon;
        if(variant===2 && y>16 && i>21 && i<28 && j===10)c=shade(brass,-52);
        break;
    }
    case 'steel_block':
    case 'dark_panels':
    case 'machine_casing':
    case 'reactor_shell': {
        const base={steel_block:iron,dark_panels:slate,machine_casing:[251,228,177],reactor_shell:carbon}[name];
        c=shade(base,[0,-3,3][variant]+(mod(x+y*2+variant*11,32)<9?2:0));
        if(name==='reactor_shell'){
            // Nervuras contínuas nas colunas. Sem linhas de junta horizontais.
            c=a>14?black:a>12?shade(iron,glint):a>10?black:a>8?slate:c;
            if(a===7.5)c=shade(slate,-5);
            if(a===11.5 && variant===1 && b<8)c=b<6?bronze:brass;
            if(a<6 && variant===2 && Math.abs(a-v-3)<1)c=slate;
        } else if(name==='machine_casing'){
            const bevelEdge=Math.max(b,d-10);
            if(bevelEdge>13)c=bevelEdge>15?black:v<0?iron:carbon;
            if(a===13.5 && b<10)c=slate;
            if(a===11.5 && b===9.5)c=silver;
            if(variant===1 && a<10 && b<7)
                c=[black,carbon,iron,shade(iron,12)][y%4];
            if(variant===2 && b<4 && a<12)c=a>9?brass:b<2?copper:bronze;
            if(variant===2 && a<5 && b<4)c=b>2?black:a<2?patina:slate;
            if(!variant && v>8 && v<11 && u>1 && u<10)c=u<4?copper:carbon;
        } else if(name==='dark_panels'){
            // Esmalte perolado com junta turquesa e rebites de latão.
            c=bevel(shade([227,238,222],brushed>>1),x,y,32,32,14);
            if(a>13)c=a>14?patina:ice;
            if(a===12.5 && b===12.5)c=brass;
            if(variant===1 && a+b<5)c=a+b<3?ice:patina;
            if(b===13.5 && a<10)c=v<0?shade(slate,8):carbon;
            if(variant===2 && b<8 && a<11 && b>4)c=(x+y)%5<2?carbon:iron;
        } else {
            c=shade(c,Math.trunc(glint*.45));
            if(variant===1 && x<7 && y===4)c=shade(c,8);
            if(variant===2 && a>12 && b<6)c=u<0?slate:shade(iron,11);
        }
        break;
    }
    case 'beam':
    case 'reinforced_frame':
        c=a>14?black:a>12?iron:a>10?silver:a>8?slate:a>6?black:slate;
        if(a>10 && a<13)c=shade(iron,glint+20);
        if(a<6)c=shade(carbon,u<0?10:0);
        if(name==='reinforced_frame'){
            if(b>9)c=b>14?black:b>13?iron:b>10?slate:carbon;
            if(a<7 && b>10 && b<14)c=b>12?brass:bronze;
            c=stud(10.5,12.5)||c;
            if(d<9)c=seal(carbon,4,patina);
        }
        break;
    case 'pipe':
    case 'conduit': {
        const energy=name==='conduit';
        const band=mod(y+1,32);
        const tube=energy?patina:copper;
        c=a>12?slate:a>10?black:a>8?bronze:shade(tube,
            u< -6?-15:u< -4?40:u< -2?67:u<2?22:u<5?0:-31);
        if(energy && a<6)c=a>4?black:a>2?cyan:a>1?ice:patina;
        if(band<7 && a<13)c=[black,silver,iron,slate,slate,carbon,black][band];
        if(band<6 && band>1 && a>7 && a<11)c=a<9?bronze:brass;
        if(energy && band<7 && a<4)c=a>2?brass:patina;
        if(energy && a<1)c=ice;
        break;
    }
    case 'gear_block': {
        const angle=Math.atan2(v,u);
        const tooth=Math.cos(angle*8)>-.32;
        const outer=tooth?14:11;
        const metal=r<5 || (r>=8 && r<outer) || Math.cos(angle*4)>.56 && r<9;
        c=r<14?black:slate;
        if(metal)c=r>=outer-1||r<5&&r>4?bronze:shade(brass,Math.round(-2*v-u));
        if(metal && (r<9 && r>8 || r>outer-2 && v<0))c=honey;
        if(r<3)c=r<2?iron:black;
        break;
    }
    case 'hazard_panel':
        c=b<6?(mod(x+y,16)<8?[255,197,47]:carbon):b<7?black:slate;
        c=stud(12.5,10.5)||c;
        break;
    case 'core_glass':
        // Transparent edges avoid a bright grid across a multi-block chamber.
        return [120,215,231,mod(x+y,32)<2 && y<10?47:16];
    case 'core_block':
    case 'prism_block':
    case 'crystal_cluster': {
        const purple=name==='crystal_cluster';
        // Three planes meet at each ridge, with a broken highlight on one side.
        const k=mod(x+Math.floor(y/2),16), j=mod(y-Math.floor(x/2),22);
        const base=purple?violet:name==='core_block'?cyan:patina;
        const facet=k<2?52:k<8?11:k<12?-17:-35;
        c=shade(base,facet+(j<k?17:-7));
        if(j===k && k>3)c=shade(base,49);
        if(purple && k===2 && j<7)c=[237,199,255];
        if(name==='core_block'){
            if(d<14)c=shade(patina,facet);
            c=seal(c,8,cyan);
        }
        break;
    }
    case 'arcane_lamp':
        c=edge>13?carbon:d>19?iron:d>17?brass:d>14?black:d>10?patina:cyan;
        if(b<1 && a>10)c=brass;
        c=seal(c,7,ice);
        break;
    case 'rune_tile':
        c=d===13?bronze:d===12?black:carbon;
        if(a<1 || b<1)c=edge>12?brass:black;
        if(b<1 && a>9 && a<12)c=violet;
        c=seal(c,5,violet);
        break;
    case 'library_panel': {
        const book=mod(x+(y>>4)*2,4), k=grain(x>>2,y>>4)+4;
        c=[copper,patina,[203,117,174],slate][k%4];
        if(book===0)c=carbon;
        if(y%16===12 && book>0)c=brass;
        if(y%16<2 || y%16<3+k%4)c=black;
        if(y%16>13)c=y%16===14?copper:[159,93,66];
        break;
    }
    case 'market_trim':
    case 'sanctuary_trim':
        c=b>12?carbon:b>10?brass:b>8?black:name==='market_trim'?copper:[152,111,210];
        if(name==='sanctuary_trim'){
            if(b<1 && a>=7)c=brass;
            if(b<8)c=seal(c,4,violet);
        }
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
        const left=x<320;
        return face(left?'steel_tiles':'machine_casing',mod((x>>6)+2*(y>>6),3),x%64>>1,y%64>>1);
    }
    const sample=tiles[row*6+col];
    const bg=[17,21,30,255];
    if(!sample || x%112<8 || y%112<8 || x%112>=104 || y%112>=104)return bg;
    const p=sample(Math.floor((x%112-8)/3)*2,Math.floor((y%112-8)/3)*2);
    return p[3]===255?p:[...p.slice(0,3).map((v,i)=>bg[i]+(v-bg[i])*p[3]/255),255];
}));
// Amostra plana para conferir juntas, contraste e frequência dos detalhes.
// A distribuição 4:1:1 é ilustrativa. O jogo sorteia por posição.
function surface(x,y) {
    const col=x>>6, row=y>>6;
    const variant=[0,0,1,0,2,0][mod(col*5+row*3+Math.floor(col/3),6)];
    const wall=['beam','machine_casing','machine_casing','pipe','machine_casing','gear_block',
        'machine_casing','pipe','machine_casing','machine_casing','beam'];
    const chamber=['reactor_shell','beam','dark_panels','reactor_shell','conduit','core_block',
        'conduit','reactor_shell','dark_panels','beam','reactor_shell'];
    let name=row<3?wall[col]:row===3?'dark_panels':row<6?'steel_tiles':chamber[col];
    if(row!==1 && name==='gear_block')name='machine_casing';
    if(row!==7 && name==='core_block')name='reactor_shell';
    return face(name,bulk.includes(name)?variant:0,x%64>>1,y%64>>1);
}
const trim=['garden_stone','sanctuary_trim','market_trim','crystal_cluster','prism_block',
    'rune_tile','arcane_lamp','hazard_panel','library_panel','reinforced_frame','dark_bricks'];
fs.writeFileSync('docs/superficies_nexus.png',png(704,(x,y)=>{
    if(y<576)return surface(x,y);
    if(y<608 || y>=672)return [17,21,30,255];
    return face(trim[x>>6],0,x%64>>1,(y-608)>>1);
}));

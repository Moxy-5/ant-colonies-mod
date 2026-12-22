// Run beside Garden-study.cjs with @resvg/resvg-js available.
const fs=require("fs"),{Resvg}=require("@resvg/resvg-js")
const rooms=[[0,0],[0,4],[-4,0],[4,0],[-4,4],[4,4],[0,8]]
const doors=[[0,2],[-2,0],[2,0],[-4,2],[4,2],[0,6]]
const beds=new Map()
for(let [i,[x,y]] of rooms.entries())if(i){
  for(let dx of [-1,1])for(let dy of [-1,1]){
    if(i===1&&dy===-1)continue
    beds.set([x+dx,y+dy].join(),(i+dx+2*dy+4)%4)
  }
}
function plan(n,loops){
 let a=new Map()
 for(let y=-5;y<=-2;y++)a.set('0,'+y,'hall')
 rooms.slice(0,n+1).forEach(([x,y],i)=>{
 for(let u=x-1;u<=x+1;u++)for(let v=y-1;v<=y+1;v++)a.set(u+','+v,i)
 })
 for(let d of doors.slice(0,n))a.set(d.join(),'hall')
 if(loops)for(let side of [-1,1]){
 for(let i=1;i<=4;i++)a.set(side*i+',-3','loop')
 a.set(side*4+',-2','loop')
 a.set(side*2+',4','loop')
 }
 return a
}
const full=plan(6,true),base=plan(6,false)
const neighbors=([x,y])=>[[x-1,y],[x+1,y],[x,y+1],[x,y-1]]
function walk(a,stop=[],from=[0,-5]){
 let paths=new Map([[from.join(),[from]]])
 for(let path of paths.values())for(let b of neighbors(path.at(-1))){
 let k=b.join()
 if(a.has(k)&&!stop.includes(k)&&!paths.has(k))paths.set(k,[...path,b])
 }
 return paths
}
let royal=[...full.keys()].filter(k=>full.get(k)===0)
let carrier=walk(full,royal).get('-4,4'),detour=walk(full,[...royal,'-4,-2']).get('-4,4')
if(beds.size!==22||full.size!==85||base.size!==73)throw Error('plan totals')
for(let n=0;n<=6;n++){let a=plan(n,false);if(walk(a).size!==a.size)throw Error('disconnected')}
for(let a of [base,full])console.log(a.size,'cells',walk(a).size,'connected', [...beds.keys()].filter(k=>walk(a,royal).has(k)).length,'beds reachable without royals')
for(let k of [...full.keys()].filter(k=>full.get(k)==='loop'||doors.some(d=>d.join()===k))){
 let m=walk(full,[k]); console.log('blocked',k,rooms.filter(p=>!m.has(p.join())).length,'rooms lost')
}
console.log('steps',carrier.length-1,detour.length-1)
let s=''
function rect(x,y,w,h,c,r=0){s+='<rect x="'+x+'" y="'+y+'" width="'+w+'" height="'+h+'" rx="'+r+'" fill="'+c+'"/>'}
function t(x,y,sz,v,c='#ffe8c9',weight=400,anchor='start'){s+='<text x="'+x+'" y="'+y+'" font-family="Segoe UI" font-size="'+sz+'" font-weight="'+weight+'" text-anchor="'+anchor+'" fill="'+c+'">'+v+'</text>'}
function line(points,c,w,d=''){s+='<polyline points="'+points.join(' ')+'" fill="none" stroke="'+c+'" stroke-width="'+w+'" stroke-linecap="round" stroke-linejoin="round" stroke-dasharray="'+(d||'none')+'"/>'}
const teal='#86e3cf',ochre='#f2b059',cream='#ffe6bc',dim='#d7b99e'
function map(n,loops,path,blocked){
 s=''
 const p=([x,y])=>[408+x*48,554-y*48]
 let a=plan(n,loops)
 for(let x=-6;x<=6;x++)for(let y=-5;y<=10;y++){
 let k=[x,y].join(), [u,v]=p([x,y]),r=a.get(k)
 rect(u-23,v-23,46,46,r===undefined?((x*17+y)%3?'#432720':'#472a23'):r===0?'#9d5140':r===1?'#71624c':r==='loop'?'#33645b':r==='hall'?'#89614b':'#87502c',2)
 if(a.has(k)&&beds.has(k)){
 let ripe=beds.get(k)
 rect(u-18,v-18,36,36,['#592d20','#c37d36','#c37d36','#bb8f62'][ripe],2)
 for(let i=0;i<3;i++)line([[u-13,v-11+i*10],[u-6,v-11+i*10],[u-6,v-7+i*10],[u+5,v-7+i*10],[u+5,v-11+i*10],[u+13,v-11+i*10]],ripe===0?'#9f5831':'#ffd28a',3)
 if(ripe===2)rect(u-4,v-4,10,10,'#fff7d8')
 }
 if(n&&y===3&&Math.abs(x)===1)for(let [i,j] of [[-7,3],[4,-6],[7,7]])rect(u+i-3,v+j-4,7,10,'#fff0ca',3)
 }
 if(path)line(path.map(p),teal,7,'10 8')
 if(blocked){let [u,v]=p([-4,-2]);rect(u-22,v-22,44,44,'#b84029');t(u,v+11,34,'×','#fff8df',700,'middle')}
 rooms.slice(0,n+1).forEach((b,i)=>{let [x,y]=p(b);rect(x-21,y-20,42,40,'#291c19',8);t(x,y+8,22,i?'G'+i:'Q',cream,700,'middle')})
 t(408,803,26,'S',cream,700,'middle')
 return s
}
let states=[[0,false],[1,false],[3,false],[6,false],[6,true,carrier],[6,true,detour,true]]
let labels=['Founders','First worker','8 workers','20 workers','Two loops','Blocked route']
let notes=[
['The sealed chamber','The royal pair begins in a 3 × 3 room.','The shaft is shown in plan, sealed above.'],
['The first garden','Workers open G1 for food and brood.','Two corners hold eggs near the queen.'],
['Two side gardens','At eight workers, G2 and G3 are wanted.','The outer beds can take new deliveries.'],
['Six small rooms','At twenty workers, all six are eligible.','The original routes cross the royal room.'],
['A way around the queen','A loaded worker takes the west passage.','The eastern passage remains open.'],
['One entrance closes','The alternate route crosses G1, keeping','the queen’s room clear. G6 still has one door.']]
function draw(i){
 map(...states[i])
 t(818,103,21,'TERMITES   /   02      +      UNDERGROUND',ochre,700)
 t(816,176,47,notes[i][0],cream,700)
 t(818,229,24,notes[i][1],dim);t(818,266,24,notes[i][2],dim)
 for(let [j,[a,b,c]] of [['Q','Royal chamber','#9d5140'],['G1','Brood and first comb','#71624c'],['G2–6','Outer gardens','#955729'],['S','Shaft to the upper galleries','#89614b'],['+','Proposed passages','#33645b']].entries()){
 let y=338+j*57;rect(818,y-28,74,41,c,5);t(855,y,20,a,cream,700,'middle');t(914,y,23,b)
 }
 line([[818,633],[1448,633]],'#87502c',2)
 let a=plan(states[i][0],states[i][1])
 for(let [j,[n,b]] of [[a.size,'floor cells'],[[...beds.keys()].filter(k=>a.has(k)).length,'bed sites'],[states[i][2]?states[i][2].length-1:'—','route steps']].entries()){
 t(818+j*210,706,46,n,teal,700);t(818+j*210,742,21,b,dim)}
 t(818,825,20,'Each square is one block. Bed sites show capacity.',dim)
 return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1536 900" width="1536" height="900"><rect width="100%" height="100%" fill="#211718"/>'+s+'</svg>'
}
function write(name,svg){fs.writeFileSync(name+'.png',new Resvg(svg).render().asPng())}
write('Nest-plan',draw(4))
let html='<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Termites 2.0 · The underground nest</title><style>body{background:#211718;margin:0 auto;max-width:1440px;font-family:system-ui}nav{display:flex;flex-wrap:wrap;justify-content:center;gap:8px;padding:18px 4px 0}button{cursor:pointer;border:1px solid #916548;background:#34231e;border-radius:6px;font:600 16px system-ui;padding:10px 16px;color:#ffe6bc}button[aria-pressed=true]{background:#86e3cf;color:#211718}svg{width:100%;height:auto;min-width:800px}section{overflow:auto}</style><nav>'+labels.map((l,i)=>'<button aria-pressed="'+(i===4)+'" onclick="show('+i+')">'+l+'</button>').join('')+'</nav>'+states.map((a,i)=>'<section '+(i===4?'':'hidden')+'>'+draw(i)+'</section>').join('')+'<script>function show(i){document.querySelectorAll("section").forEach((s,j)=>s.hidden=i!==j);document.querySelectorAll("button").forEach((b,j)=>b.setAttribute("aria-pressed",i===j))}</script>'
fs.writeFileSync('Nest-walk.html',html)

s=''
t(66,66,21,'TERMITES   /   02      +      LONGITUDINAL SECTION',ochre,700)
t(64,136,54,'Beneath the mound',cream,700)
t(65,184,23,'Default shaft depth   /   One square per block   /   Mound omitted',dim)
let rand=9
function rnd(){rand=rand*16807%2147483647;return rand/2147483647}
function tile(x,y,w,h,pal){
 for(let j=0;j<h;j+=10)for(let i=0;i<w;i+=10)rect(x+i,y+j,10,10,pal[Math.floor(rnd()*pal.length)])
}
const earth=['#703526','#743d2e','#894634','#813f2e','#803928'],soil=['#4b2a23','#532e25','#593326','#60362a'],sand=['#af6741','#bb7346','#aa5e36','#a85b39']
for(let i=0;i<17;i++)for(let j=0;j<5;j++){
 let x=104+80*i,y=289+j*80
 if((i===1&&j<3)||(j===3&&i>=1&&i<=15)){
 rect(x,y,80,80,'#321c1a')
 if(i===1&&j===2){rect(x+12,y+12,56,56,'#1c1314');t(x+40,y+49,26,'↔',teal,700,'middle')}
 continue}
 tile(x,y,80,80,j===0?sand:j===4?soil:earth)
}
for(let i of [0,2,4,6,8,10,12,14,16])rect(104+80*i,277,2,12,dim)
for(let [i,name] of [[1,'Shaft'],[6,'Royal pair'],[10,'Brood + comb'],[14,'Rear garden']]){
 let x=144+80*i
 t(x,250,23,name,cream,700,'middle')
 line([[x,265],[x,278]],ochre,3)
}
for(let j=0;j<4;j++)t(80,337+j*80,20,j?'−'+j:'0',dim,500,'end')
for(let i of [11,13,15]){
 let x=104+80*i,h=i===11?30:i===13?40:20
 tile(x,609-h,80,h,['#be793e','#b2632a','#e09950','#efb860','#804326'])
 tile(x,599,80,10,['#b47f50','#cb9566','#ebc891'])
 if(i!==15){rect(x+15,599-h,15,10,'#fff3cf');rect(x+55,599-h,15,10,'#fff3cf')}
}
for(let i=0;i<7;i++)rect(855+i*8,600-(i%3)*4,6,8,cream,2)
for(let i=0;i<8;i++)rect(573+i*10,584+Math.abs(i-3)*2,9,22-Math.abs(i-3)*2,cream,2)
rect(653,590,14,14,'#cc7c37',2);rect(681,595,21,10,'#d69954',2)
t(108,754,23,'−2   Foraging tunnels branch out of the page.',teal,600)
t(108,799,23,'−3   The central passage links the royal chamber, the first nursery beds and the rear garden.',cream)
t(108,842,20,'Depth is measured from the entrance cell. Room contents are projected symbols. Side chambers lie outside this slice.',dim)
write('Nest-section','<svg xmlns="http://www.w3.org/2000/svg" width="1536" height="900"><rect width="100%" height="100%" fill="#211718"/>'+s+'</svg>')


let out="",seed=35
const r=()=> (seed=seed*16807%2147483647)/2147483647
const palettes=[
"381e1c 502923 633326 83442b a35b31 c07940 d69a5e",
"54291e 773b25 9f502b bd7136 d6964f edbc75 f7d796",
"684334 956042 b78558 ca9e6c deb67b eac88e f1d7a7",
"63332b 743d2e 814330 934f36 9d593c ab6440 b4714b",
"3f241f 522d27 5a332a 683d2e 704131 804a37 94523b",
"b68459 d7a868 e5bf86 f4d392 f8e5b5 fff0c8 fff7da"].map(p=>p.split(" "))
function face(x,y,a,b,c,d,w,h,p,top,light){
 let shift=Math.floor(r()*16),off=Math.floor(r()*16),dots={},map=Array.from({length:256},()=>r())
 for(let j=0;j<h;j++)for(let i=0;i<w;i++){
 const at=(dx,dy)=>map[((i+dx+16)%16)+16*((j+dy+16)%16)]
 let noise=at(0,0),v=2+Math.floor(3*noise)
 if(p<3){
 let g=(dx,dy)=>at(dx,dy)*2+at(dx+1,dy)+at(dx,dy+1)+at(dx-1,dy)+at(dx,dy-1)
 let n=g(0,0),border=g(-1,-1)
 v=n<2.15?0:n<2.65?1:n<3.25?3:n<3.65?4:5
 if(top&&p===1){
const maze=[
"....#......#....",
".##.#.####.#.##.",
".#..#.#....#..#.",
".#.##.#.##.##.#.",
".#....#..#....#.",
".####.##.####.#.",
"....#....#....#.",
"###.####.#.####.",
"..#......#......",
"#.##.###.#####.#",
"#....#.......#.#",
"####.#.#####.#.#",
"...#.#.#...#.#..",
".#.#.#.#.#.#.###",
".#...#...#.#....",
".###.#####.####."]
let a=(i+shift)%16,b=(j+off)%16
if(maze[b][a]==='#')v=noise<.25?5:6
else if(maze[(b+15)%16][a]==='#')v=noise<.36?0:1
else v=n<2.3?0:n<2.7?2:n<3.4?3:4
}
 if(p===0&&v>4)v=4
 if(!top&&j===0)v++
 if(p!==1&&top&&border<2.3&&n>2.6)v++
 if(p===2&&noise<.16)v=1
 }else if(p===5)v=top?5+Math.round(noise):3+Math.round(noise)
 else if(noise<.12)v=1
 const color=palettes[p][Math.min(6,v)].match(/../g).map(t=>Math.round(parseInt(t,16)*light).toString(16).padStart(2,'0')).join('')
 dots[color]=(dots[color]||'')+'M'+i+' '+j+'h1.05v1.05h-1.05Z'
 }
 out+='<g transform="matrix('+[a,b,c,d,x,y].join(' ')+')"><rect width="'+w+'" height="'+h+'" fill="#'+palettes[p][3]+'"/>'+Object.entries(dots).map(([k,t])=>'<path d="'+t+'" fill="#'+k+'"/>').join('')+'</g>'
}
function box(x,y,s,w,h,p,u=true,L=1){
 let t=s*.5,v=s*1.12
 face(x-w*s,y+w*t,s,t,0,v,w,h,p,false,.85*L)
 face(x,y+2*w*t,s,-t,0,v,w,h,p,false,.65*L)
 if(u)face(x,y,s,t,-s,t,w,w,p,true,L)
}
function bed(x,y,s,l,n=0){
 let h=0
 for(let p of l){h+=2;box(x,y-h*s*1.12,s,16,2,p,h===2*l.length)}
 for(let [i,j] of [[3,4],[10,9],[5,11]].slice(0,n)) box(x+(i-j)*s,y+(i+j)*s*.5-(h+2)*s*1.12,s,3,2,5)
}
function txt(x,y,size,t,col="#ffe4bb",weight=400,anchor="start"){
out+='<text x="'+x+'" y="'+y+'" font-family="Segoe UI" font-weight="'+weight+'" font-size="'+size+'" fill="'+col+'" text-anchor="'+anchor+'">'+t+'</text>'}
function render(name,w,h){
let svg='<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'"><rect width="100%" height="100%" fill="#211718"/>'+out+'</svg>'
fs.writeFileSync(name+'.png',new Resvg(svg).render().asPng());out=""}
txt(54,65,20,'TERMITES   /   02      +      OPEN ROOF', '#d29359',700)
txt(52,126,48,'The six gardens',undefined,700)
txt(54,171,22,'One block per floor tile', '#ccad93')
const scale=3.12
for(let j=0;j<17;j++)for(let i=0;i<13;i++){
 let x=905+(i-j)*16*scale,y=134+(i+j)*8*scale
 let k=[i-6,10-j].join(), a=full.get(k)
 if(a===undefined&&!neighbors([i-6,10-j]).some(v=>full.has(v.join())))continue
 box(x,y,scale,16,6,4)
 if(a===undefined){box(x,y-6*scale*1.12,scale,16,6,3)}
 if(beds.has(k)){
  let [l,n]=[[[0,0],0],[[2,1,1],1],[[2,2,1,1],3],[[2,2],0]][beds.get(k)]
  bed(x,y,scale,l,n)
 }
 if(j===7&&Math.abs(i-6)===1)for(let [u,v] of [[5,4],[8,6],[4,8],[8,10]])box(x+(u-v)*scale,y+(u+v)*scale/2-2*scale*1.12,scale,2,2,5)
 if(i===6&&j===10){
 for(let h=-4;h<=3;h++){
 let w=5-Math.floor(Math.abs(h)/2)
 box(x+(h*2-3)*scale,y+(h+3)*scale-w*scale,scale,w,w,5)
 }
 box(x+7*scale,y+5*scale,scale,3,3,0)
 box(x+12*scale,y+2*scale,scale,3,2,1)
 }
 if(k==='0,-5')box(x,y-2*scale*1.12,scale,16,2,0)
}
txt(55,885,20,'ROOM LEVEL', '#d29359',700)
txt(54,930,31,'Shaft in the foreground',undefined,700)
txt(1545,913,20,'Low walls expose the paths.', '#ccad93',400,'end')
txt(1545,946,20,'Royal pair shown as markers.', '#ccad93',400,'end')
render('Nest-cutaway',1600,992)

import * as T from 'three'
const $=id=>document.getElementById(id),canvas=$('view')
const designs=[
['Crown','A high central chimney with six smaller pinnacles and deep radial folds.',7,6,7,[[0,0,13,3.3],[-3,1,9,1.65],[3,0,8,1.7],[1,3,6,1.55],[-1,-3,10,1.7],[-4,-2,6,1.5],[3,3,5,1.35]]],
['Twin peaks','Two unequal towers framing a deep saddle above a shared base.',7,5,6,[[0,0,7,3],[-2,0,13,2.6],[3,0,11,2.45],[-3,2,6,1.45],[4,-2,5,1.45]]],
['Red mesa','A broad, stepped crown with short stacks and heavy shoulders.',8,7,9,[[0,0,9,4.45],[-3,0,8,3.1],[3,1,7,3],[0,3,7,2.8],[1,-3,7,2.8],[-4,-2,6,2.55]]],
['Needle','A narrow fluted tower rises from a small skirt of low supporting ribs.',5,5,5,[[0,0,13,2.5],[-2,0,6,1.55],[1,2,5,1.3],[2,-1,4,1.4]]],
['Sawtooth','An off-center high point leads into a descending ridge of spires.',8,4,5,[[0,0,9,2.5],[-4,-1,13,2.5],[-2,0,11,2.4],[2,0,8,2],[4,1,6,1.9],[6,1,4,1.3]]]]
designs.push(['Previous · 13 blocks','The current mound rebuilt with full-size blocks. Seed 42, with a compact center chimney to keep the top at 13.'])
const before=designs[5],after=['Cathedral','Narrower buttresses and a four-block taper give the central spire more height above the side chimneys.']
designs[5]=after
let choice=5,yaw=.49,elev=15,mag=100,cut=false,scale=true,growth=1,compare=false
const renderer=new T.WebGLRenderer({canvas,antialias:true,alpha:true,preserveDrawingBuffer:true})
renderer.shadowMap.enabled=true;renderer.shadowMap.type=T.PCFShadowMap
const scene=new T.Scene(),cam=new T.OrthographicCamera(-15,15,10,-10,.1,200)
scene.fog=new T.Fog(0xf7edda,63,89)
scene.add(new T.HemisphereLight(0xfff7e4,0xe7ae86,1.85))
let sun=new T.DirectionalLight(0xffecd1,2.28)
sun.position.set(-19,29,13);sun.castShadow=true;sun.shadow.mapSize.set(1024,1024)
Object.assign(sun.shadow.camera,{left:-21,right:21,bottom:-21,top:21,near:.1,far:89})
sun.shadow.bias=-.0004;sun.shadow.normalBias=.022;scene.add(sun)
const box=new T.BoxGeometry(),mat=new T.MeshLambertMaterial(),soil=[],loader=new T.TextureLoader()
async function init(){
 for(let url of TEXTURES){
 let t=await loader.loadAsync(url);t.magFilter=T.NearestFilter;t.minFilter=T.NearestMipmapLinearFilter;t.colorSpace=T.SRGBColorSpace
 soil.push(new T.MeshLambertMaterial({map:t}))}
 let seed=552,rand=()=> (seed=seed*16807%2147483647)/2147483647
 const world=[]
 for(let x=-34;x<=34;x++)for(let z=-34;z<=34;z++){
 let d=Math.hypot(x,z),mix=rand()+Math.sin(x*.52+z*.36)*.18
 let tint=d<6?0xb77846:mix<.2?0xc9954d:mix<.45?0xd6a951:mix<.8?0xdbb457:0xdcb558
 world.push([x,-.26,z,1,.5,1,tint])
 if(d>8&&rand()<.24)for(let j=0;j<3;j++){
 let h=.16+rand()*.35;world.push([x+rand()-.5,h/2,z+rand()-.5,.08,h,.09,j===0?0xab7933:0xe7bd52])}}
 batch(scene,world,mat,false);world.length=0;for(let i=0;i<22;i++){
 let a=i*2.4,d=25+rand()*8,x=Math.round(Math.sin(a)*d),z=Math.round(Math.cos(a)*d),h=3+Math.floor(rand()*3)
 if(z>-10||Math.abs(x)<9)continue;world.push([x,h/2,z,.7,h,.7,0x604332])
 for(let k=-1;k<2;k++){let b=k?2.6:0;world.push([x+k*1.2,h-.5,z,2.7,.55,.6,0x684131],[x+k*b,h+.1+(k?0:1),z+k,4,1.25,3.5,k?0x7d8434:0x90963e])}}
 batch(trees,world,mat,false);scene.add(trees)
 let base=new T.Mesh(new T.PlaneGeometry(180,180),new T.MeshBasicMaterial({color:0xebc376}))
 base.rotation.x=-Math.PI/2;base.position.y=-.04;scene.add(base)
 thumbnails();sync(true);document.body.dataset.ready='yes'
}
function batch(parent,items,material,shadow=true){
 if(!items.length)return
 let m=new T.InstancedMesh(box,material,items.length),mx=new T.Matrix4()
 items.forEach(([x,y,z,w,h,d,c],i)=>{m.setMatrixAt(i,mx.makeScale(w,h,d).setPosition(x,y,z));m.setColorAt(i,new T.Color(c))})
 m.castShadow=shadow;m.receiveShadow=true;parent.add(m)
}
let mound=new T.Group();scene.add(mound)
const trees=new T.Group(),cache=new Map()
// Seed 42 at maxHeight 13. One exported cell equals one block.
let previous=false
const originals=PLANS,cathedral=CATHEDRAL
function original(group){
 const cells=(previous?originals:cathedral)[growth===.36?4:growth===.68?8:13]

 let count=0
 const layers=[[],[],[],[],[]],occupied=new Set(cells.filter(c=>['TUNNEL','WALL'].includes(c[3])).map(c=>c.slice(0,3).join()))
 const dirs=['north','east','south','west']
 let xmin=Infinity,xmax=-Infinity,zmin=Infinity,zmax=-Infinity,top=0
 for(let [x,y,z,kind,age,v,corner] of cells){
  if(y>=13||(!growth&&y>=7))continue
  if(kind!=='OPEN')count++
  // Finish the main spire with a one-cell chimney at y=12.
  if(y===12&&x===0&&z===0&&(kind==='SPIRE'||kind==='MOUTH'))kind='CAP'
  const arr=layers[growth?[3,0,1,2][age]:2]
  function add(u,b,w,sx,sy,sz){
   top=Math.max(top,y+b+sy)
   xmin=Math.min(xmin,x+u);xmax=Math.max(xmax,x+u+sx)
   zmin=Math.min(zmin,z+w);zmax=Math.max(zmax,z+w+sz)
   if(cut&&z>0)return
   arr.push([(x+u+sx/2-.5),(y+b+sy/2),(z+w+sz/2-.5),sx,sy,sz,0xffeee0])
  }
  if(kind==='OPEN'){
   if(cut&&z===0)layers[4].push([x,(y+.5),-.46,.94,1,.06,0x4aafc1])
  }else if(kind==='CAP'){
   for(let j=0;j<5;j++){
    const w=(previous?[12,12,10,8,6]:[8,8,6,6,4])[j]/16
    add((1-w)/2,j/8,(1-w)/2,w,1/8,w)
   }
   if(!previous)add(3/8,5/8,3/8,2/8,3/8,2/8)
   else for(let i of [3,5]){add(i/8,5/8,3/8,1/8,3/8,3/8);add(.5,5/8,i/8,1/8,3/8,1/8)}
  }else if(kind==='RAMP'){
   const k=dirs.indexOf(v),side=(k+(corner.endsWith('left')?3:1))%4
   for(let h=1;h<=8;h++){
    const bounds=[[0,0,8,9-h],[h-1,0,8,8],[0,h-1,8,8],[0,0,9-h,8]]
    const a=bounds[k],b=bounds[side]
    const slab=([l,t,r,d])=>{if(r>l&&d>t)add(l/8,(h-1)/8,t/8,(r-l)/8,1/8,(d-t)/8)}
    if(corner==='straight')slab(a)
    else if(corner.startsWith('outer'))slab([Math.max(a[0],b[0]),Math.max(a[1],b[1]),Math.min(a[2],b[2]),Math.min(a[3],b[3])])
    else{slab(a);const extra=b.slice();extra[[1,2,3,0][k]]=a[[3,0,1,2][k]];slab(extra)}
   }
  }else if(kind==='SPIRE'||kind==='MOUTH'){
   const mouth=kind==='MOUTH',wide=mouth&&[[1,0],[-1,0],[0,-1],[0,1]].some(([a,b])=>occupied.has([x+a,y,z+b].join()))
   const [lo,hi]=mouth?(wide?[16,16]:[10,6]):[[16,12],[12,10],[10,8],[8,6],[6,0]][v]
   for(let j=0;j<8;j++){
    let w=Math.round(lo/2+(hi-lo)*(j+.5)/16)/8
    if(w)add((1-w)/2,j/8,(1-w)/2,w,1/8,w)
   }
   if(mouth){
    add(3/8,1,3/8,3/8,3/8,3/8)
    for(let i of [3,5]){add(i/8,11/8,3/8,1/8,3/8,3/8);add(.5,11/8,i/8,1/8,3/8,1/8)}
   }
  }else add(0,0,0,1,1,1)
 }
 if(scale)for(let n=0;n<4;n++)layers[4].push([(xmin-.5)-1.8,.25+n*.5,1,.32,.5,.32,n%2?0xfff4da:0x293a35])
 layers.forEach((items,i)=>batch(group,items,i===4?mat:soil[i]))
 return group.userData.stat=[xmax-xmin,zmax-zmin,top].map(n=>+(n).toFixed(1)).join(' × ')+'  ·  '+count+' cells'
}

function build(i){
 let key=[i,cut,growth,scale,i===5&&previous].join()
 scene.remove(mound)
 if(cache.has(key)){mound=cache.get(key);scene.add(mound);return mound.userData.stat}
 mound=new T.Group();cache.set(key,mound);scene.add(mound)
 if(i===5)return original(mound)
 let [,,rx,rz,ribs,peaks]=designs[i],g=growth||1,wide=(.44+.56*g)*[.72,.73,.72,.74,.70][i]
 let parts=[[],[],[],[]],coords=[],heights={},tops={},minx=0,maxx=0,minz=0,maxz=0,tall=0,count=0
 for(let x=-10;x<=10;x++)for(let z=-10;z<=10;z++){
 let a=Math.atan2(z,x),r=Math.hypot(x/rx,z/rz)/wide,f=.5+.5*Math.cos(a*ribs+.32*i)
 let v=(1-r/(.84+.21*f))*(4.3+f*1.6)*g
 for(let [px,pz,h,w] of peaks){
 let dx=x-Math.round(px*wide),dz=z-Math.round(pz*wide),dist=Math.hypot(dx,dz)/(w*wide)
 let t=h*g*Math.max(0,1-dist*(.88+.21*Math.cos(5*Math.atan2(dz,dx)+.2)))
 if(i===2)t=h*g*Math.max(0,1-dist**1.8)
 v=Math.max(v,t)}
 if(v<.2)continue
 let H=Math.max(.5,Math.round(v*2)/2)
 if(!growth)H=Math.max(.5,Math.round(H*(.51+.18*Math.sin(x*7+z*2))*2)/2)
 coords.push([x,z,H]);heights[x+','+z]=H
 minx=Math.min(x,minx);maxx=Math.max(x,maxx);minz=Math.min(z,minz);maxz=Math.max(z,maxz);tall=Math.max(H,tall)
 }
 let roof=Math.max(0,Math.min(heights['0,0']-1,...['0,1','1,0','-1,0','0,-1'].map(k=>(heights[k]||0)-1)))
 let connected=new Set(['0,0'])
 for(const k of connected){let [x,z]=k.split(',').map(Number);for(let p of [[x+1,z],[x-1,z],[x,z+1],[x,z-1]])if(heights[p])connected.add(p.join())}
 coords=coords.filter(([x,z])=>connected.has([x,z].join()))
 minx=Math.min(...coords.map(p=>p[0]));maxx=Math.max(...coords.map(p=>p[0]));minz=Math.min(...coords.map(p=>p[1]));maxz=Math.max(...coords.map(p=>p[1]))
 for(let [x,z,H] of coords){
 let high=Math.max(...[[1,0],[0,1],[-1,0],[0,-1]].map(([u,v])=>heights[[x+u,z+v]]||0))
 let tower=H>high&&H>3&&i!==2
 for(let y=0;y<H;y++){
 if(x===0&&z===0&&y<Math.floor(roof))continue
 count++
 if(cut&&z>0)continue
 let h=Math.min(1,H-y),noise=Math.sin(x*17+z*31+y*24),idx=!growth?2:y<2&&noise<.2?2:y>H-2&&noise>.35?0:1
 let shade=y<1?0xdbb89e:noise<0?0xf2d8bf:0xffeee0
 let steps=tower&&y>=Math.ceil(H)-2?4:1
 for(let k=0;k<steps;k++){
 let w=steps>1?Math.max(.25,Math.round((H-y-k*h/steps)*4)/8):1
 parts[idx].push([x,y+(k+.5)*h/steps,z,w,h/steps,w,shade])
 }
 }}
 if(cut&&roof>=1)parts[3].push([0,Math.floor(roof)/2,-.46,.94,Math.floor(roof),.06,0x4aafc1])
 if(scale)for(let n=0;n<4;n++)parts[3].push([minx-1.8,.25+n*.5,1,.32,.5,.32,n%2?0xfff4da:0x293a35])
 parts.forEach((list,j)=>batch(mound,list,j===3?mat:soil[j]))
 mound.userData.stat=[maxx-minx+1,maxz-minz+1,tall].join(' × ')+'  ·  '+count+' cells'
 return mound.userData.stat
}
function draw(w,h,thumb=false){
 if(canvas.width!==w||canvas.height!==h)renderer.setSize(w,h,false)
 let r=w/h,span=Math.max(18.8,24/r)*100/(thumb?100:mag),a=(thumb?15:elev)*Math.PI/180,b=thumb?.49:yaw
 let target=new T.Vector3(0,5.85*Math.cos(a),0)
 cam.position.set(55*Math.sin(b)*Math.cos(a),55*Math.sin(a),55*Math.cos(b)*Math.cos(a)).add(target)
 Object.assign(cam,{top:span/2,bottom:-span/2,left:-span*r/2,right:span*r/2})
 trees.rotation.y=b;cam.lookAt(target);cam.updateProjectionMatrix();renderer.render(scene,cam)
}
function photo(w,h,thumb){
 draw(w,h,thumb)
 let c=document.createElement('canvas');c.width=w;c.height=h;let ctx=c.getContext('2d'),grad=ctx.createLinearGradient(0,0,0,h)
 grad.addColorStop(0,'#8cbcd0');grad.addColorStop(1,'#fbefc9');ctx.fillStyle=grad;ctx.fillRect(0,0,w,h);ctx.drawImage(canvas,0,0);return c.toDataURL('image/jpeg',.94)
}
function card(i,large){
 let b=document.createElement('button');b.className='card';let stats=build(i)
 b.innerHTML='<img alt=""><span><b>0'+(i+1)+'</b>'+designs[i][0]+(large?'<em>'+stats+'</em>':'')+'</span>'
 b.firstChild.src=large?photo(680,504,false):photo(390,210,true)
 b.onclick=()=>{choice=i;compare=false;sync(true)};return b
}
function switchShape(old){
 previous=old;designs[5]=old?before:after;choice=5
 const saved=[growth,cut,scale];growth=1;cut=false;scale=true
 $('choices').lastChild.replaceWith(card(5,false))
 ;[growth,cut,scale]=saved;sync(true)
}
$('previous').onclick=()=>switchShape(!previous)
function thumbnails(){designs.forEach((_,i)=>$('choices').append(card(i,false)))}
function sync(rebuild){
 for(let [k,v] of Object.entries({previous,cut,scale,single:!compare,compare}))$(k).setAttribute('aria-pressed',v)
 $('stage').hidden=compare;$('choices').hidden=compare;$('grid').hidden=!compare
 $('tilt').value=elev;$('zoom').value=mag;$('age').value=growth
 if(compare){
 $('grid').replaceChildren(...designs.map((_,i)=>card(i,true)))

 $('caption').textContent='Same scale throughout. Select a design to explore it. Use Previous shape to compare the broader version of No. 6.';return}
 if(rebuild){
 $('stats').textContent=build(choice);$('num').textContent='0'+(choice+1)+'   /   06';$('name').textContent=designs[choice][0]
 $('caption').textContent=designs[choice][1]
 Array.from($('choices').children).forEach((b,i)=>b.setAttribute('aria-pressed',i===choice))}
 let d=Math.min(devicePixelRatio,1.6);draw(Math.round(canvas.clientWidth*d),Math.round(canvas.clientHeight*d))
}
$('cut').onclick=()=>{cut=!cut;if(cut)yaw=.15;sync(true)}
$('scale').onclick=()=>{scale=!scale;sync(true)}
$('age').onchange=e=>{growth=+e.target.value;sync(true)}
$('compare').onclick=()=>{compare=true;sync(true)}
$('single').onclick=()=>{compare=false;sync(true)}
$('turn').onclick=()=>{yaw+=Math.PI/4;sync(false)}
$('reset').onclick=()=>{yaw=.49;elev=15;mag=100;cut=false;growth=1;scale=true;if(previous)switchShape(false);else sync(true)}
let frame;function later(){cancelAnimationFrame(frame);frame=requestAnimationFrame(()=>sync(false))}
$('tilt').oninput=e=>{elev=+e.target.value;later()}
$('zoom').oninput=e=>{mag=+e.target.value;later()}
let drag
canvas.onpointerdown=e=>{canvas.setPointerCapture(e.pointerId);drag=[e.clientX,e.clientY]}
canvas.onlostpointercapture=()=>drag=null
canvas.onpointermove=e=>{if(!drag)return;yaw-=(e.clientX-drag[0])*.012;elev=Math.min(83,Math.max(2,elev+(e.clientY-drag[1])*.25));drag=[e.clientX,e.clientY];later()}
canvas.onwheel=e=>{e.preventDefault();mag=Math.min(190,Math.max(65,mag-e.deltaY*.1));later()}
window.onkeydown=e=>{if(/^[1-6]$/.test(e.key)){choice=+e.key-1;compare=false;sync(true)}}
window.onresize=()=>{if(!compare)later()}
init()





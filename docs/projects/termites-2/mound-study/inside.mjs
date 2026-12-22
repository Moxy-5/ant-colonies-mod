import * as T from 'three'
const {first,steps,state,textures}=DATA
const $=s=>document.getElementById(s),canvas=$('v'),renderer=new T.WebGLRenderer({canvas,alpha:true,antialias:true})
const scene=new T.Scene(),cam=new T.OrthographicCamera(-11,11,9,-9,.01,120),geo=new T.BoxGeometry()
scene.add(new T.HemisphereLight(0xfff8ed,0xc5ad98,1.8))
let sun=new T.DirectionalLight(0xffe1bb,2.3);sun.position.set(-12,19,9);scene.add(sun)
let mode='inside',yaw=.56,elev=.34,zoom=1,n=steps.length-1,interval=0,group,focus=5,span=17
const mats=[],solid=new T.MeshLambertMaterial(),ghost=new T.MeshBasicMaterial({color:0xffb679,transparent:true,opacity:.055,depthWrite:false}),ink=new T.MeshBasicMaterial({depthTest:false,transparent:true,depthWrite:false})
function batch(rows,m,order=0){
 if(!rows.length)return
 let mesh=new T.InstancedMesh(geo,m,rows.length),mx=new T.Matrix4()
 rows.forEach(([x,y,z,w,h,d,c],i)=>{mesh.setMatrixAt(i,mx.makeScale(w,h,d).setPosition(x,y,z));mesh.setColorAt(i,new T.Color(c))})
 mesh.renderOrder=order;group.add(mesh)
}
let jobs=steps.map((s,i)=>{
 let map=new Map(state[s.stage-1].map(a=>[a.slice(0,3).join(),a]))
 for(let k=first[s.stage-1];k<=i;k++){let r=steps[k].row,key=r.slice(0,3).join();if(r[3]==='EMPTY')map.delete(key);else map.set(key,r)}
 return [...map.values()]
})
const dirs=['north','east','south','west']
function model(){
 if(group){for(let m of group.children)m.dispose();scene.remove(group)}
 group=new T.Group();scene.add(group)
 const {stage,job,path,row}=steps[n],cells=jobs[n],target=row.slice(0,3),worker=path.at(-1),layers=[[],[],[],[]],pipes=[],trail=[],bed=[],high=[],pin=[]
 const occupied=new Set(cells.filter(c=>['TUNNEL','WALL'].includes(c[3])).map(c=>c.slice(0,3).join()))
 let top=1
 for(let [x,y,z,kind,age,v,corner] of cells){
  let active=[x,y,z].join()===target.join()
  const arr=active&&mode!=='outer'?high:layers[[3,0,1,2][age]]
  function add(u,b,w,sx,sy,sz){
    top=Math.max(top,y+b+sy)
    if(mode==='cut'&&z>0&&!active)return
    arr.push([x+u+sx/2-.5,y+b+sy/2,z+w+sz/2-.5,sx,sy,sz,active&&mode!=='outer'?0xff902e:0xffe5ca])
  }
  if(kind==='CAP'){
   for(let j=0;j<5;j++){
    const w=[8,8,6,6,4][j]/16
    add((1-w)/2,j/8,(1-w)/2,w,1/8,w)
   }
   add(3/8,5/8,3/8,2/8,3/8,2/8)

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

 const nodes=new Map()
 for(let [x,y,z,kind,,thickness] of cells){
 if(['TUNNEL','SPIRE','MOUTH','CAP'].includes(kind)&&!(kind==='SPIRE'&&thickness===4))nodes.set([x,y,z].join(),kind)}
 for(let y=-1;y<=6;y++){if(cells.some(r=>!r[0]&&r[1]===y&&!r[2])||y>=top)break;nodes.set('0,'+y+',0','OPEN')}
 function link(arr,a,b,w,c){arr.push([...a.map((v,i)=>(v+b[i])/2+(i===1?.5:0)),...a.map((v,i)=>Math.abs(v-b[i])+w),c])}
 for(let [k,t] of nodes){
 let a=k.split(',').map(Number)
 if(mode==='cut'&&a[2]>0)continue
 let tint=t==='OPEN'?0x659dad:0x467b83
 link(pipes,a,a,t==='OPEN'?.49:.29,tint)
 for(let i=0;i<3;i++){
 let b=a.slice();b[i]++;let other=nodes.get(b.join())
 if(!other||mode==='cut'&&b[2]>0)continue
 if(i!==1&&[t,other].some(v=>!['OPEN','TUNNEL'].includes(v)))continue
 if(t==='OPEN'&&!['OPEN','TUNNEL'].includes(other)||other==='OPEN'&&!['OPEN','TUNNEL'].includes(t)||['MOUTH','CAP'].includes(t))continue
 link(pipes,a,b,t==='OPEN'&&other==='OPEN'?.46:.21,tint)
 }}
 for(let i=1;i<path.length;i++)link(trail,path[i-1],path[i],.115,0x51efd1)
 const [x,y,z]=target
 link(pin,worker,worker,.39,0xffefab)
 for(let j=0;j<3;j++)for(let a of [-1,1])for(let b of [-1,1]){
 let center=[x,y+.5,z],size=[.038,.038,.038];size[j]=1.01;center[(j+1)%3]+=a*.49;center[(j+2)%3]+=b*.49
 trail.push([...center,...size,0xff9b43])}
 for(let i=-6;i<=6;i++)for(let j=-6;j<=6;j++)if(i||j)bed.push([i,-.18,j,.98,.33,.98,mode==='outer'?((i+j)%2?0x9a6540:0xa97246):((i+j)%2?0x3d4941:0x425146)])
 batch(bed,solid)
 layers.forEach((l,i)=>batch(l,mode==='inside'?ghost:mats[i],1))
 if(mode!=='outer'){batch(pipes,solid);batch(high,solid);batch(trail,ink,4);batch(pin,ink,5)}
 focus=Math.max(.45,top*.45);span=Math.max(7.5,top+4)
 let title={SOIL:'Pack a wall',CARVE:'Open a channel',RESHAPE:'Rework an old piece',CLEAR:'Extend the shaft',PIECE:{RAMP:'Shape a buttress',SPIRE:'Raise a spire',MOUTH:'Finish a chimney',CAP:'Crown the Cathedral'}[row[3]]}[job]
 let text={SOIL:'Minor workers pack five pellets into a full block. The next course waits until the wet soil sets.',CARVE:'A worker cuts into the adjacent soil from a connected passage. The new channel gives the next builder a foothold.',RESHAPE:'Change the piece in place so the structure above stays supported. Its new form is '+({TUNNEL:'a tunnel block',WALL:'packed soil',RAMP:'a ramp',SPIRE:'a tapered spire',MOUTH:'a chimney mouth',CAP:'the cap'}[row[3]])+'.',CLEAR:'The builder works from the side to remove a temporary core block. The open shaft now reaches one block higher.',PIECE:{RAMP:'A builder presses soil against a firm base to shape the outer slope. The worker stays within reach of the tunnel.',SPIRE:'The builder shapes a narrowing section from below. The central passage stays open through the new section.',MOUTH:'Place the chimney mouth from below. Its narrow neck ends this branch of the building route.',CAP:'The builder reaches the last spire section from below. A compact chimney fills the 13th block. The builder retreats down the same route.'}[row[3]]}[job]
 if(n===steps.length-2)text='A minor worker climbs into the newly carved tunnel, opens a small window overhead and presses a pellet into a ramp. She plugs the window before heading back.'
 if(job==='PIECE'&&row[3]==='SPIRE'&&row[5]===4)text='The worker shapes the solid tip from below. This short branch ends here.'
 $('title').textContent=title;$('detail').textContent=text
 $('from').textContent=worker.join(', ');$('to').textContent=target.join(', ');$('label').textContent='STAGE '+stage+' / 13   •   '+job
 $('count').textContent=cells.length;$('tunnels').textContent=cells.filter(r=>r[3]==='TUNNEL').length
 $('slider').value=n+1;$('step').textContent=(n+1)+' / '+steps.length
 $('prev').disabled=!n;$('next').disabled=n===steps.length-1
 Array.from($('stages').children).forEach((b,i)=>b.setAttribute('aria-pressed',i+1===stage))
 for(let k of ['inside','cut','outer'])$(k).setAttribute('aria-pressed',mode===k)
 $('key').hidden=mode==='outer';$('key').style.display=mode==='outer'?'none':'flex'
 draw()
}
function draw(){
 let w=canvas.clientWidth,h=canvas.clientHeight,r=w/h,d=Math.min(1.6,devicePixelRatio)
 if(canvas.width!==Math.floor(w*d)||canvas.height!==Math.floor(h*d))renderer.setSize(w*d,h*d,false)
 let s=Math.max(span,14/r)*.5/zoom
 Object.assign(cam,{top:s,bottom:-s,left:-s*r,right:s*r})
 let center=focus*Math.cos(elev)
 cam.position.set(50*Math.sin(yaw)*Math.cos(elev),center+50*Math.sin(elev),50*Math.cos(yaw)*Math.cos(elev));cam.lookAt(0,center,0);cam.updateProjectionMatrix();renderer.render(scene,cam)
}
function stop(){clearInterval(interval);interval=0;$('play').textContent='Play'}
function go(i){stop();n=Math.max(0,Math.min(i,steps.length-1));model()}
function play(){if(interval)return stop();if(n===steps.length-1)go(0);$('play').textContent='Pause';interval=setInterval(()=>{n++;model();if(n>=steps.length-1)stop()},1000/+$('speed').value)}
function btn(where,label,i){let b=document.createElement('button');b.textContent=label;b.onclick=()=>go(i);$(where).append(b)}
async function init(){
 const loader=new T.TextureLoader()
 for(let url of textures){let t=await loader.loadAsync(url);t.magFilter=T.NearestFilter;t.minFilter=T.NearestMipmapLinearFilter;t.colorSpace=T.SRGBColorSpace;mats.push(new T.MeshLambertMaterial({map:t}))}
 for(let i=0;i<13;i++)btn('stages',i+1,(first[i+1]??steps.length)-1)
 for(let [label,i] of [['First wall',0],['Carve',8],['Shaft',steps.findIndex(s=>s.job==='CLEAR')],['Buttress',steps.length-2],['Tip',steps.length-1]])btn('jump',label,i)
 $('slider').max=steps.length;$('slider').oninput=e=>go(+e.target.value-1)
 $('play').onclick=play;$('prev').onclick=()=>go(n-1);$('next').onclick=()=>go(n+1);$('start').onclick=()=>go(0)
 $('speed').onchange=()=>{if(interval){stop();play()}}
 for(let k of ['inside','cut','outer'])$(k).onclick=()=>{mode=k;if(k==='cut')yaw=.14;model()}
 $('reset').onclick=()=>{yaw=.56;elev=.34;zoom=1;draw()}
 let drag
 canvas.onpointerdown=e=>{canvas.setPointerCapture(e.pointerId);drag=[e.clientX,e.clientY]}
 canvas.onlostpointercapture=()=>drag=null
 canvas.onpointermove=e=>{if(!drag)return;yaw-=(e.clientX-drag[0])*.011;elev=Math.min(1.48,Math.max(.03,elev+(e.clientY-drag[1])*.005));drag=[e.clientX,e.clientY];draw()}
 canvas.onwheel=e=>{e.preventDefault();zoom=Math.min(2.6,Math.max(.65,zoom-e.deltaY*.001));draw()}
 window.onresize=draw
 window.onkeydown=e=>{if(e.target.matches('select,input'))return;if(e.key==='ArrowLeft')go(n-1);if(e.key==='ArrowRight')go(n+1)}
 model();document.body.dataset.ready='yes'
}
init()

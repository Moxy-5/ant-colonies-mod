const fs=require('fs'),p=require('path')
const read=f=>fs.readFileSync(p.join(__dirname,f),'utf8')
const lines=f=>read(f).trim().split(/\r?\n/).map(l=>l.trim().split(/\s+/).map(v=>isNaN(+v)?v:+v))
const stages=lines('construction.stages'),events=lines('construction.trace')
let material=new Map(),targets,steps=[],first=[],state=[],deltas=[[0,-1,0],[0,1,0],[1,0,0],[-1,0,0],[0,0,1],[0,0,-1]]
function route(goal){
 const paths=new Map([['0,-1,0',[[0,-1,0]]]])
 function kind(k){return material.get(k)?.[3]??(targets.get(k)?.[3]==='OPEN'||k==='0,-1,0'?'OPEN':'')}
 function accepts(a,dy){return a==='TUNNEL'||a==='OPEN'||a==='SPIRE'&&dy!==0||a==='MOUTH'&&dy===-1}
 for(let [k,path] of paths){
  if(k===goal.join())return path
  const a=kind(k),[x,y,z]=path.at(-1)
  for(let [u,v,w] of deltas){
   let q=[x+u,y+v,z+w],b=kind(q.join())
   if(paths.has(q.join())||!accepts(a,v)||!accepts(b,-v))continue
   if(a==='OPEN'&&!['OPEN','TUNNEL'].includes(b)||b==='OPEN'&&!['OPEN','TUNNEL'].includes(a))continue
   if(b==='OPEN'&&q[1]>0&&!deltas.some(d=>material.has(d.map((n,j)=>q[j]+n).join())))continue
   paths.set(q.join(),path.concat([q]))
  }
 }
 throw Error('No path to '+goal+' at '+steps.length)
}
for(let [stage,job,...args] of events){
 if(job==='BEGIN'){
  targets=new Map(stages.filter(a=>a[0]===stage).map(a=>[a.slice(1,4).join(),a.slice(1)]))
  const kept=new Set()
  for(let i=0;i<args.length;i+=3)kept.add(args.slice(i,i+3).join())
  for(let [key,row] of material)if(!kept.has(key))material.delete(key)
  else row[4]=targets.get(key)?.[4]??row[4]
  first.push(steps.length);state.push(Array.from(material.values(),r=>r.slice()))
  continue
 }
 let row=args.slice(3),key=row.slice(0,3).join(),path=route(args.slice(0,3))
 if(job==='CLEAR')material.delete(key);else material.set(key,row.slice())
 steps.push({stage,job,path,row})
}
console.log('Verified paths',steps.length,'stage starts',first,'final cells',material.size)
let missing=[...targets].filter(([k,r])=>r[3]!=='OPEN'&&!material.has(k))
console.log('missing',missing.length,'extra',[...material].filter(([k])=>!targets.has(k)).length)
const textures=['setting','dry','old','fresh'].map(n=>'data:image/png;base64,'+fs.readFileSync(p.resolve(__dirname,'../../../../savanna/src/main/resources/assets/antcolonies/textures/block/termite_mound_'+n+'_side.png')).toString('base64'))
const js=require('esbuild').buildSync({entryPoints:[p.join(__dirname,'inside.mjs')],nodePaths:require.resolve.paths('three'),bundle:true,minify:true,write:false,define:{DATA:JSON.stringify({first,steps,state,textures})}}).outputFiles[0].text
const lic=fs.readFileSync(p.join(p.dirname(require.resolve('three')),'../LICENSE'),'utf8')
fs.writeFileSync(p.join(__dirname,'../Inside-cathedral.html'),read('inside.txt').replace('APPHERE',()=>js.replaceAll('</script','<\\/script'))+'<!--'+lic+'-->')

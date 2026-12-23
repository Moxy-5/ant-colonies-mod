// Dusk: most of the hanging ants go out to raid (ACTS.dusk; tools/driver_ants_curtain_dusk.py makes the film; what the scenes share is antKit in driver_ants_curtain_drop.js).
// a.t: seconds of the film, a.n: how many ants hang there at first. Each one who goes has a way of her own, found on the faces of the cubes at the moment she leaves:
// up the outside of those who hold her, over the roof, down a wall, over the floor and out through the opening. How they walk on it (behind one another, side by side,
// nobody through anybody) is a small simulation with a fixed step and fixed dice, written down 30 times a second, so that any moment can be drawn alone.
const makeDusk=()=>{
const STEP=1/60,REC=1/30,END=25.2;
// --- the opening low in the left wall: two cubes wide (three at the mouth), one high, with a taller corner; it bends away into the dark
const GONE=(()=>{const g=new Set();let i0=-3;while(!solid(i0,0,2)&&i0>-14)i0--;for(let n=-1;n<7;n++)for(const k of [2,3])g.add([i0-n,0,k+(n>4?1:0)].join());for(const n of [-1,0,1])g.add([i0-n,0,1].join());g.add([i0,1,2].join());g.add([i0-1,1,2].join());g.add([i0+1,1,2].join());
 for(const c of g)if(!solid(...c.split(',').map(Number)))g.delete(c);g.x=(i0+1)/4;return g;})();
const MX=GONE.x,MZ=.72;                                 // the opening: where the wall is, its middle
const soil=(i,j,k)=>solid(i,j,k)&&!GONE.has(i+','+j+','+k);
const {UP,clamp,soft,lerp,wrap,ID,drawIn,rope,groundAt,stepOff,inQueen,inHer,outOfHer,low,holdsNow,onAir,claw,pid,KS,yawOf,flat,frameQ,QY,QP,queenGap,ringAt,heapGap,inSoil,surface,wallWith,shades,SH,shadow,queenShadow}=antKit(soil);
const v0=new V3(),v1=new V3(),v2=new V3(),v3=new V3(),q0=new Q4(),q1=new Q4(),q2=new Q4();
// the line of the column on the floor, from the right wall round the front of the queen to the opening
const TR=[[1.95,.55],[1.5,.80],[.95,.93],[.3,.97],[-.4,.95],[-1.05,.86],[-1.6,.78],[MX,MZ],[MX-1.3,MZ]];
const TF=[[-1.68,1.3],[-1.62,1.05],[-1.72,.85],[MX,MZ]],TL=[[-1.7,-.75],[-1.42,-.35],[-1.36,.1],[-1.45,.5],[-1.68,.72],[MX,MZ]];                // and from the left wall
const trunk=(x,z,T=TR)=>{let b=9;for(let i=1;i<T.length;i++){const [a,c]=T[i-1],[e,f]=T[i],k=clamp(((x-a)*(e-a)+(z-c)*(f-c))/((e-a)**2+(f-c)**2));b=Math.min(b,Math.hypot(a+(e-a)*k-x,c+(f-c)*k-z));}return b;};
const trunkZ=x=>{for(let i=1;i<TR.length;i++)if(x>=TR[i][0])return lerp(TR[i][1],TR[i-1][1],(x-TR[i][0])/(TR[i-1][0]-TR[i][0]));return MZ;};
// where soldiers stand beside it: [x, side (1: towards us), how they face, from the first moment on?]
const POSTS=[[-1.16,1,.35,1],[-1.05,-1,.9,1],[-.70,1,-.5,1],[-.28,1,.3],[.12,1,-.3],[.52,1,.25],[.92,1,-.2],[1.30,1,.4],[.68,-1,-.4],[1.42,-1,.3]].map(([x,s,f,now])=>{const z=trunkZ(x)+s*.27;return {x,z,yaw:(s>0?Math.PI:0)+f,now:!!now,free:!now};});

function plan(n){const R=seeded(8191),N=Math.min(n,SL.length),A=[];
 for(let i=0;i<N;i++){const o=SL[i],s=o.alone&&N<=o.alone[1]?{...o,pose:o.alone[0]}:o;A.push({i,s,size:s.size,K:KS[s.size],back:new V3(0,1,0).applyQuaternion(s.q),holds:s.holds.filter(h=>h<i),on:0,r:R(),r2:R(),r3:R()});}
 // who stays: the grubs, those they hang on, and some more of the first at the roof
 const keep=a=>{if(a.stay)return;a.stay=true;a.holds.forEach(h=>keep(A[h]));};for(const a of A)if(a.size==='grub')keep(a);
 let c=A.filter(a=>a.stay).length;for(const a of A){if(c>=124)break;if(!a.stay&&a.holds.every(h=>A[h].stay)&&a.s.p.y>1.7){a.stay=true;c++;}}
 // who goes when: the last to come and the lowest first, nobody while somebody still hangs on her
 for(const a of A)for(const h of a.holds)A[h].on++;
 const go=A.filter(a=>!a.stay),yr=[...go].sort((a,b)=>a.s.p.y-b.s.p.y);yr.forEach((a,k)=>a.yr=k/go.length);go.forEach((a,k)=>a.score=.55*(1-k/go.length)+.45*a.yr+.16*a.r-(a.size==='soldier'?.25:0));
 const left=go.map(()=>0),L=[],open=go.filter(a=>!a.on),on=new Map(A.map(a=>[a.i,a.on]));
 while(open.length){let b=0;for(let i=1;i<open.length;i++)if(open[i].score<open[b].score)b=i;const a=open.splice(b,1)[0];L.push(a);for(const h of a.holds){on.set(h,on.get(h)-1);if(!on.get(h)&&!A[h].stay)open.push(A[h]);}}
 // the timetable: a few, then more and more, then streams, then the last
 const pace=t=>t<.4?0:t<3.4?lerp(5,42,soft((t-.4)/3)):t<8.5?42:t<11?lerp(42,8,(t-8.5)/2.5):5;let sum=0;for(let t=0;t<13;t+=.02)sum+=pace(t)*.02;
 let t=0,got=0;const f=Math.min(1.2,L.length/sum);L.forEach((a,k)=>{while(got<k+.5&&t<13){got+=pace(t)*.02*f;t+=.02;}a.due=got<k?99:t;});  // (more cannot get out through one opening: of a big curtain only the first ones go in the time)
 L.forEach((a,k)=>{a.k=k/L.length;});return {A,L,N,R};}

let G=null;
function ways(){if(G)return G;G=surface();const roofN=n=>n.y<-.5,wallN=n=>Math.abs(n.y)<.5;
 const top=SL.slice(0,500).filter(s=>s.p.y>1.84&&s.size!=='grub').map(s=>s.p),crowd=new Map();
 const dear=(p,n)=>{if(roofN(n)){const k=Math.round(p.x*16)+','+Math.round(p.z*16);let c=crowd.get(k);if(c===undefined){c=0;for(const o of top)if(Math.hypot(o.x-p.x,o.z-p.z)<.09)c++;crowd.set(k,c);}return 1+Math.min(3,c)*.9;}return 1;};
 const floorish=(s,z)=>(p,n)=>n.y>.5?1+(s<0&&p.z<-.3?.6:3)*Math.min(1,trunk(p.x,p.z,s<0?z>1?TF:TL:TR)/.32):1.6;
 const lintel=p=>p.x<MX+.03&&p.y>.13&&p.z>.3&&p.z<1.2||p.x<MX-.02&&p.y>.13;
 const goal=G.nearest(MX-1.05,0,MZ+.1,n=>n.y>.5);
 G.gates=[[-1.9,1.05,-.85,-1],[-1.95,1.05,-.50,-1],[-1.95,1.05,-.12,-1],[-1.74,1.05,1.16,-1],[1.9,1.05,-.35,1],[1.95,1.05,.12,1],[1.9,1.05,.62,1]].map(([x,y,z,s])=>{const g=G.nearest(x,y,z,wallN);return {g,s,down:G.field(goal,g%97,p=>p.y>1.32||lintel(p)||s<0&&p.x>MX-.01&&p.y>.02&&(z<1?p.z>-.28+Math.max(0,p.y-.5)*.6&&p.z<1.5:p.z<1.08)&&p.x<-1.4,floorish(s,z)),to:G.field(g,g%89,p=>p.y<.6,dear)};});
 G.roofN=roofN;return G;}

const evenly=(P,Nn,W,ds)=>{const p2=[P[0].clone()],n2=[Nn[0].clone()],w2=[W[0]];let rest=ds;for(let i=1;i<P.length;i++){const L=P[i].distanceTo(P[i-1]);let at=rest;while(at<=L){const k=at/L;p2.push(P[i-1].clone().lerp(P[i],k));n2.push(Nn[i-1].clone().lerp(Nn[i],k));w2.push(lerp(W[i-1],W[i],k));at+=ds;}rest=at-L;}return [p2,n2,w2];};
const blur=(L,r)=>L.map((x,i)=>{if(i===0||i===L.length-1)return x.clone();const m=Math.min(r,i,L.length-1-i),o=new V3();for(let j=-m;j<=m;j++)o.add(L[i+j]);return o.multiplyScalar(1/(2*m+1));});
const DS=.03;
/** Her whole way: P places every DS, Nn which way her back is, W how far it hangs (1: on the rope, 0: on the soil), Q her turn, S the way to the side, lo and hi how far she may go aside there. */
function way(a,gate,post,things,there,every){const K=a.K,qz=v=>Math.round(v/.12)*.12;if(a.low)return offWay(a,gate);const {line,out}=rope(a.s,a.i,a.back,there,every),top=line[line.length-1]||a.s.p,anc=G.nearest(qz(top.x+out.x*.05),2,qz(top.z+out.z*.05),G.roofN);
 let idx=[...G.walk(anc,gate.to),...G.walk(gate.g,gate.down).slice(1)];if(gate.to[anc]>1e8)return null;
 return pave(a,idx,post,things,[a.s.p.clone(),...line],[a.back.clone(),...line.map(()=>out)],[1,...line.map(()=>1)]);}
/** From a place on the queen's back or just over the floor: off her side and into the column. */
function offWay(a,gate){const o=stepOff(a.s.p),e=o.P[o.P.length-1],n=G.nearest(e.x,0,e.z,v=>v.y>.5);if(gate.down[n]>1e8)return null;return pave(a,G.walk(n,gate.down),null,[],o.P,o.N,o.P.map((p,i)=>i<3?.5:0));}
function pave(a,idx,post,things,P0,N0,W0){const K=a.K;
 for(let i=0;i<idx.length;i++)for(let j=Math.min(idx.length-1,i+16);j>i+1;j--)if(G.P[idx[i]].distanceTo(G.P[idx[j]])<.095){idx.splice(i+1,j-i-1);break;}
 let cut=[];if(post){let b=-1,bd=.45;idx.forEach((n,i)=>{const p=G.P[n];if(p.y>.01)return;const d=Math.hypot(p.x-post.x-(p.x>-1?.16:0),p.z-post.z);if(d<bd){bd=d;b=i;}});if(b<0)return null;idx=idx.slice(0,b);const p=new V3(post.x,0,post.z);for(let k=1;k<=6;k++)cut.push(G.P[idx[b-1]].clone().lerp(p,k/6));}
 let P=[...P0,...idx.map(n=>G.P[n].clone()),...cut],Nn=[...N0,...idx.map(n=>G.Nn[n].clone()),...cut.map(()=>UP)],W=[...W0,...idx.map(()=>0),...cut.map(()=>0)];
 [P,Nn,W]=evenly(P,Nn,W,DS);const wr=Math.max(2,Math.round(K.hl/DS*.7));P=blur(blur(P,3),2);Nn=blur(blur(Nn,wr),2);Nn.forEach(n=>n.normalize());
 // on the roof among the hanging ones she goes over them, not through them
 const over=P.map((p,i)=>{if(p.y<1.86||Nn[i].y>-.6)return 0;let m=0;for(const h of things)if(h.i!==a.i&&h.p.y>1.86&&Math.hypot(h.p.x-p.x,h.p.z-p.z)<.075)m=Math.max(m,2.04-h.p.y);return Math.min(.10,m);});
 const lift=P.map((p,i)=>{if(W[i]>.6&&!a.low)return 0;const h=v0.subVectors(P[Math.min(P.length-1,i+1)],P[Math.max(0,i-1)]).normalize().clone();let l=0;for(;l<.14;l+=.006){let ok=true;for(const e of [-.85,-.4,0,.4,.85]){v1.copy(p).addScaledVector(h,e*K.hl).addScaledVector(Nn[i],l+.004);if(inSoil(v1)||a.low&&inQueen(v1)){ok=false;break;}}if(ok)break;}return l;});
 for(let i=0;i<P.length;i++){let s=0,o=0,m=0;for(let j=-3;j<=3;j++){if(Math.abs(j)<3)s=Math.max(s,(lift[i+j]||0)*(1-Math.abs(j)*.2));o+=over[i+j]||0;m++;}P[i].addScaledVector(Nn[i],s+o/m);}
 {const q=blur(P,2);for(let i=1;i<P.length-1;i++)P[i].copy(q[i]);}
 [P,Nn,W]=evenly(P,Nn,W,DS);const n=P.length;W=W.map((w,i)=>{let s=0,m=0;for(let j=-4;j<=4;j++)if(W[i+j]!==undefined){s+=W[i+j];m++;}return s/m;});
 const H=P.map((p,i)=>{const w=Math.max(1,Math.min(3,n-1-i,i)),h=new V3().subVectors(P[Math.min(n-1,i+w)],P[Math.max(0,i-w)]);if(h.lengthSq()<1e-10)h.set(0,1,0);return h.normalize();});
 let Q=P.map((p,i)=>frameQ(H[i],Nn[i],new Q4()));for(let i=1;i<n;i++)if(Q[i].dot(Q[i-1])<0){const q=Q[i];q.set(-q.x,-q.y,-q.z,-q.w);}
 for(let k=0;k<2;k++)Q=Q.map((q,i)=>{const o=new Q4(0,0,0,0);for(let j=-3;j<=3;j++){const e=Q[clamp(i+j,0,n-1)];o.x+=e.x;o.y+=e.y;o.z+=e.z;o.w+=e.w;}return o.normalize();});
 const S=Q.map(q=>new V3(1,0,0).applyQuaternion(q)),nn=Q.map(q=>new V3(0,1,0).applyQuaternion(q));
 const room=(i,s)=>{if(W[i]>.05)return .02;let e=0;for(;e<.23;e+=.02){v1.copy(P[i]).addScaledVector(S[i],s*(e+.03));if(inSoil(v2.copy(v1).addScaledVector(nn[i],.02))||!inSoil(v2.copy(v1).addScaledVector(nn[i],-.05)))break;if(P[i].y<.06&&(queenGap(v1.x,v1.z,{})<.03||heapGap(v1.x,v1.z)<.04))break;}return e;};
 let lo=P.map((p,i)=>-room(i,-1)),hi=P.map((p,i)=>room(i,1));lo=lo.map((v,i)=>Math.max(...lo.slice(Math.max(0,i-2),i+3)));hi=hi.map((v,i)=>Math.min(...hi.slice(Math.max(0,i-2),i+3)));
 return {P,Nn:nn,W,Q,S,lo,hi,L:(n-1)*DS};}

const F=14;                                             // numbers for each ant and picture: place 3, turn 4, pose, its time, second pose, its time, share, light, shadow
const WIDE={small:.016,medium:.024,soldier:.037};
function run(n,end=END){const {A,L,N,R}=plan(n);ways();const frames=Math.ceil(end/REC)+1,rec=new Float32Array(frames*N*F).fill(-1),posts=POSTS.map(p=>({...p}));
 const things=()=>[...A.filter(a=>!a.st).map(a=>({p:a.s.p,i:a.i})),...D.roots.flatMap(q=>[0,.5,1].map(k=>({p:new V3(...q.from).lerp(v0.set(...q.to),k),i:-1})))];
 const every=A.map(a=>a.i),on=A.map(a=>a.on),still=posts.filter(p=>p.now).map(p=>({K:KS.soldier,size:'soldier',pos:new V3(p.x,0,p.z),h:new V3(-Math.sin(p.yaw),0,-Math.cos(p.yaw)),v:0,W:0,still:true}));
 for(const m of NURSES)still.push({K:KS[m.size],size:m.size,pos:m.p.clone(),h:new V3(-Math.sin(m.yaw),0,-Math.cos(m.yaw)),v:0,W:0,still:true});
 const walkers=[];let steps=0,left=[...L];
 const place=(a)=>{const w=a.way,x=clamp(a.x/DS,0,w.P.length-1.001),i=Math.floor(x),k=x-i;a.pos.copy(w.P[i]).lerp(w.P[i+1],k);a.q.copy(w.Q[i]).slerp(w.Q[i+1],k);a.W=lerp(w.W[i],w.W[i+1],k);a.side.copy(w.S[i]).lerp(w.S[i+1],k).normalize();a.nn.copy(w.Nn[i]).lerp(w.Nn[i+1],k).normalize();
  a.lo=lerp(w.lo[i],w.lo[i+1],k);a.hi=lerp(w.hi[i],w.hi[i+1],k);a.h.set(0,0,-1).applyQuaternion(a.q);a.pos.addScaledVector(a.side,a.d).addScaledVector(a.nn,a.z);};
 for(let s=0;s<=end/STEP;s++){const t=s*STEP;
  // who lets go now
  for(let e=0;e<left.length&&e<60;e++){const a=left[e];if(a.due>t||t>19)break;if(on[a.i]>0)continue;a.late=a.late??t;if(t-a.late<1.5&&walkers.some(b=>b.W>.3&&b!==a&&b.pos.distanceTo(a.s.p)<.12))continue;
   let post=null;const right=(a.k<.58||low(a.s.p))&&(a.s.p.x+(a.r2-.5)*.7>.02+a.k*.25),gs=G.gates.filter(g=>g.s===(right?1:-1));
   if(a.size==='soldier'){const c=posts.filter(p=>p.free&&(right||p.x<-9));if(c.length)post=c.sort((p,q)=>Math.abs(p.x-(right?.5:-1.2))-Math.abs(q.x-(right?.5:-1.2)))[0];}
   const th=things();let w=null;const there=h=>!!A[h]&&!A[h].out;a.low=low(a.s.p);if(a.low)post=null;const zt=a.s.p.z*1.1+lerp(-1.05,1.65,a.r3),pick=[...gs].sort((x,y)=>Math.abs(G.P[x.g].z-zt)-Math.abs(G.P[y.g].z-zt));
   for(const g of pick){w=way(a,g,post,th,there,every);if(!w&&post){w=way(a,g,null,th,there,every);if(w)post=null;}if(w){a.lane=g.s>0?0:G.P[g.g].z>1?-.15:.13;break;}}
   if(!w){a.lost=true;left.splice(e--,1);continue;}
   if(post)post.free=false;Object.assign(a,{way:w,post,st:'wake',t0:t,x:0,d:0,dv:0,d0:(R()+R()-1)*.15,v:0,vm:({small:.66,medium:.80,soldier:.72})[a.size]*(.9+.2*a.r),ph:a.r*3,pc:a.r*3,pos:new V3(),q:new Q4(),side:new V3(),nn:new V3(),h:new V3(),W:1,wait:0,z:0,lay:0});
   place(a);q0.copy(a.s.q);const ang=q0.angleTo(a.q);a.turn=.22+.60*ang/Math.PI;a.fall=0;if(a.low){const h=a.s.p.y-a.way.P[0].y;if(h>.05){a.fall=Math.sqrt(2*h/8.2);a.turn=a.fall+.02;}else a.turn=Math.max(.3,a.turn);}a.rel=a.q.clone().invert().multiply(q0);if(a.rel.w<0)a.rel.set(-a.rel.x,-a.rel.y,-a.rel.z,-a.rel.w);a.ang=ang;walkers.push(a);left.splice(e--,1);}
  // how they walk
  const hash=new Map(),key=(x,y,z)=>x*73856093^y*19349663^z*83492791,C=.24,all=walkers.concat(still);for(const b of all){b.cx=Math.floor(b.pos.x/C);b.cy=Math.floor(b.pos.y/C);b.cz=Math.floor(b.pos.z/C);const k=key(b.cx,b.cy,b.cz);let l=hash.get(k);if(!l)hash.set(k,l=[]);l.push(b);}
  for(const a of walkers){if(a.st==='post')continue;let vt=a.vm*lerp(1,.66,a.W),push=0,sup=0;
   if(a.st==='wake'){const u=(t-a.t0-.24)/a.turn;if(u<.08||a.fall)vt=0;else vt*=.55;if(u>=1){a.st='go';}}
   for(let i=-1;i<2;i++)for(let j=-1;j<2;j++)for(let k=-1;k<2;k++){const l=hash.get(key(a.cx+i,a.cy+j,a.cz+k));if(l)for(const b of l){if(b===a||b.pos.x<MX-.3)continue;v0.subVectors(b.pos,a.pos);const u=v0.dot(a.nn)+a.z-(b.z||0);if(Math.abs(u)>.075)continue;const f=v0.dot(a.h),lat=v0.dot(a.side),along=Math.abs(b.h.dot(a.h)),bl=lerp(WIDE[b.size],b.K.hl*.8,along),bw=lerp(b.K.hl*.8,WIDE[b.size],along),len=a.K.hl*.76+bl,wid=WIDE[a.size]+bw;
     if((b.lay||0)!==a.lay){if(a.lay&&!b.lay&&!b.still)sup=Math.max(sup,b.K.th*soft((len+.05-Math.abs(f))/.07)*soft((wid+.035-Math.abs(lat))/.035));continue;}
     if(Math.abs(f)<len+.03&&Math.abs(lat)<wid*1.25){const s=lat===0?(a.i<(b.i??-1)?1:-1):Math.sign(lat);push-=s*(wid*1.25-Math.abs(lat))*(1.25-Math.abs(f)/(len+.03))*(b.still?16:11);}
     if(f>.25*len&&f<len+.10&&Math.abs(lat)<wid*.92){const vb=b.v*b.h.dot(a.h);vt=Math.min(vt,Math.max(b.still?.2:0,vb+(f-len-.005)*6));}}}
   if(!a.lay&&a.st==='go'&&a.W<.03&&!a.post&&vt<a.vm*.75&&a.pos.x>MX-.1){a.tight=(a.tight||0)+STEP;if(a.tight>.04+.12*a.r){a.lay=1;a.tight=0;a.free=0;}}else if(!a.lay)a.tight=Math.max(0,(a.tight||0)-STEP*.5);
   if(a.lay){if(sup<.008){a.free+=STEP;if(a.free>.12){a.lay=0;}}else a.free=0;}
   {const zt=a.lay?sup:0;a.vz=(a.vz||0)+((zt-a.z)*196-2*14*(a.vz||0))*STEP;a.z=Math.max(0,a.z+a.vz*STEP);}
   if(a.st==='go'){if(vt<a.vm*.15){a.wait+=STEP;if(a.wait>.7)vt=a.vm*.35;if(a.wait>1.2)a.wait=0;}else a.wait=Math.max(0,a.wait-STEP);}
   a.v+=clamp(vt-a.v,-6*STEP,2.4*STEP);if(a.post){const r=a.way.L-a.x;a.v=Math.min(a.v,.12+r*3);}
   const w=a.W>.05?0:lerp(a.d0*Math.min(1,a.x/.5)*(a.pos.y<.1?1.3:.9),a.lane+a.d0*.45,a.pos.y<.1&&!a.post?soft((-1.25-a.pos.x)/.35):0)+.02*Math.sin(t*1.7+a.r*20),dv=clamp(push+(w-a.d)*1.6,-.30,.30)*clamp(a.v/.3,.15,1);a.dv+=clamp(dv-a.dv,-3*STEP,3*STEP);a.d+=a.dv*STEP;if(a.d<a.lo){a.d+=Math.min(a.lo-a.d,.4*STEP);a.dv=Math.max(0,a.dv);}if(a.d>a.hi){a.d-=Math.min(a.d-a.hi,.4*STEP);a.dv=Math.min(0,a.dv);}
   a.x+=a.v*STEP;const go=Math.hypot(a.v,a.dv)*STEP;a.ph+=go/a.K.fast;a.pc+=go/a.K.climb;
   if(a.st==='wake')a.pc+=STEP*a.ang/a.turn*.22;
   if(!a.out&&(a.x>.085||a.st!=='wake')){a.out=true;a.tout=t;for(const h of a.holds)on[h]--;}  // (only now may those let go who held her)
   if(a.post&&a.x>=a.way.L-.012){a.st='post';a.ta=t;a.x=a.way.L-.012;}
   place(a);a.yo=lerp(a.yo||0,clamp(Math.atan2(-a.dv,Math.max(.2,a.v)),-.6,.6)*(a.st==='go'?1:0),.15);}
  for(let i=walkers.length-1;i>=0;i--){const a=walkers[i];if(a.pos.x<MX-.66||!a.post&&a.x>=a.way.L-.05){a.st='gone';walkers.splice(i,1);}}
  if(s%2)continue;const f=s/2;if(f>=frames)break;
  for(const a of walkers){const o=(f*N+a.i)*F,run=a.size==='soldier'?'walk_open':'walk_fast';let p1=run,t1=a.ph*POSE[a.size][run].T,p2='climb',t2=a.pc*.48,mx=soft(a.W),dark=1-soft(a.W*1.5);q1.copy(a.q);v3.copy(a.pos);
   if(a.yo)q1.multiply(q0.setFromAxisAngle(UP,a.yo));
   if(a.low&&a.st==='wake'){const w=clamp((t-a.t0-.24)/a.turn);carried(a.s.p,t,v3);const y=v3.y;v3.lerp(a.pos,a.fall?w:soft(w));if(a.fall)v3.y=lerp(y,a.pos.y,w*w);dark=soft(w);}
   if(a.st==='wake'){const w=t-a.t0,u=soft((w-.24)/a.turn);q1.copy(a.q).multiply(q0.copy(a.rel).slerp(q2,u));if(w<.24){p1=a.s.pose;t1=t+a.s.phase*POSE[a.size][p1].T;p2='let_go';t2=w*.9;mx=.55*soft(w/.24);}else{const k=soft((w-.24)/.26);p1=a.fall?'fall':a.low?run:'climb';t1=a.fall?w:a.low?a.ph*POSE[a.size][run].T:a.pc*.48;if(a.low)mx=0;else if(k<1){p1='let_go';t1=.216;p2='climb';t2=a.pc*.48;if(w<.40){p1=a.s.pose;t1=t+a.s.phase*POSE[a.size][p1].T;}mx=k;}else{p2='climb';mx=0;}}}
   if(a.fall&&a.st==='go'){const w=t-a.t0-.24-a.turn;if(w<.5){p2='land';t2=.05+w*1.1;mx=1-soft((w-.12)/.38);}}
   if(a.st==='post'){const w=t-a.ta,e=wrap(a.post.yaw-yawOf(a.h.x,a.h.z)),T=.35+.5*Math.abs(e)/Math.PI,k=soft(w/T);flat(yawOf(a.h.x,a.h.z)+e*k,q1);p2='guard_hold';t2=t+a.r*9;mx=soft((w-T+.25)/.35);t1+=Math.abs(e)*k*.09;if(w>T+.3){p1='guard_hold';t1=t2;mx=0;}dark=1;}
   if(a.W>0&&!a.low){carried(a.pos,t,v2);v3.lerp(v2,a.W);}
   if(a.low&&t<a.t0+3){a.shy=lerp(a.shy||0,outOfHer(v3,q1,a.K),.3);if(a.shy>.0005)v3.addScaledVector(v0.set(0,1,0).applyQuaternion(q1),a.shy);}
   const dim=clamp((v3.x-(MX-.62))/.55),op=lerp(-.66,1,soft(dim));rec.set([v3.x,v3.y,v3.z,q1.x,q1.y,q1.z,q1.w,pid(p1),t1,mx>0?pid(p2):-1,t2,mx,op,dark],o);}}
 const S={A,L,N,rec,frames,posts};S.in_=drawIn(0,frames-1,f=>nowAt(S,f*REC));for(const [i,e] of S.in_)e.s.forEach((v,k)=>{if(!v)return;const o=((k+e.f0)*N+i)*F;rec[o]+=v.x;rec[o+1]+=v.y;rec[o+2]+=v.z;});
 return {A,L,N,rec,frames,posts,in_:S.in_,count:t=>{let c=0;for(const a of A)if(!a.st||a.t0>t)c++;return c;}};}

let sims={},EX=null;const sim=(n,end)=>{const k=n+(end?'/'+end:'');return sims[k]||(sims[k]=run(n,end));};
const FX=new T3.Group(),pa=new V3(),pb=new V3(),qa=new Q4(),qb=new Q4(),here2=new V3();
const SEATS=(()=>{const r=seeded(12),l=[];for(let i=0;i<9;i++){const u=(i+.5*r())/9,p=ringAt(u,.03+.03*r()),o={};queenGap(p[0],p[1],o);if(heapGap(...p)<.03||NURSES.some(m=>Math.hypot(m.p.x-p[0],m.p.z-p[1])<.1))continue;l.push({p:new V3(p[0],0,p[1]),yaw:yawOf(-o.x,-o.z)+(r()-.5)*.8,ph:r()});}return l;})();
function draw(a){const S=sim(Math.min(a.n||500,SL.length),a.end),t=a.t,{A,N,rec,frames}=S;
 if(!EX){scene.add(FX);EX=wallWith(GONE,(q,b,sh)=>sh*.9*Math.pow(clamp((q[0]/4-(MX-.62))/.62),1.6));EX.room.geometry.setDrawRange(0,EX.idx.length);shades(SL.length+120,FX);}
 SH.begin();const e=a.dusk??0;const fd=a.fade??1;U.warm.value.set(lerp(1,.83,e),lerp(.95,.90,e),lerp(.86,1.08,e)).multiplyScalar(fd);scene.background.setRGB(lerp(.07,.035,e)*fd,lerp(.047,.04,e)*fd,lerp(.03,.055,e)*fd);
 const x=clamp(t/REC,0,frames-1.0001),f=Math.floor(x),k=x-f,count=S.count(t);
 for(let i=0;i<N;i++){const s=A[i],o1=(f*N+i)*F,o2=((f+1)*N+i)*F;
  if(!s.st||t<s.t0||rec[o1+7]<0&&t<s.t0+.1){carried(s.s.p,t,here2);qa.copy(lean(s.s.p,t)).multiply(s.s.q);put(s.size,s.s.pose,t+s.s.phase*POSE[s.size][s.s.pose].T,here2,qa,openAt(s.s,Math.max(100,count)),1);continue;}
  if(rec[o1+7]<0||rec[o2+7]<0)continue;
  pa.set(rec[o1],rec[o1+1],rec[o1+2]).lerp(pb.set(rec[o2],rec[o2+1],rec[o2+2]),k);qa.set(rec[o1+3],rec[o1+4],rec[o1+5],rec[o1+6]).slerp(qb.set(rec[o2+3],rec[o2+4],rec[o2+5],rec[o2+6]),k);
  const same=rec[o1+7]===rec[o2+7]&&rec[o1+9]===rec[o2+9],o=k<.5?o1:o2,g=j=>same?lerp(rec[o1+j],rec[o2+j],k):rec[o+j],p2=rec[o+9];const op=lerp(rec[o1+12],rec[o2+12],k);
  const oh=openAt(s.s,Math.max(100,count)),lit=op>.99?lerp(oh,1,clamp((t-s.t0)/.6)):op;put(s.size,ID[rec[o+7]],g(8),pa,qa,lit,op,p2>=0?ID[p2]:null,g(10),p2>=0?g(11):0);shadow(pa,qa,s.K,rec[o+13]*Math.max(0,op));}
 roots(t);
 for(const p of S.posts)if(p.now){pa.set(p.x,0,p.z);put('soldier','guard_hold',t+p.x*7,pa,flat(p.yaw,qa),1,1);shadow(pa,qa,KS.soldier,1);}
 for(const b of BROOD)put('grub','curl',t+b.ph*5,b.p,FLAT(b.yaw),.8,.6);for(const m of [...NURSES,...SEATS]){const z=m.size||'small';put(z,'idle',t+m.ph*POSE[z].idle.T,m.p,FLAT(m.yaw),.9,1);shadow(m.p,FLAT(m.yaw),KS[z],1);}
 put('queen','idle',t,pa.set(QP[0],0,QP[1]),FLAT(QY),.95,1);queenShadow();SH.done();}
/** All who hang at time t, the roots, and those on their way. */
function nowAt(S,t){const {A,N,rec}=S,f=Math.min(S.frames-1,Math.round(t/REC)),holds=holdsNow(),walkers=[],p=new V3(),q=new Q4();for(let i=0;i<N;i++){const a=A[i],o=(f*N+i)*F,on=!a.st||t<a.t0;if(on){carried(a.s.p,t,p);q.copy(lean(a.s.p,t)).multiply(a.s.q);holds.add(p,q,a.size,i);continue;}
   if(rec[o+7]<0)continue;p.set(rec[o],rec[o+1],rec[o+2]);q.set(rec[o+3],rec[o+4],rec[o+5],rec[o+6]);if(t<(a.tout??99))holds.add(p,q,a.size,i);if(p.x>MX-.05&&!(a.st==='post'&&t>=a.ta)&&!(a.fall&&t<a.t0+.3+a.turn))walkers.push({i,size:a.size,p:p.clone(),q:q.clone(),x:+(t-a.t0).toFixed(2)});}
 for(const o of D.roots)holds.root(carried(v0.set(...o.from),t,new V3()),carried(v0.set(...o.to),t,new V3()),o.thick/2);return {holds,walkers};}
const air=(n,end)=>onAir(0,end||24.8,.1,t=>nowAt(sim(n,end),t));
const her=(n,end)=>inHer(0,end||24.8,.1,t=>nowAt(sim(n,end),t));
/** Numbers for the maker. */
function check(n){const S=sim(n),{A,L,N,rec,frames}=S,p=(l,k)=>{l.sort((x,y)=>x-y);return +(l[Math.floor(l.length*k)]||0).toFixed(3);};
 const out={hang:A.filter(a=>!a.st).length,lost:A.filter(a=>a.lost).length,go:L.length,first:Math.min(...L.filter(a=>a.st).map(a=>a.t0)),last:Math.max(...L.filter(a=>a.st).map(a=>a.t0)),posts:S.posts.filter(p=>!p.free).length,right:L.filter(a=>a.way&&a.way.P.some(p=>p.x>1.6)).length,
  held:L.filter(a=>a.st&&A.some(b=>b.holds.includes(a.i)&&(!b.st||b.t0>a.t0))).length,states:{},left:{},quick:[],soil:0,over:[]};
 for(const a of A)out.states[a.st||'hang']=(out.states[a.st||'hang']||0)+1;
 const h=new V3(),q=new Q4(),off=[],sd=[],sp=[];
 for(let f=1;f<frames;f++){let c=0;const near=[];for(let i=0;i<N;i++){const a=(f*N+i)*F,b=a-N*F;if(rec[a+7]<0)continue;c++;q.set(rec[a+3],rec[a+4],rec[a+5],rec[a+6]);h.set(0,1,0).applyQuaternion(q);if(inSoil(v1.set(rec[a],rec[a+1],rec[a+2]).addScaledVector(h,.012)))out.soil++;
   h.set(0,0,-1).applyQuaternion(q);if(f%15===0)near.push([rec[a],rec[a+1],rec[a+2],A[i].size,h.clone(),i,rec[a+11]>.5&&ID[rec[a+9]]==='climb'?1:0]);
   if(rec[b+7]<0)continue;const dx=rec[a]-rec[b],dy=rec[a+1]-rec[b+1],dz=rec[a+2]-rec[b+2],d=Math.hypot(dx,dy,dz);let dq=2*Math.acos(Math.min(1,Math.abs(rec[a+3]*rec[b+3]+rec[a+4]*rec[b+4]+rec[a+5]*rec[b+5]+rec[a+6]*rec[b+6])))*57.3;if(d>.05||dq>16)out.quick.push([+(f*REC).toFixed(2),i,A[i].st,+d.toFixed(3),Math.round(dq)]);
   if(ID[rec[a+7]].startsWith('walk')&&rec[a+11]<.05){const al=dx*h.x+dy*h.y+dz*h.z;sd.push(Math.sqrt(Math.max(0,d*d-al*al))/REC);off.push(Math.abs(al-(rec[a+8]-rec[b+8])/POSE[A[i].size][ID[rec[a+7]]].T*A[i].K.fast)/REC);sp.push(d/REC);}}
  if(f%60===0)out.left[f/30]=c;
  for(let i=0;i<near.length;i++)for(let j=0;j<i;j++){const x=near[i],y=near[j],d=Math.hypot(x[0]-y[0],x[1]-y[1],x[2]-y[2]);if(d<.5*(WIDE[x[3]]+WIDE[y[3]])+.004)out.over.push([+(f*REC).toFixed(1),x[5],y[5],+x[0].toFixed(2),+x[1].toFixed(2),x[6]]);}}
 out.overs=out.over.length;out.over=out.over.slice(0,12);out.quicks=out.quick.length;out.quick=out.quick.slice(0,16);out.feet={side:[p(sd,.5),p(sd,.9),p(sd,.99)],off:[p(off,.5),p(off,.9),p(off,.99)],speed:[p(sp,.1),p(sp,.5),p(sp,.9)]};return out;}
return {draw,check,air,her,sim,ways,TR,MX};};
let DUSK=null;
ACTS.dusk=a=>{DUSK=DUSK||makeDusk();DUSK.draw(a);};

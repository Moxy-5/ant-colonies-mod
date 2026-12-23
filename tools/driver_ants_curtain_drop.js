// What the big crowd scenes share (the drop here, the evening in driver_ants_curtain_dusk.js): how big the ants are, the queen and the brood as things to go round,
// the soil as a net to find ways on, the wall with an opening, soft shadows. soil(i,j,k): is that cube there in this scene.
const antKit=soil=>{
const v1=new V3(),v2=new V3(),v3=new V3(),UP=new V3(0,1,0),clamp=(v,a=0,b=1)=>Math.min(b,Math.max(a,v)),soft=k=>{k=clamp(k);return k*k*(3-2*k);},lerp=(a,b,k)=>a+(b-a)*k;
const wrap=a=>{while(a>Math.PI)a-=TAU;while(a<-Math.PI)a+=TAU;return a;};
const ID=[],NAME={};const pid=n=>NAME[n]??(NAME[n]=ID.push(n)-1);
// unit: blocks in a pixel; hl: half her length; th: how high her back is (who climbs on her stands there); r0, r1: her sides, and where a climber begins to rise
const KS={};for(const k of ['small','medium','soldier']){const u=KIND[k].unit;KS[k]={u,hl:(k==='soldier'?8.2:k==='medium'?7:5.6)*u,th:3.9*u,r0:2*u,r1:7*u,
 fast:(k==='small'?6.5:k==='medium'?7.7:6.2)*u,walk:(k==='small'?5.6:k==='medium'?7.3:6.2)*u,climb:3.2/.62*u,v:k==='small'?.60:k==='medium'?.78:.66};}
const yawOf=(x,z)=>Math.atan2(-x,-z),flat=(yaw,o=new Q4())=>o.setFromAxisAngle(UP,yaw);
const frameQ=(()=>{const x=new V3(),y=new V3(),z=new V3(),m=new M4();return (head,up,o)=>{z.copy(head).negate().normalize();y.copy(up).addScaledVector(z,-up.dot(z)).normalize();x.crossVectors(y,z);m.makeBasis(x,y,z);return o.setFromRotationMatrix(m);};})();

// --- the queen as something to stand on and to walk round
const QY=Math.PI*.5+.18,QP=[0,.05],QT=[Math.sin(QY),Math.cos(QY)];                    // QT: from her head to her tail
const QW=[[-.66,.06,.12],[-.56,.11,.20],[-.42,.08,.19],[-.25,.08,.19],[-.17,.13,.25],[0,.155,.28],[.32,.155,.275],[.55,.12,.23],[.68,.07,.16],[.76,.03,.1]];
function queenAt(x,z){const dx=x-QP[0],dz=z-QP[1],s=dx*QT[0]+dz*QT[1],d=dx*QT[1]-dz*QT[0];return [s,d];}
function queenBody(s){if(s<=QW[0][0])return QW[0];for(let i=1;i<QW.length;i++)if(s<=QW[i][0]){const a=QW[i-1],b=QW[i],k=(s-a[0])/(b[0]-a[0]);return [s,lerp(a[1],b[1],k),lerp(a[2],b[2],k)];}return QW[QW.length-1];}
function queenH(x,z){const [s,d]=queenAt(x,z);if(s<-.68||s>.78)return 0;const [,r,h]=queenBody(s),e=Math.min(1,Math.min(s+.68,.78-s)/.06),k=Math.abs(d)/r;return k>=1?0:h*Math.sqrt(1-k*k*k*k)*Math.sqrt(e);}
/** How far a place on the floor is from the room she takes up (her legs too), and the way out. */
function queenGap(x,z,o){const [s,d]=queenAt(x,z),c=clamp(s,-.50,.62),r=s<-.15?.23:.18;const ex=s-c,l=Math.hypot(ex,d)||1e-6;const a=ex/l,b=d/l;o.x=a*QT[0]+b*QT[1];o.z=a*QT[1]-b*QT[0];return l-r;}
/** A place on the ring round her: u once round, D from the room she takes up. */
function ringAt(u,D){const L=1.12,R=.2+D,per=2*L+TAU*R;let s=((u%1)+1)%1*per,a,b;
 if(s<L){a=-.5+s;b=R;}else if(s<L+Math.PI*R){const f=(s-L)/R;a=.62+Math.sin(f)*R;b=Math.cos(f)*R;}else if(s<2*L+Math.PI*R){a=.62-(s-L-Math.PI*R);b=-R;}else{const f=(s-2*L-Math.PI*R)/R;a=-.5-Math.sin(f)*R;b=-Math.cos(f)*R;}
 return [QP[0]+a*QT[0]+b*QT[1],QP[1]+a*QT[1]-b*QT[0]];}
function ringOf(x,z,D=.12){let best=0,bd=9e9;for(let i=0;i<72;i++){const p=ringAt(i/72,D),d=Math.hypot(p[0]-x,p[1]-z);if(d<bd){bd=d;best=i/72;}}return best;}

// --- the brood in little heaps on the floor and those who look after it (as in the other films)
const HEAPS=(()=>{const l=[];for(const b of BROOD){let h=l.find(h=>Math.hypot(h.x/h.n-b.p.x,h.z/h.n-b.p.z)<.32);if(!h)l.push(h={x:0,z:0,n:0});h.x+=b.p.x;h.z+=b.p.z;h.n++;}
 return l.map(h=>{const x=h.x/h.n,z=h.z/h.n;return {x,z,r:.05+Math.max(...BROOD.map(b=>Math.hypot(b.p.x-x,b.p.z-z)).filter(d=>d<.3))};});})();
const heapGap=(x,z)=>Math.min(9,...HEAPS.map(h=>Math.hypot(h.x-x,h.z-z)-h.r));
const heapH=(x,z)=>{let y=0;for(const b of BROOD){const d=Math.hypot(b.p.x-x,b.p.z-z);if(d<.07)y=Math.max(y,(b.p.y+.045)*soft((.07-d)/.03));}return y;};

const inSoil=p=>soil(Math.floor(p.x*4),Math.floor(p.y*4),Math.floor(p.z*4));

// --- the floor: how near the wall
const FL=(()=>{const s=1/16,x0=-3.4,z0=-1.9,nx=Math.round(6.8/s),nz=Math.round(6.6/s),d=new Float32Array(nx*nz).fill(9);
 for(let a=0;a<nx;a++)for(let b=0;b<nz;b++){const x=x0+(a+.5)*s,z=z0+(b+.5)*s;const i=Math.floor(x*4),k=Math.floor(z*4);let best=.5;
  if(soil(i,0,k))best=-.05;else for(let e=-2;e<=2;e++)for(let f=-2;f<=2;f++)if(soil(i+e,0,k+f)){const cx=clamp(x,(i+e)/4,(i+e+1)/4),cz=clamp(z,(k+f)/4,(k+f+1)/4);best=Math.min(best,Math.hypot(x-cx,z-cz));}
  d[a*nz+b]=best;}
 return (x,z)=>{const a=clamp((x-x0)/s-.5,0,nx-1.001),b=clamp((z-z0)/s-.5,0,nz-1.001),i=Math.floor(a),j=Math.floor(b),u=a-i,v=b-j;
  return (d[i*nz+j]*(1-u)+d[(i+1)*nz+j]*u)*(1-v)+(d[i*nz+j+1]*(1-u)+d[(i+1)*nz+j+1]*u)*v;};})();

// --- the soil as a net of places, 1/16 of a block apart: ways on it
function surface(){const s=1/16,P=[],Nn=[],hash=new Map(),key=(x,y,z)=>Math.floor(x/.1)+','+Math.floor(y/.1)+','+Math.floor(z/.1);const gq={x:0,z:0};
 const DIR=[[1,0,0],[-1,0,0],[0,1,0],[0,-1,0],[0,0,1],[0,0,-1]];
 for(let i=-13;i<18;i++)for(let j=-1;j<14;j++)for(let k=-9;k<14;k++){if(!soil(i,j,k))continue;for(const d of DIR){const a=i+d[0],b=j+d[1],c=k+d[2];if(soil(a,b,c)||b<0&&d[1]!==1)continue;if(c>5&&d[1]!==1)continue;if(b>8&&d[1]===1)continue;
   for(let e=0;e<4;e++)for(let f=0;f<4;f++){const u=(e+.5)*s,v=(f+.5)*s;const p=[i/4,j/4,k/4];const ax=d[0]?0:d[1]?1:2,o1=(ax+1)%3,o2=(ax+2)%3;p[ax]+=d[ax]>0?.25:0;p[o1]+=u;p[o2]+=v;
    if(d[1]===1&&p[1]<.01&&(queenGap(p[0],p[2],gq)<.05||heapGap(p[0],p[2])<.03))continue;
    const n=P.length;P.push(new V3(...p));Nn.push(new V3(...d));const h=key(...p);let l=hash.get(h);if(!l)hash.set(h,l=[]);l.push(n);}}}
 const nbr=P.map((p,n)=>{const out=[];const a=Math.floor(p.x/.1),b=Math.floor(p.y/.1),c=Math.floor(p.z/.1);for(let i=a-1;i<=a+1;i++)for(let j=b-1;j<=b+1;j++)for(let k=c-1;k<=c+1;k++){const l=hash.get(i+','+j+','+k);if(l)for(const m of l)if(m!==n){const d=p.distanceTo(P[m]);if(d<s*1.45)out.push(m,d*(Nn[m].dot(Nn[n])>.5?1:1.35));}}return out;});
 const nearest=(x,y,z,test)=>{let b=-1,bd=9e9;for(let n=0;n<P.length;n++){if(test&&!test(Nn[n]))continue;const d=(P[n].x-x)**2+(P[n].y-y)**2+(P[n].z-z)**2;if(d<bd){bd=d;b=n;}}return b;};
 const cost=(n,seed)=>1+1.1*smoothN(P[n].x*3.1+seed*7,P[n].y*3.1+seed*3,P[n].z*3.1+seed*5);
 const field=(goal,seed,shut,dear=null)=>{const d=new Float64Array(P.length).fill(1e9),h=[[0,goal]];d[goal]=0;
  const up=i=>{while(i){const p=(i-1)>>1;if(h[p][0]<=h[i][0])break;[h[p],h[i]]=[h[i],h[p]];i=p;}},dn=i=>{for(;;){let c=2*i+1;if(c>=h.length)break;if(c+1<h.length&&h[c+1][0]<h[c][0])c++;if(h[i][0]<=h[c][0])break;[h[c],h[i]]=[h[i],h[c]];i=c;}};
  while(h.length){const [dd,n]=h[0],l=h.pop();if(h.length){h[0]=l;dn(0);}if(dd>d[n])continue;const e=nbr[n],c=cost(n,seed)*(dear?dear(P[n],Nn[n]):1);for(let i=0;i<e.length;i+=2){const m=e[i];if(shut&&shut(P[m]))continue;const nd=dd+e[i+1]*c;if(nd<d[m]-1e-6){d[m]=nd;h.push([nd,m]);up(h.length-1);}}}
  return d;};
 const walk=(from,d)=>{const out=[from];let n=from;for(let g=0;g<600&&d[n]>0;g++){const e=nbr[n];let b=-1,bd=9e8;for(let i=0;i<e.length;i+=2){const m=e[i];if(d[m]>=d[n])continue;const v=d[m]+e[i+1]*1.5;if(v<bd){bd=v;b=m;}}if(b<0)break;n=b;out.push(n);}return out;};
 return {P,Nn,nearest,field,walk,cost};}

/** The room with some cubes gone: idx and late are the faces that stay and go, hole the mesh of the new faces behind. colour(corner in quarter blocks, is it a floor or roof, shade). */
function wallWith(gone,colour){
 const room=ROOM.children[0],pos=room.geometry.attributes.position.array,nor=room.geometry.attributes.normal.array,idx=[],late=[];
 for(let v=0;v<pos.length/3;v+=6){let c=[0,0,0];for(const [k,w] of [[0,.5],[2,.5]])for(let e=0;e<3;e++)c[e]+=pos[(v+k)*3+e]*w;for(let e=0;e<3;e++)c[e]=Math.floor((c[e]-nor[v*3+e]*.05)*4);
  const l=gone.has(c.join())?late:idx;for(let k=0;k<6;k++)l.push(v+k);}
 room.geometry.setIndex([...idx,...late]);
 const P=[],N=[],Uv=[],C=[];for(const g of gone){const [i,j,k]=g.split(',').map(Number);for(const [a,b,c,sh] of [[1,0,0,.62],[-1,0,0,.62],[0,1,0,1],[0,-1,0,.5],[0,0,1,.8],[0,0,-1,.8]]){if(!soil(i+a,j+b,k+c))continue;
   const n=[-a,-b,-c],u=a?[0,0,1]:[1,0,0],v=b?[0,0,1]:[0,1,0],p=[],uv=[],col=[];for(const [e,f] of [[0,0],[1,0],[1,1],[0,1]]){const q=[i+(a>0?1:0)+u[0]*e+v[0]*f,j+(b>0?1:0)+u[1]*e+v[1]*f,k+(c>0?1:0)+u[2]*e+v[2]*f];p.push(q.map(t=>t/4));col.push(colour(q,b,sh));uv.push(a?[q[2]/16,q[1]/16]:b?[q[0]/16,q[2]/16]:[q[0]/16,q[1]/16]);}
   quads(P,N,Uv,C,p,n,uv,col);}}
 const hole=meshOf(P,N,Uv,C,room.material.uniforms.map.value);
 return {room,idx,late,hole};}
/** Soft shadows on the ground under every ant: begin() a picture, shadow(...) each, done(). */
const SH={n:0,begin(){SH.n=0;},done(){SH.mesh.count=SH.n;SH.mesh.instanceMatrix.needsUpdate=true;SH.dark.needsUpdate=true;}};
function shades(SN,to){const sg=new T3.PlaneGeometry(1,1);sg.rotateX(-Math.PI/2);const dark=new T3.InstancedBufferAttribute(new Float32Array(SN),1);sg.setAttribute('dark',dark);
 const shade=new T3.InstancedMesh(sg,new T3.ShaderMaterial({transparent:true,depthWrite:false,polygonOffset:true,polygonOffsetFactor:-2,polygonOffsetUnits:-2,vertexShader:`attribute float dark;varying vec2 vU;varying float vD;void main(){vU=uv*2.-1.;vD=dark;gl_Position=projectionMatrix*viewMatrix*instanceMatrix*vec4(position,1.);}`,
  fragmentShader:`varying vec2 vU;varying float vD;void main(){float d=length(vU);gl_FragColor=vec4(.03,.015,.01,vD*smoothstep(1.,.15,d));}`}),SN);shade.frustumCulled=false;shade.renderOrder=1;to.add(shade);SH.mesh=shade;SH.dark=dark;}
const sM=new M4(),sQ=new Q4(),sP=new V3(),sS=new V3(),vv=new V3();
function shadow(p,q,K,d){if(d<=.01)return;const i=SH.n++;if(i>=SH.dark.count){SH.n--;return;}sP.set(0,.0035,.5*K.u).applyQuaternion(q).add(p);sM.compose(sP,q,sS.set(K.u*13,1,K.u*22));SH.mesh.setMatrixAt(i,sM);SH.dark.setX(i,d*.55);}
function queenShadow(){let i=SH.n++;sP.set(QP[0]+QT[0]*.2,.003,QP[1]+QT[1]*.2);sM.compose(sP,FLAT(QY),sS.set(.62,1,1.45));SH.mesh.setMatrixAt(i,sM);SH.dark.setX(i,.6);const j=SH.n++;sP.set(QP[0]-QT[0]*.38,.003,QP[1]-QT[1]*.38);sM.compose(sP,FLAT(QY),sS.set(.5,1,.7));SH.mesh.setMatrixAt(j,sM);SH.dark.setX(j,.4);}
// --- does anybody walk on air? How far each climber is, at every moment, from the next thing she could hold on to
const solidGap=(p,o)=>{let b=9;const i=Math.floor(p.x*4),j=Math.floor(p.y*4),k=Math.floor(p.z*4);for(let a=i-1;a<=i+1;a++)for(let c=j-1;c<=j+1;c++)for(let e=k-1;e<=k+1;e++)if(soil(a,c,e)){const x=Math.max(a/4-p.x,0,p.x-(a+1)/4),y=Math.max(c/4-p.y,0,p.y-(c+1)/4),z=Math.max(e/4-p.z,0,p.z-(e+1)/4);const d=Math.hypot(x,y,z);if(d<b){b=d;if(o)o.set(p.x<a/4?x:-x,p.y<c/4?y:-y,p.z<e/4?z:-z);}}return b;};
/** The nearest points of two pieces of line, a+s*u and b+t*v (s and t 0 to 1): the distance; g.s and g.t. */
const segGap=(()=>{const d=new V3();return (a,u,b,v,g)=>{d.subVectors(a,b);const A=u.dot(u)||1e-12,E=v.dot(v)||1e-12,f=v.dot(d),c=u.dot(d),B=u.dot(v),n=A*E-B*B;let s=n>1e-12?clamp((B*f-c*E)/n):0,t=(B*s+f)/E;if(t<0){t=0;s=clamp(-c/A);}else if(t>1){t=1;s=clamp((B-c)/A);}g.s=s;g.t=t;return Math.hypot(d.x+u.x*s-v.x*t,d.y+u.y*s-v.y*t,d.z+u.z*s-v.z*t);};})();
/** What hangs there at one moment, sorted into boxes: add(p,q,size) an ant, root(a,b,r); then gap(p,q,K): how far the line of her feet is from the next hanging body, root or soil (and to: which way). */
function holdsNow(){const C=.22,m=new Map(),key=(i,j,k)=>i*73856093^j*19349663^k*83492791,put=(o)=>{const n=Math.ceil(o.u.length()/.12)+1,seen=new Set();for(let e=0;e<=n;e++){const k=key(Math.floor((o.a.x+o.u.x*e/n)/C),Math.floor((o.a.y+o.u.y*e/n)/C),Math.floor((o.a.z+o.u.z*e/n)/C));if(seen.has(k))continue;seen.add(k);let l=m.get(k);if(!l)m.set(k,l=[]);l.push(o);}};
 const g={},a=new V3(),u=new V3(),e=new V3(),at=new V3(),near=new V3();
 return {add(p,q,size,id=-1){const w=KIND[size].unit,hl=size==='grub'?4*w:KS[size].hl*.85,h=new V3(0,0,-hl).applyQuaternion(q),c=new V3(0,3*w,w).applyQuaternion(q).add(p);put({a:c.sub(h),u:h.multiplyScalar(2),r:2.4*w,id});},
  root(p,q,r){put({a:p.clone(),u:q.clone().sub(p),r,id:-2});},
  gap(p,q,K,to=null,skip=-9){e.set(0,0,-1).applyQuaternion(q);a.copy(p).addScaledVector(e,-K.hl*.7);u.copy(e).multiplyScalar(K.hl*1.4);let b=9;const i=Math.floor(p.x/C),j=Math.floor(p.y/C),k=Math.floor(p.z/C);
   for(let x=i-1;x<=i+1;x++)for(let y=j-1;y<=j+1;y++)for(let z=k-1;z<=k+1;z++){const l=m.get(key(x,y,z));if(l)for(const o of l){if(o.id===skip)continue;const d=Math.max(0,segGap(a,u,o.a,o.u,g)-o.r);if(d<b){b=d;if(to){to.copy(o.a).addScaledVector(o.u,g.t);at.copy(a).addScaledVector(u,g.s);to.sub(at);}}}}
   for(const w of [-1,0,1]){const d=solidGap(at.copy(p).addScaledVector(e,w*K.hl*.7),near);if(d<b){b=d;if(to)to.copy(near);}
    if(at.y<.42)for(let n=0;n<9;n++){const f=n?.045:0,x=f*Math.cos(n*TAU/8),z=f*Math.sin(n*TAU/8),h=Math.max(queenH(at.x+x,at.z+z),heapH(at.x+x,at.z+z));if(h>.02){const y=Math.max(0,at.y-h),d=Math.hypot(f,y);if(d<b){b=d;if(to)to.set(x,-y,z);}}}}return b;}};}
const claw=K=>6*K.u;                                    // so far from the line of her body her claws reach
/** Over the film: at(t) gives {holds: holdsNow with all in it, walkers: [{i,size,p,q,x}]}. On a wall or the floor she may also run over the backs of others. */
function onAir(t0,t1,dt,at){const o={looked:0,air:0,ants:new Set(),worst:0,list:[]},by=new Map();for(let t=t0;t<=t1;t+=dt){const {holds,walkers}=at(t);let backs=null;for(const w of walkers){o.looked++;const K=KS[w.size];let d=holds.gap(w.p,w.q,K,null,w.i)-claw(K);if(d>0&&solidGap(w.p)<.13){if(!backs){backs=holdsNow();for(const b of walkers)backs.add(b.p,b.q,b.size,b.i);}d=Math.min(d,backs.gap(w.p,w.q,K,null,w.i)-claw(K));}if(d>0){o.air++;o.ants.add(w.i);if(d>o.worst)o.worst=d;const e=by.get(w.i)||{i:w.i,size:w.size,n:0,d:0};e.n++;if(d>e.d){e.d=d;e.t=+t.toFixed(2);e.p=w.p.toArray().map(v=>+v.toFixed(2));e.x=w.x;}by.set(w.i,e);}}}
 return {looked:o.looked,air:o.air,ants:o.ants.size,worst:+o.worst.toFixed(3),list:[...by.values()].sort((a,b)=>b.d-a.d).slice(0,14).map(e=>[e.t,e.i,e.size,+e.d.toFixed(3),e.n,...e.p,e.x])};}
/** Those on their way keep in reach of what hangs there: how far each has to come nearer, picture by picture. now(f): as in onAir; back: Map of i to [first picture, V3...]. */
function drawIn(f0,f1,now){const S=new Map(),all=[],to=new V3(),p=new V3();for(let f=f0;f<=f1;f++){const n=now(f);all.push(n);for(const w of n.walkers){let e=S.get(w.i);if(!e)S.set(w.i,e={f0:f,s:[],need:false});e.s[f-e.f0]=new V3();}}
 for(let k=0;k<7;k++){const want=new Map();all.forEach((n,j)=>{for(const w of n.walkers){const e=S.get(w.i),K=KS[w.size],s=e.s[j+f0-e.f0],g=n.holds.gap(p.copy(w.p).add(s),w.q,K,to,w.i),far=claw(K)*(g>claw(K)*.6&&solidGap(p)<.13?.95:.62);if(g>far&&g<.5&&to.lengthSq()>1e-9){let l=want.get(w.i);if(!l)want.set(w.i,l=[]);l[j+f0-e.f0]=to.clone().multiplyScalar(Math.min(1,(g-far)/to.length()));}}});
  if(!want.size)break;for(const [i,l] of want){const e=S.get(i),n=e.s.length;e.need=true;for(let a=0;a<n;a++){let m=0;const o=new V3();for(let b=-7;b<=7;b++){const v=l[a+b],w=1-Math.abs(b)/8;m+=w;if(v)o.addScaledVector(v,w);}if(e.s[a])e.s[a].addScaledVector(o,1.7/m);}}}
 for(const [i,e] of [...S])if(!e.need)S.delete(i);else e.s=e.s.map((v,a)=>{const o=new V3();let m=0;for(let b=-2;b<=2;b++)if(e.s[a+b]){o.add(e.s[a+b]);m++;}return o.multiplyScalar(1/m);});return S;}
/** The way up along one real chain: from slot s over the one that holds her, the one that holds that one, a root if they hang on one, to the roof. there(h, y): does slot h hang there when she comes by at height y.
 *  Gives the line on the outside (from below to the roof) and which side that is. */
const ROOTUP=(()=>{const l=D.roots.map(q=>({a:new V3(...q.from),b:new V3(...q.to),r:q.thick/2}));for(const o of l)o.up=l.find(e=>e!==o&&e.b.distanceTo(o.a)<.004)||null;return l;})();
function rope(s,i,back,there,all){const out=new V3(back.x+s.p.x*.25,0,back.z+s.p.z*.6+.12).normalize(),side=new V3(out.z,0,-out.x),mid=h=>v3.set(0,3*KIND[h.size].unit,KIND[h.size].unit).applyQuaternion(h.q).add(h.p).clone();if(s.p.y>1.9)return {line:[],out};
 const C=[mid(s)];let cur=s,g=0;while(g++<60){const at=C[C.length-1];if(at.y>1.9)break;let best=null,bd=9;for(const h of cur.holds||[]){const o=SL[h];if(!there(h,o.p.y)||o.size==='grub')continue;const m=mid(o);if(m.y<at.y+.015)continue;const d=Math.hypot(m.x-at.x,m.z-at.z)-.35*(m.y-at.y);if(d<bd){bd=d;best=[o,m];}}
  if(best){C.push(best[1]);cur=best[0];continue;}
  let rb=null,rd=.14;const q=new V3();for(const o of ROOTUP){if(o.a.y<at.y)continue;const u=v2.subVectors(o.b,o.a),k=clamp(v1.subVectors(at,o.a).dot(u)/u.lengthSq());q.copy(o.a).addScaledVector(u,k);const d=q.distanceTo(at);if(d<rd){rd=d;rb=[o,q.clone()];}}
  if(rb){C.push(rb[1]);for(let o=rb[0],n=0;o&&n<40;o=o.up,n++)if(o.a.y>C[C.length-1].y)C.push(o.a.clone());break;}
  let nb=null,nd=.2;for(const h of all){const o=SL[h];if(o===cur||o.size==='grub'||!there(h,o.p.y))continue;const m=mid(o);if(m.y<at.y+.04)continue;const d=m.distanceTo(at);if(d<nd){nd=d;nb=[o,m];}}
  if(!nb)break;C.push(nb[1]);cur=nb[0];}
 // the chain as one line, a point every .03 of height, a little smoothed; then outside of the bodies that lie there one on the other
 const L=[];for(let y=s.p.y+.02,k=0;y<1.955;y+=.03){while(k<C.length-2&&C[k+1].y<y)k++;const a=C[k],b=C[Math.min(k+1,C.length-1)],u=b.y>a.y?clamp((y-a.y)/(b.y-a.y)):1;L.push({y,x:lerp(a.x,b.x,u),z:lerp(a.z,b.z,u)});}
 for(let n=0;n<2;n++){const c=L.map(o=>({...o}));L.forEach((o,k)=>{const a=c[k-1]||c[k],b=c[k+1]||c[k];o.x=(a.x+c[k].x*2+b.x)/4;o.z=(a.z+c[k].z*2+b.z)/4;});}
 const near=[];for(const h of all){const o=SL[h];if(o===s||o.size==='grub')continue;const m=mid(o);if(m.y>s.p.y-.1)near.push([h,m,o.size==='soldier'?.05:.032]);}
 for(const o of L){const st=[];for(const [h,m,r] of near){if(Math.abs(m.y-o.y)>.06||!there(h,o.y))continue;const dx=m.x-o.x,dz=m.z-o.z;if(Math.abs(dx*side.x+dz*side.z)<.045)st.push([dx*out.x+dz*out.z,r]);}st.sort((a,b)=>a[0]-b[0]);o.r=.028;for(const [d,r] of st)if(d-r<o.r+.01)o.r=Math.max(o.r,Math.min(.2,d+r));}
 for(let n=0;n<3;n++){const c=L.map(o=>o.r);L.forEach((o,k)=>{o.r=((c[k-1]??c[k])+c[k]*2+(c[k+1]??c[k]))/4;});}
 return {line:L.map(o=>new V3(o.x+out.x*o.r,o.y,o.z+out.z*o.r)),out};}
/** What she stands on over (x,z): the queen, a heap of brood, the floor. */
const groundAt=(x,z)=>Math.max(queenH(x,z),heapH(x,z));
/** Her body as it really stands there (without legs and feelers), from her boxes: slices along her, and in each how wide she is at each height. */
const QB=(()=>{const DS=.02,DY=.01,S0=-.9,NS=95,NY=40,W=Array.from({length:NS},()=>new Float32Array(NY)),k=KIND.queen,m=new M4(),a=new V3(),b=new V3(),c=new V3(),o=new V3(),at=new M4().compose(new V3(QP[0],0,QP[1]),flat(QY),new V3(k.unit,k.unit,k.unit));
 k.mesh.forEach((g,bi)=>{if(!g||/leg|antenna|mandible/.test(k.bones[bi].name))return;const P=g.geometry.getAttribute('position');m.multiplyMatrices(at,POSE.queen.idle.f[0][bi]);
  for(let i=0;i<P.count;i+=3){a.fromBufferAttribute(P,i).applyMatrix4(m);b.fromBufferAttribute(P,i+1).applyMatrix4(m).sub(a);c.fromBufferAttribute(P,i+2).applyMatrix4(m).sub(a);const n=Math.min(80,Math.ceil(Math.max(b.length(),c.length(),b.distanceTo(c))/.007))+1;
   for(let u=0;u<=n;u++)for(let v=0;v<=n-u;v++){o.copy(a).addScaledVector(b,u/n).addScaledVector(c,v/n);const [s,d]=queenAt(o.x,o.z),x=Math.floor((s-S0)/DS),y=clamp(Math.floor(o.y/DY),0,NY-1);if(x>=0&&x<NS)W[x][y]=Math.max(W[x][y],Math.abs(d));}}});
 const wide=(s,y)=>{const x=Math.floor((s-S0)/DS),j=Math.floor(y/DY);return x<0||x>=NS||j<0||j>=NY?0:W[x][j];};
 // over her like a cloth: from the middle of her back outwards and down to the floor, [side, height] every so often
 const cloth=W.map(w=>{let top=NY-1;while(top>=0&&!w[top])top--;if(top<2)return null;const l=[],y1=(top+1)*DY;let d=0;const put=(x,y)=>{while(true){const p=l[l.length-1],g=p?Math.hypot(x-p[0],y-p[1]):9;if(!p||g<.024){if(!p||g>.008)l.push([x,y]);return;}l.push([p[0]+(x-p[0])*.02/g,p[1]+(y-p[1])*.02/g]);}};
  put(0,y1);for(let j=top;j>=0;j--){d=Math.max(d,w[j]);put(d,j===top?y1:(j+.5)*DY);}put(d,0);return l;});
 return {wide,cloth:s=>cloth[Math.floor((s-S0)/DS)]||null};})();
const inQueen=p=>{if(p.y>.4)return false;const [s,d]=queenAt(p.x,p.z);return Math.abs(d)<QB.wide(s,p.y)-.004;};
/** From a low place (on the queen or just over the floor) to the free floor: places and which way is up. Off the queen: down her side, with her feet on it. */
function stepOff(p){const P=[],N=[],o={x:0,z:0};let x=p.x,z=p.z;const [s0,d0]=queenAt(x,z),w=d0>=0?1:-1,at=(s,d,y)=>new V3(QP[0]+s*QT[0]+w*d*QT[1],y,QP[1]+s*QT[1]-w*d*QT[0]),C=QB.cloth(s0);
 if(C&&Math.abs(d0)<C[C.length-1][0]+.06){let i=0,bd=9;C.forEach((c,k)=>{const e=Math.hypot(c[0]-Math.abs(d0),c[1]-p.y);if(e<bd){bd=e;i=k;}});if(bd>.08){i=C.findIndex(c=>c[0]>=Math.abs(d0));if(i<0)i=C.length-1;}
  for(let k=i;k<C.length;k++){const a=C[Math.max(0,k-2)],b=C[Math.min(C.length-1,k+2)],n=new V3(b[0]-a[0],0,0),l=Math.hypot(b[0]-a[0],b[1]-a[1])||1,nd=(a[1]-b[1])/l,ny=(b[0]-a[0])/l;P.push(at(s0,C[k][0],C[k][1]));N.push(n.set(w*nd*QT[1],ny+.02,-w*nd*QT[0]).normalize());}
  const e=at(s0,C[C.length-1][0]+.03,0);x=e.x;z=e.z;}
 for(let n=0;n<40;n++){const h=P.length&&n<4?heapH(x,z):groundAt(x,z);P.push(new V3(x,h,z));const e=.02,gx=(groundAt(x+e,z)-groundAt(x-e,z))/(2*e),gz=(groundAt(x,z+e)-groundAt(x,z-e))/(2*e);N.push(P.length>n+1?new V3(0,1,0):new V3(-clamp(gx,-2.5,2.5),1,-clamp(gz,-2.5,2.5)).normalize());
  const q=queenGap(x,z,o),h2=heapGap(x,z);if(q>.07&&h2>.05)break;let dx=0,dz=0;if(q<=.07){if(P.length>n+1||queenH(x,z)>0){dx=w*QT[1];dz=-w*QT[0];}else{dx=o.x;dz=o.z;}}if(h2<=.05){const c=HEAPS.reduce((a,b)=>Math.hypot(a.x-x,a.z-z)-a.r<Math.hypot(b.x-x,b.z-z)-b.r?a:b),l=Math.hypot(x-c.x,z-c.z)||1;dx+=(x-c.x)/l;dz+=(z-c.z)/l;}const l=Math.hypot(dx,dz)||1;x+=dx/l*.03;z+=dz/l*.03;}
 return {P,N};}
/** How far she (at p, turned q) has to move along her own back's way to be out of the queen's body. */
const outOfHer=(()=>{const e=new V3(),u=new V3(),v=new V3();return (p,q,K)=>{if(p.y>.4||queenGap(p.x,p.z,{})>.05)return 0;e.set(0,0,-1).applyQuaternion(q);u.set(0,1,0).applyQuaternion(q);for(let l=0;l<.05;l+=.004)if(![-.8,-.4,0,.4,.8].some(f=>inQueen(v.copy(p).addScaledVector(e,f*K.hl).addScaledVector(u,l+.6*K.u))))return l;return .05;};})();
/** How many looks (dt apart) find a walker in the queen's body: the middle, front or end of her lower than her skin by more than a pixel and a half. */
function inHer(t0,t1,dt,at){const o={looked:0,in_:0,list:[]},e=new V3(),u=new V3(),v=new V3();for(let t=t0;t<=t1;t+=dt)for(const w of at(t).walkers){if(w.p.y>.4||queenGap(w.p.x,w.p.z,{})>.05)continue;o.looked++;const K=KS[w.size];e.set(0,0,-1).applyQuaternion(w.q);u.set(0,1,0).applyQuaternion(w.q);if([-.7,0,.7].some(f=>inQueen(v.copy(w.p).addScaledVector(e,f*K.hl).addScaledVector(u,1.5*K.u)))){o.in_++;if(o.list.length<12)o.list.push([+t.toFixed(1),w.i,w.size,...w.p.toArray().map(x=>+x.toFixed(2)),w.x]);}}return o;}
const low=p=>p.y<.5&&p.y-groundAt(p.x,p.z)<.45;          // so low that she does not climb up first
return {UP,clamp,soft,lerp,wrap,ID,drawIn,rope,groundAt,stepOff,inQueen,inHer,outOfHer,low,holdsNow,onAir,claw,solidGap,segGap,pid,KS,yawOf,flat,frameQ,QY,QP,QT,queenAt,queenH,queenGap,ringAt,ringOf,HEAPS,heapGap,heapH,inSoil,FL,surface,wallWith,shades,SH,shadow,queenShadow,sM,sQ,sP,sS,vv};};

// The curtain comes down and climbs back (ACTS.drop; tools/driver_ants_curtain_drop.py makes the film).
// a.t: seconds of the film, a.n: how many ants. Two halves, both worked out once, so that any moment can be drawn alone:
//   the way down (0 to CUT): a small simulation with a fixed step and fixed dice, written down 30 times a second;
//   the way up (from BACK): every ant has a path over the soil (found on the faces of the cubes) and a timetable.
const makeDrop=()=>{
const CUT=10.6,BACK=10.62,BREAK=1.55,STEP=1/60,REC=1/30;
// --- the hole in the wall: which cubes are gone, which of them fall into the room
const HOLE=(()=>{const gone=new Set(),fall=[];const K=[-1,0],J=[4,5];
 for(const k of K)for(const j of J){let i=3;while(!solid(i,j,k)&&i<14)i++;for(let n=0;n<11;n++){const jj=j+Math.floor((n+1)*.72);if(!solid(i+n,jj,k))continue;gone.add([i+n,jj,k].join());if(n<1)fall.push([i+n,jj,k]);}
  for(let n=0;n<11;n++)gone.add([i+n,j+Math.floor(n*.72),k].join());}
 let i=3;while(!solid(i,3,0)&&i<14)i++;gone.add([i,3,0].join());fall.push([i,3,0]);
 for(const c of gone)if(!solid(...c.split(',').map(Number)))gone.delete(c);
 return {gone,fall};})();
const soil=(i,j,k)=>solid(i,j,k)&&!HOLE.gone.has(i+','+j+','+k);
const {UP,clamp,soft,lerp,wrap,ID,drawIn,rope,groundAt,stepOff,inQueen,inHer,outOfHer,low,holdsNow,onAir,claw,solidGap,segGap,pid,KS,yawOf,flat,frameQ,QY,QP,QT,queenAt,queenH,queenGap,ringAt,ringOf,HEAPS,heapGap,heapH,inSoil,FL,surface,wallWith,shades,SH,shadow,queenShadow,sM,sQ,sP,sS,vv}=antKit(soil);
const mouth=(()=>{const c=HOLE.fall.filter(c=>c[1]>3);return new V3(Math.min(...c.map(c=>c[0]))/4,Math.max(...c.map(c=>c[1]+1))/4-.25,0);})();

// --- the soil that falls in: cubes, halves and crumbs
function rubble(){const rnd=seeded(4711),L=[];
 for(const [i,j,k] of HOLE.fall)for(let a=0;a<8;a++){const s=.125,p=[(i+.25+(a&1)*.5)/4,(j+.25+(a>>1&1)*.5)/4,(k+.25+(a>>2&1)*.5)/4];
  const late=(j-3)*.07+rnd()*.10;L.push({s,p,t0:BREAK+late,n:0});}
 for(let n=0;n<70;n++){const c=HOLE.fall[Math.floor(rnd()*HOLE.fall.length)],early=n<14;L.push({s:.022+rnd()*rnd()*.05,p:[c[0]/4-.01,(c[1]+rnd())/4,(c[2]+rnd())/4],t0:early?BREAK-.45+rnd()*.4:BREAK+rnd()*rnd()*1.1,crumb:true});}
 const heap=[],foot=mouth.x;L.sort((a,b)=>a.t0-b.t0);
 for(const o of L){const ax=new V3(rnd()-.5,rnd()-.5,rnd()-.5).normalize(),spin=(o.crumb?9:3.5)*(.5+rnd()),q=new Q4(),dq=new Q4(),turn=flat(rnd()*1.5);o.key=[];
  // where it comes to lie: most of them near the wall, a few roll far
  let x=0,z=0,h=0;for(let k=0;k<60;k++){const u=rnd();x=foot-.10-(o.crumb?1.0:.78)*Math.pow(u,1.25);z=o.p[2]*.6+(rnd()+rnd()-1)*(.35+.25*u);if(FL(x,z)<o.s*.7)continue;h=0;for(const w of heap)if(Math.max(Math.abs(w.x-x),Math.abs(w.z-z))<(w.s+o.s)*.40)h=Math.max(h,w.top);if(h<.02+.36*Math.max(0,1-(foot-x)/.55)*Math.max(.2,1-Math.abs(z)/.5))break;}
  const g=8.5,y1=h+o.s/2,T=Math.sqrt(2*Math.max(.01,o.p[1]-y1)/g),reach=.80,vx=(x-o.p[0])*reach/T,vz=(z-o.p[2])*reach/T,hop=o.crumb?.10:.07,T2=2*Math.sqrt(2*hop*.35/g)+.06;
  for(let n=0;n<200;n++){const t=n*STEP;let px,py,pz;if(t<T){px=o.p[0]+vx*t;pz=o.p[2]+vz*t;py=o.p[1]-g/2*t*t;q.premultiply(dq.setFromAxisAngle(ax,spin*STEP));}
   else{const u=Math.min(1,(t-T)/T2),e=1-(1-u)*(1-u);px=lerp(o.p[0]+vx*T,x,e);pz=lerp(o.p[2]+vz*T,z,e);py=y1+hop*.35*4*u*(1-u);q.slerp(turn,.10+.5*u*u);}
   o.key.push([px,py,pz,q.x,q.y,q.z,q.w]);if(t>T+T2+.15)break;}
  if(!o.crumb||o.s>.05)heap.push({x,z,s:o.s,top:y1+o.s/2});o.end=[x,y1,z];}
 return L;}

// ======================================================================================= the way down
const F=14;                                             // numbers for each ant and picture: place 3, turn 4, pose, its time, second pose, its time, share, light, shadow
function plan(n){const R=seeded(20261223),N=Math.min(n,SL.length),A=[];
 for(let i=0;i<N;i++){const o=SL[i],s=o.alone&&N<=o.alone[1]?{...o,pose:o.alone[0]}:o;A.push({i,s,size:s.size,K:KS[s.size],back:new V3(0,1,0).applyQuaternion(s.q),holds:s.holds.filter(h=>h<i),r:R(),r2:R(),r3:R()});}
 // who stays: the top at the roof, and a few thin chains
 for(const a of A)a.stay=a.s.p.y>1.84&&a.r<.62||a.s.p.y>1.68&&a.r<.16;
 const deep=A.filter(a=>a.s.p.y<1.45&&a.size!=='grub'&&a.holds.length),used=[];A.chains=[];
 for(let c=0;c<400&&used.length<5&&deep.length;c++){const a=deep[Math.floor(R()*deep.length)],line=[];if(used.some(u=>Math.abs(u-a.s.p.x)<.2))continue;
  for(let b=a;b;b=b.holds.length?A[b.holds.reduce((m,h)=>A[h].s.p.y>A[m].s.p.y?h:m)]:null)line.push(b);
  if(line.some(b=>b.size==='soldier'||b.size==='grub'||Math.hypot(b.s.p.x-a.s.p.x,b.s.p.z-a.s.p.z)>(c<250?.10:.16)))continue;used.push(a.s.p.x);for(const b of line)if(!b.stay)b.late=true;A.chains.push(line);}   // (straight ones only: a crooked one looks like a lump in the air)
 for(const a of A)if(a.stay&&a.holds.length&&!a.holds.some(h=>A[h].stay))a.stay=false;
 // the brood goes in somebody's jaws
 for(const g of A)if(g.size==='grub'){g.stay=false;let best=null,bd=9;for(const a of A)if(a.size==='medium'&&!a.stay&&!a.late&&!a.load){const d=a.s.p.distanceTo(g.s.p)+Math.abs(a.i-g.i)*.0006;if(d<bd){bd=d;best=a;}}best.load=g;g.by=best;}
 // those who run about over the hanging ones (the walks of curtain.json) fall as the shiver comes to them
 let key=COUNTS[0];for(const c of COUNTS)if(N>=c)key=c;
 ((D.walks&&D.walks[key])||[]).forEach((w,i)=>{const L=w.path.length,u0=i*.37,walk=(t,o,q)=>{const u=((t/w.seconds+u0)%1+1)%1*L,a=Math.floor(u)%L,b=(a+1)%L,k=u-Math.floor(u),A=w.path[a],B=w.path[b];
   carried(o.set(A[0],A[1],A[2]).lerp(ww.set(B[0],B[1],B[2]),k),t,o);q.set(A[3],A[4],A[5],A[6]).slerp(qd.set(B[3],B[4],B[5],B[6]),k);return (t/w.seconds+u0)*w.steps*POSE[w.size][w.pose].T;};
  const p=new V3(...w.path[Math.floor((((2.4/w.seconds+u0)%1+1)%1)*L)%L]),s={size:w.size,pose:w.pose,p,q:new Q4(),phase:0,open:[1,1,1,1],holds:[]};A.push({i:A.length,s,size:w.size,K:KS[w.size],back:new V3(0,1,0),holds:[],r:R(),r2:R()*.4,r3:R(),walk,extra:true});});
 return A;}
const ww=new V3(),qd=new Q4();

function down(n){const A=plan(n),R=seeded(99),frames=Math.round(CUT/REC)+1;let N=A.length,rec=null;
 const B=rubble(),right=Math.max(...A.map(a=>a.s.p.x)),src=new V3(right+.1,1.35,.05),SHIVER={t:BREAK+.12,at:src.toArray()};
 const lowAt=x=>{let m=2;for(const a of A)if(Math.abs(a.s.p.x-x)<.12)m=Math.min(m,a.s.p.y);return m;};
 for(const a of A){a.sh=SHIVER.t+.12+a.s.p.distanceTo(src)/MO.shiver.speed;const lo=lowAt(a.s.p.x),up=clamp((a.s.p.y-lo)/(2-lo+.01));a.tl=a.stay?99:a.sh+.12+up*1.35+a.r2*a.r2*.8;}
 for(const a of A)if(!a.stay&&!a.late&&a.holds.length){const m=Math.max(...a.holds.map(h=>A[h].tl));if(a.tl>m){a.tl=m+.015+.05*a.r3;a.lump=true;}}
 // twos and threes that hold on to each other as they fall
 for(const a of A)if(!a.stay&&!a.by&&!a.load&&!a.extra&&a.r3<.46&&a.holds.length){const h=A[a.holds[0]],l=h.mate||h;if(l.stay||l.by||l.extra||a.led||l.late!==a.late||l.size==='grub'||(l.led||0)>=2||l.s.p.distanceTo(a.s.p)>.24||Math.abs(l.tl-a.tl)>.45)continue;a.mate=l;l.led=(l.led||0)+1;a.tl=l.tl;}
 for(const a of A)if(a.by){a.tl=a.by.tl;}
 // the thin chains that held at first go late, one chain after the other, from the end upwards; what is left at the roof cannot keep still
 {const T=[5.5,6.35,7.05,7.8,8.6,9.2];A.chains.forEach((l,k)=>{l.sort((a,b)=>a.s.p.y-b.s.p.y);let t=T[k%T.length]+.2*(R()-.5);l.forEach((a,i)=>{if(!a.late)return;a.tl=Math.min(9.75,t);a.lump=false;t+=i%3===1?.02:.13+.2*R();});});}
 // nobody hangs on after all whom she held on to have let go
 let orphans=0;for(const a of A)if(!a.stay&&!a.by&&a.holds.length){const m=Math.max(...a.holds.map(h=>A[h].tl));if(a.tl>m+.08){a.tl=m+.02+.05*a.r3;a.lump=true;orphans++;}}
 for(const a of A)if(a.by)a.tl=a.by.tl;
 window.ORPHANS=orphans;
 const restless=(a,t)=>{if(t<3||t>CUT)return 0;const near=a.late?clamp((t-a.tl+1.1)/.9):0,x=t*.9+a.s.p.x*1.3+a.s.p.z,w=Math.pow(Math.max(0,Math.sin(x*TAU*.55+a.r*1.2)),3);return Math.max(near*.8,w*(.35+.35*a.r))*clamp((t-3)/.8);};
 const goneT=A.map(a=>a.tl).sort((x,y)=>x-y);const left=t=>{let c=0;while(c<N&&goneT[c]<t)c++;return N-c;};
 // where they will go: soldiers to posts before her and by the hole, small ones round her, the others out over the floor
 const posts=[];for(let k=0;k<9000&&posts.length<60;k++){const near=k<700;const x=near?1.05+R()*.4:-1.15+R()*2.2,z=near?-.6+R()*1.2:.85+R()*.75;if(FL(x,z)<.2||heapGap(x,z)<.16||NURSES.some(m=>Math.hypot(m.p.x-x,m.p.z-z)<.2))continue;if(!near&&Math.abs(x)<.35&&z<1.25)continue;if(B.some(b=>Math.hypot(b.end[0]-x,b.end[2]-z)<b.s*.6+.14))continue;
  if(posts.some(p=>Math.hypot(p.x-x,p.z-z)<.36))continue;if(near&&posts.filter(p=>p.near).length>=6)continue;
  const h=near?yawOf(mouth.x-x,mouth.z-z)+(R()-.5)*.5:yawOf(-.35-x,3.0-z)+(R()-.5)*.7;posts.push({x,z,yaw:h,near,free:true});}
 let pri=0;const seats=[];{const c=Math.floor(A.filter(a=>a.size==='small'&&!a.stay).length*.72);for(let i=0;i<c*1.35;i++){const row=i%2,s={u:(i+.3*(R()-.5))/(c*1.35),D:row?.15+R()*.07:.035+R()*.03,free:true},p=ringAt(s.u,s.D);if(heapGap(...p)>.03&&!NURSES.some(m=>Math.hypot(m.p.x-p[0],m.p.z-p[1])<.1))seats.push(s);}}
 for(const a of A){a.p=a.s.p.clone();a.q=a.s.q.clone();a.st='hang';if(a.walk)a.walk(0,a.p,a.q);a.y=0;a.pitch=0;a.rollq=0;a.v=0;a.ph=a.r;a.pa=pid(a.s.pose);a.ta=a.s.phase*POSE[a.size][a.s.pose].T;a.pb=-1;a.tb=0;a.k=0;a.fd=.1;a.next=null;a.vm=a.K?a.K.v*(.82+.36*a.r3):0;a.pri=-1;}
 const WALK={walk:1,walk_fast:1,walk_open:1,walk_carry:1},play=(a,name,fd=.15,t0=0)=>{const id=pid(name);if(a.pb<0?a.pa===id:a.pb===id){a.next=null;return;}if(a.pb>=0){a.next=[name,fd,t0];return;}a.pb=id;a.tb=t0;a.k=0;a.fd=fd;};
 const step1=(a,dt)=>{const f=(id,t)=>WALK[ID[id]]?a.ph*POSE[a.size][ID[id]].T:t+dt;a.ta=f(a.pa,a.ta);if(a.pb>=0){a.tb=f(a.pb,a.tb);a.k+=dt/a.fd;if(a.k>=1){a.pa=a.pb;a.ta=a.tb;a.pb=-1;a.k=0;if(a.next){const [m,g,t0]=a.next;a.next=null;play(a,m,g,t0);}}}};
 const run=a=>a.load?'walk_carry':a.size==='soldier'?'walk_open':a.v>.34?'walk_fast':'walk';
 // enough soldiers before her: those the curtain does not have come running in from the sides
 {const own=A.filter(a=>a.size==='soldier'&&!a.stay).length;for(let k=own;k<14;k++){const w=k%2?1:-1,s=A.find(a=>a.size==='soldier')?.s||{pose:'guard',phase:0,open:[1,1,1,1],p:new V3(),q:new Q4()},K=KS.soldier;
   A.push({i:A.length,s,size:'soldier',K,back:new V3(0,1,0),holds:[],r:R(),r2:R(),r3:R(),extra:true,runner:true,tl:2.7+.28*(k-own)+R()*.3,sh:0,st:'wait',p:new V3(w*(1.75+R()*.5),0,2.0+R()*.5),yaw:yawOf(-w,-.5),q:flat(yawOf(-w,-.5),new Q4()),y:0,pitch:0,v:0,ph:R(),pa:pid('walk_open'),ta:0,pb:-1,tb:0,k:0,fd:.1,next:null,vm:K.v*1.25,pri:-1});}}
 const gq={x:0,z:0},grid=new Map(),C=.15,cell=(x,z)=>Math.floor(x/C)*4096+Math.floor(z/C),order=[];
 N=A.length;rec=new Float32Array(frames*N*F);
 const q1=new Q4(),q2=new Q4(),v1=new V3(),v2=new V3(),v3=new V3(),nb=[];
 const near=(x,z)=>{nb.length=0;const i=Math.floor(x/C),k=Math.floor(z/C);for(let a=i-2;a<=i+2;a++)for(let b=k-2;b<=k+2;b++){const l=grid.get(a*4096+b);if(l)for(const o of l)nb.push(o);}return nb;};
 const segD=(x,z,o)=>{const dx=x-o.p.x,dz=z-o.p.z,s=clamp(dx*o.hx+dz*o.hz,-o.K.hl*.8,o.K.hl*.8);return Math.hypot(dx-s*o.hx,dz-s*o.hz);};
 const support=(a,x,z,list)=>{let h=Math.max(heapH(x,z),a.offQ?0:queenH(x,z));for(const o of list){if(o===a||o.pri>=a.pri)continue;const d=segD(x,z,o),r0=o.K.r0+a.K.r0*.4,r1=o.K.r1+a.K.r0*.6;if(d<r1)h=Math.max(h,o.y+o.K.th*soft(1-(d-r0)/(r1-r0)));}const g0=Math.max(heapH(x,z),a.offQ?0:queenH(x,z)),c=.17;return h>g0?g0+c*(1-Math.exp(-(h-g0)/c)):h;};
 // those who look after the brood stand there all the time
 for(const m of NURSES){const a={nurse:true,size:m.size,K:KS[m.size],p:m.p.clone(),yaw:m.yaw,q:flat(m.yaw,new Q4()),qg:new Q4(),st:'post',y:0,v:0,pitch:0,pri:-1,gt:0,r:m.ph,ph:0,pa:0,pb:-1,offQ:true,kq:1,hx:-Math.sin(m.yaw),hz:-Math.cos(m.yaw)};order.push(a);}
  for(let f=0,step=0;f<frames;step++){const t=step*STEP;
  if(step%Math.round(REC/STEP)===0){const l=left(t);for(let i=0;i<N;i++){const a=A[i],o=(f*N+i)*F;let mix=a.k,pb=a.pb,tb=a.tb,px=a.p.x,py=a.p.y,pz=a.p.z;let q=a.q;
    if(a.st==='hang'||a.st==='let'&&a.lt<.4){const m=MO.shiver,e=Math.max(shiver(a.s.p,t,SHIVER).shake,restless(a,t)),w=TAU*m.hertz*t+a.s.phase*40;
      if(e>.01){px+=m.far*e*Math.sin(w);pz+=m.far*e*Math.cos(w*.83);q=q2.copy(q).multiply(jit.setFromEuler(jitE.set(1.4*e*m.turn*Math.sin(w*.9),1.4*e*m.turn*Math.cos(w),0)));if(a.st==='hang'&&a.size!=='grub'){pb=pid('fall');tb=t;mix=.45*e;}}}
    rec.set([px,py,pz,q.x,q.y,q.z,q.w,a.pa,a.ta,pb,tb,pb>=0?soft(mix):0,a.st==='hang'?openAt(a.s,Math.max(100,l)):Math.min(1,(a.lt||0)*2),a.st==='gone'||a.st==='wait'?-1:a.st==='hang'||a.st==='let'?0:clamp(1-(a.p.y-(a.onQ?9:0))/.6)],o);}
   f++;}
  grid.clear();for(const a of order){if(a.st==='gone')continue;const c=cell(a.p.x,a.p.z);let l=grid.get(c);if(!l)grid.set(c,l=[]);l.push(a);}
  // how she turns in the air: one time over, half over, or only a swing, about a line of her own; and on which side she comes down
  const toss=(a,out)=>{a.q0=a.q.clone();a.u=0;const back=v3.set(0,1,0).applyQuaternion(a.q0),up=q1.setFromUnitVectors(back,UP),h=v1.set(0,0,-1).applyQuaternion(a.q0).applyQuaternion(up);a.yaw=yawOf(h.x,h.z);if(Math.hypot(h.x,h.z)<.2)a.yaw=yawOf(out.x,out.z);a.yaw+=(R()-.5)*2.2;a.q1=flat(a.yaw);
   const k=R(),far=a.p.y>.75&&!a.led;a.wax=new V3(R()-.5,(R()-.5)*.7,R()-.5).normalize();a.over=far&&k<.42?(R()<.5?-1:1)*TAU:0;a.wob=a.over?(R()-.5)*1.2:(R()<.5?-1:1)*(.9+1.5*R())*(far?1:.5);a.led2=!!a.led;};
  for(const a of A){if(a.by)continue;
   if(a.st==='wait'){if(t<a.tl)continue;a.st='run';a.gt=9;a.up=a.flee=0;a.pri=++pri;a.offQ=true;a.kq=1;a.qg=a.q.clone();order.push(a);let b=null,bd=9e9;for(const p of posts)if(p.free&&!p.near){const d=Math.hypot(p.x-a.p.x,p.z-a.p.z);if(d<bd){bd=d;b=p;}}if(b){b.free=false;a.post=b;}else a.goal=[0,1];}
   if(a.walk&&a.st==='hang'){a.ta=a.walk(t,a.p,a.q)-STEP;if(t>=a.tl){a.s.p=a.p.clone();a.s.q=a.q.clone();a.back.set(0,1,0).applyQuaternion(a.q);a.s.p.sub(carried(a.p,t,v1)).add(a.p);}}
   else if(a.st==='hang'){carried(a.s.p,t,a.p);a.q.copy(lean(a.s.p,t)).multiply(a.s.q);}
   if(a.st==='hang'){if(t>=a.tl||!a.stay&&!a.by&&a.holds.length&&a.holds.every(h=>A[h].st!=='hang'&&A[h].st!=='let')){a.st='let';a.lt=0;play(a,'let_go',.10);}}
   
   if(a.st==='let'){a.lt+=STEP;carried(a.s.p,t,a.p);if(a.lt>.42||a.holds.length&&a.lt>.03&&a.holds.every(h=>A[h].st!=='hang'&&A[h].st!=='let')){a.st='fall';a.ft=0;const out=v1.set(a.p.x*.5,0,a.p.z).add(v2.set(a.back.x,0,a.back.z)).add(v2.set(R()-.5,0,R()-.5));out.y=0;out.normalize().multiplyScalar(.10+.42*R()*R()+(a.lump?.1:0));a.vel=new V3(out.x,-.12,out.z+.05);
     toss(a,out);}
    }
   else if(a.st==='fall'&&a.mate&&(a.mate.st==='let'||a.mate.st==='fall'&&(a.mate.rem??9)>.17)){const l=a.mate;a.ft+=STEP;play(a,'fall',.2,a.r*.5);if(!a.hold0){q1.copy(l.q).conjugate();a.hold0={p:new V3().subVectors(a.p,l.p).applyQuaternion(q1),q:q1.clone().multiply(a.q)};}
    a.p.copy(a.hold0.p).applyQuaternion(l.q).add(l.p);a.q.copy(l.q).multiply(a.hold0.q);a.p.y=Math.max(a.p.y,.05);if(l.vel)a.vel.copy(l.vel);a.held=true;}
   else if(a.st==='fall'){a.ft+=STEP;play(a,'fall',.12,a.r*.5);if(a.held){a.held=false;a.mate=null;const o=v2.set(R()-.5,0,R()-.5).normalize();a.vel.addScaledVector(o,.25);toss(a,o);a.over=0;a.wob*=.35;}a.vel.y-=8.2*STEP;a.p.addScaledVector(a.vel,STEP);const w=FL(a.p.x,a.p.z);if(w<a.K.hl+.05){a.vel.x*=.8;a.vel.z*=.8;}
    a.hx=-Math.sin(a.yaw);a.hz=-Math.cos(a.yaw);a.pri=1e9;const h=support(a,a.p.x,a.p.z,near(a.p.x,a.p.z));
    // she is on her feet by the time she comes down, however high the heap under her is by then
    const vd=-a.vel.y,rem=a.rem=(-vd+Math.sqrt(vd*vd+2*8.2*Math.max(0,a.p.y-h)))/8.2,u=a.u=Math.max(a.u||0,Math.min(1,(a.u||0)+(1-(a.u||0))*STEP/Math.max(STEP,rem))),s=soft(Math.pow(u,1.25));
    a.q.copy(a.q0).slerp(a.q1,s).multiply(q1.setFromAxisAngle(a.wax,a.wob*Math.sin(Math.PI*u)+a.over*(u*u*(3-2*u)*.6+u*.4)));
    if(a.p.y<=h){a.p.y=h;a.y=h;a.vy=0;a.st='land';a.gt=0;a.pri=++pri;order.push(a);a.onQ=queenH(a.p.x,a.p.z)>.04;a.offQ=!a.onQ;a.pb=-1;a.next=null;a.pa=pid('fall');play(a,'land',.05);a.up=(a.size==='small'?.18:.26)+.4*R()*R();a.qg=a.q.clone();a.kq=0;
      if(a.size==='soldier'){let b=null,bd=9e9;for(const p of posts)if(p.free){const d=Math.hypot(p.x-a.p.x,p.z-a.p.z)+(p.near?.0:.25)+Math.abs(p.z-1.15)*.5;if(d<bd){bd=d;b=p;}}if(b){b.free=false;a.post=b;}}
      else if(a.size==='small'&&seats.some(s=>s.free)&&!a.load){const u0=ringOf(a.p.x,a.p.z);let b=null,bd=9;for(const s of seats)if(s.free){const d=Math.abs(wrap((s.u-u0)*TAU))/TAU+R()*.35;if(d<bd){bd=d;b=s;}}b.free=false;a.seat=b;a.uu=u0;a.dir=wrap((b.u-u0)*TAU)>0?1:-1;}
      else if(a.load){a.goal=ringAt(R(),.10+.1*R());a.keep=1;}
      else if(a.r<.80){const w=Math.abs(a.p.x)>.12?Math.sign(a.p.x):R()<.5?-1:1;a.exit=R()<.72?[w*(1.45+R()*.9),2.0+R()*.7]:[w*(.65+R()*.6),4.2];}
      a.flee=(a.size==='soldier'?.1:.35)+(a.size==='soldier'?.25:.8)*R();if(a.size==='soldier')a.vm*=1.25;}}
   else if(a.st!=='gone'){a.gt+=STEP;}}
  // on the floor, the lowest first: each stands on those under her
  for(const a of order){if(a.st==='gone'||a.nurse)continue;const K=a.K,list=near(a.p.x,a.p.z),hx=a.hx=-Math.sin(a.yaw),hz=a.hz=-Math.cos(a.yaw);
   let want=0,gx=hx,gz=hz,face=null;
   if(a.st==='land'&&a.gt>a.up)a.st='run';
   if(a.st==='run'){want=a.vm;let far=9;
    if(a.onQ){const [s,d]=queenAt(a.p.x,a.p.z),w=d>=0?1:-1;gx=w*QT[1]+hx*.5;gz=-w*QT[0]+hz*.5;}
    else if(a.gt<a.up+a.flee&&!a.seat){const x=a.p.x-.05,z=a.p.z-.02,l=Math.hypot(x,z)||1;gx=x/l+hx*.6;gz=z/l+hz*.6+.15;}
    else{let g=null;if(a.post){g=[a.post.x,a.post.z];}else if(a.seat){const dl=wrap((a.seat.u-a.uu)*TAU)/TAU;const p=ringAt(a.uu,a.seat.D+.03);if(Math.hypot(p[0]-a.p.x,p[1]-a.p.z)<.14&&Math.abs(dl)>.004)a.uu+=Math.sign(dl)*Math.min(Math.abs(dl),STEP*.28);g=Math.abs(dl)>.004?ringAt(a.uu+Math.sign(dl)*.02,a.seat.D+.03):ringAt(a.seat.u,a.seat.D);if(Math.abs(dl)>.004)far=8;}
     else if(a.exit)g=a.exit;else{if(!a.goal||Math.hypot(a.goal[0]-a.p.x,a.goal[1]-a.p.z)<.12){if(a.keep&&a.goal){a.st='rest';a.stay2=99;}else{for(let k=0;k<30;k++){const x=-1.75+3.5*R(),z=-1.15+2.7*R();if(FL(x,z)>.16&&queenGap(x,z,gq)>.16&&heapGap(x,z)>.1&&!(Math.abs(x)<.55&&z>.2&&z<1.1&&R()<.7)&&Math.hypot(x-a.p.x,z-a.p.z)>.5){a.goal=[x,z];break;}}if(a.gt>3&&R()<.35){a.st='rest';a.stay2=.3+1.2*R();}}}g=a.goal||[0,1];}
     gx=g[0]-a.p.x;gz=g[1]-a.p.z;const l=Math.hypot(gx,gz);if(far>8.5)far=l;gx/=l||1;gz/=l||1;
     if((a.post||a.seat)&&far<.16){want*=clamp(far/.16,.3);if(far<(a.post?.09:.035)){a.st='turn';}}}
    // round the queen, off the walls, round the lumps of soil, past the others
    if(!a.onQ){const d=queenGap(a.p.x,a.p.z,gq),m=a.seat?.0:.10,own=K.hl*.35;if(d<m+own){const in_=gx*gq.x+gz*gq.z;if(in_<.15){gx-=gq.x*(in_-.15);gz-=gq.z*(in_-.15);}if(d<own*.5){gx+=gq.x*1.2;gz+=gq.z*1.2;}}}
    {const e=.03,d=FL(a.p.x,a.p.z);if(d<.2+K.hl*.5){const nx=(FL(a.p.x+e,a.p.z)-FL(a.p.x-e,a.p.z)),nz=(FL(a.p.x,a.p.z+e)-FL(a.p.x,a.p.z-e)),l=Math.hypot(nx,nz)||1,k=clamp((.2+K.hl*.5-d)/.2)*1.6;gx+=nx/l*k;gz+=nz/l*k;}}
    for(const h of HEAPS){const dx=a.p.x-h.x,dz=a.p.z-h.z,d=Math.hypot(dx,dz)||1,m=h.r+K.hl*.4+.03;if(d<m&&a.gt>.6){const in_=(gx*dx+gz*dz)/d,k=(m-d)/.05;if(in_<.3){gx+=dx/d*(.3-in_)*Math.min(1.5,k+.5);gz+=dz/d*(.3-in_)*Math.min(1.5,k+.5);}}}
    for(const b of B)if(b.s>.05&&t>b.t0+.3){const dx=a.p.x-b.end[0],dz=a.p.z-b.end[2],d=Math.hypot(dx,dz),m=b.s*.7+K.hl*.6+.05;if(d<m){const k=(m-d)/m*3;gx+=dx/d*k;gz+=dz/d*k;}}
    let block=1;for(const o of list){if(o===a||Math.abs(o.y-a.y)>K.th*1.2)continue;const dx=o.p.x-a.p.x,dz=o.p.z-a.p.z,d=Math.hypot(dx,dz),r=K.hl+o.K.hl;if(d>r||d<1e-5)continue;const ah=(dx*hx+dz*hz)/d;if(ah<.2)continue;const side=dx*hz-dz*hx>0?1:-1,k=(1-d/r)*(o.st==='run'||o.st==='land'?1.3:2.2);gx+=side*-hz*k*-1*-1;gz+=side*hx*k;if(ah>.6&&d<r*.7&&o.pri<a.pri===false)block=Math.min(block,(a.post?.75:.6)+.4*d/r);}
    want*=block;const e=wrap(yawOf(gx,gz)+.25*Math.sin(t*(2+3*a.r)+a.r2*9)-a.yaw),mx=(a.size==='soldier'?5.5:9)*STEP;a.yaw+=clamp(e*.16,-mx,mx);want*=.4+.6*Math.max(0,Math.cos(e));
    a.v+=clamp(want-a.v,-5*STEP,3.6*STEP);if(a.st==='run')play(a,run(a),.16);}
   else if(a.st==='turn'){a.v*=.85;const to=a.post?a.post.yaw:(queenGap(a.p.x,a.p.z,gq),yawOf(-gq.x,-gq.z)+(a.r-.5)*1.1),e=wrap(to-a.yaw),m=(a.post?4.2:4.5)*STEP,d=clamp(e*.14,-m,m);a.yaw+=d;a.ph+=Math.abs(d)*K.hl*.9/K.walk;if(Math.abs(e)<.06){a.st='post';a.wait=0;play(a,a.post?'guard_hold':'idle',.3,a.r*8);}}
   else if(a.st==='rest'){a.v=Math.max(0,a.v-4*STEP);if(a.v<.05)play(a,'idle',.2,a.r*8);a.stay2-=STEP;if(a.stay2<0){a.st='run';a.goal=null;}}
   else if(a.st==='post'){a.v=0;}
   else a.v=0;
   const slope=Math.cos(a.pitch),mv=a.v*slope*STEP;a.p.x+=a.hx*mv;a.p.z+=a.hz*mv;a.ph+=a.v*STEP/(ID[a.pb>=0?a.pb:a.pa]==='walk'?K.walk:K.fast);
   // nobody stays in another: those side by side give way a little
   if(a.st!=='post'){let sx=0,sz=0;for(const o of list){if(o===a||Math.abs(o.y-a.y)>K.th*.75)continue;const d=segD(a.p.x,a.p.z,o),m=(K.r1+o.K.r1)*.52;if(d<m){let dx=a.p.x-o.p.x,dz=a.p.z-o.p.z;const l=Math.hypot(dx,dz)||1;const k=(1-d/m);sx+=dx/l*k;sz+=dz/l*k;}}
    const l=Math.hypot(sx,sz),mx=(a.st==='run'?.29:.12)*STEP;if(l>1e-4){const k=Math.min(mx,l*.5*STEP)/l;a.p.x+=sx*k;a.p.z+=sz*k;}}
   if(!a.onQ){const d=queenGap(a.p.x,a.p.z,gq),m=-.02;if(d<m){a.p.x+=gq.x*Math.min(m-d,.5*STEP);a.p.z+=gq.z*Math.min(m-d,.5*STEP);}}
   else if(queenH(a.p.x,a.p.z)<=0&&queenH(a.p.x-hx*K.hl*.7,a.p.z-hz*K.hl*.7)<=0){a.onQ=false;a.offQ=true;}
   {const d=FL(a.p.x,a.p.z),m=K.hl*.55+.02;if(d<m){const e=.03,nx=(FL(a.p.x+e,a.p.z)-FL(a.p.x-e,a.p.z)),nz=(FL(a.p.x,a.p.z+e)-FL(a.p.x,a.p.z-e)),l=Math.hypot(nx,nz)||1;const k=Math.min(m-d,.6*STEP);a.p.x+=nx/l*k;a.p.z+=nz/l*k;}}
   const e=K.hl*.62,hf=support(a,a.p.x+hx*e,a.p.z+hz*e,list),hr=support(a,a.p.x-hx*e,a.p.z-hz*e,list),hm=support(a,a.p.x,a.p.z,list);
   const y=Math.max((hf+hr)/2,hm*.9),pt=clamp(Math.atan2(hf-hr,2*e),-1.0,1.0),w=20;a.vy=(a.vy||0)+((y-a.y)*w*w-2*w*(a.vy||0))*STEP;a.y+=a.vy*STEP;if(a.y<0){a.y=0;a.vy=0;}a.pitch+=(pt-a.pitch)*.16;a.p.y=a.y;
   const tq=flat(a.yaw,q1).multiply(q2.setFromAxisAngle(v1.set(1,0,0),a.pitch));a.kq=Math.min(1,(a.kq||0)+STEP/.22);a.q.copy(a.qg).slerp(tq,soft(a.kq));if(a.kq<1&&a.st==='run')a.kq=Math.min(1,a.kq);
   if(a.p.z>3.9||a.exit&&Math.hypot(a.exit[0]-a.p.x,a.exit[1]-a.p.z)<.2)a.st='gone';}
  for(const a of A){if(a.by){const c=a.by;carried(a.s.p,t,v1);if(c.st==='hang'||c.st==='let'){a.p.copy(v1);a.q.copy(a.s.q);a.st=c.st;a.lt=c.lt;a.ta+=STEP;}
     else{a.jaw=Math.min(1,(a.jaw||0)+STEP/.3);q1.copy(c.q).conjugate();if(!a.r0){a.r0=q1.clone().multiply(a.q);a.d0=new V3().subVectors(a.p,c.p).applyQuaternion(q1);}      // from her place beside the one who takes her into those jaws
      const k=soft(a.jaw);a.p.copy(a.d0).lerp(v2.set(0,1.0*c.K.u,-12.2*c.K.u),k).applyQuaternion(c.q).add(c.p);a.q.copy(c.q).multiply(q2.copy(a.r0).slerp(q1.set(0,0,0,1),k));a.p.y=Math.max(0,a.p.y);a.st=c.st==='gone'?'gone':'held';a.lt=1;a.ta+=STEP;}}
   else if(a.st!=='wait')step1(a,STEP);}
 }
 return {A,rec,frames,N,B,posts,seats};}

// ======================================================================================= the way up

function up(n,first){const A0=first.A.filter(a=>!a.extra),G=surface(),R=seeded(31337),N=A0.length,SPAN=[.5,10.0],HOLD=.34;const rub=first.B.filter(b=>b.s>.05),shut=p=>p.y<.2&&rub.some(b=>Math.hypot(b.end[0]-p.x,b.end[2]-p.z)<b.s*.6+.06);
 const wall=n=>Math.abs(n.y)<.5,roof=n=>n.y<-.5,floor=n=>n.y>.5;
 const gates=[[-1.8,1.0,.55],[-1.7,1.0,-.2],[-1.35,1.0,-1.1],[-.55,1.0,-1.35],[.5,1.0,-1.35],[1.35,1.0,-1.05],[1.75,.95,-.62],[1.75,1.0,.7]].map(g=>G.nearest(...g,wall));
 const vars=2,gf=gates.map((g,i)=>Array.from({length:vars},(_,v)=>G.field(g,i*2+v,shut)));
 const A=A0.map(a=>({i:a.i,s:a.s,size:a.size,K:a.K,back:a.back,holds:a.holds,stay:a.stay,load:a.load?a.load.i:-1,by:a.by?a.by.i:-1,r:R(),r2:R(),r3:R()}));
 // the way over the others: down the outside of the chain she will hang on, over those who hang there by then
 const every=A.map(a=>a.i),PACE=.42,chainOf=a=>{const w=rope(a.s,a.i,a.back,(h,y)=>A[h]&&(A[h].stay||A[h].at<a.at-(y-a.s.p.y)/PACE),every);w.line.reverse();return w;};
 const anchors=new Map(),anchorField=node=>{if(!anchors.has(node))anchors.set(node,Array.from({length:vars},(_,v)=>G.field(node,50+v,null)));return anchors.get(node);};
 // the timetable: in the order of the slots, nobody before the ones she holds on to
 for(const a of A)if(!a.stay&&low(a.s.p)&&a.s.p.y-groundAt(a.s.p.x,a.s.p.z)<.2){const e=stepOff(a.s.p).P;a.low=true;a.anc=G.nearest(e[e.length-1].x,0,e[e.length-1].z,floor);}
 const come=A.filter(a=>!a.stay&&a.by<0);come.forEach((a,k)=>{a.at=lerp(SPAN[0],SPAN[1],Math.pow(k/come.length,1.0))+(R()-.5)*.3;});
 for(const a of A){if(a.stay){a.at=-9;continue;}if(a.by>=0){a.at=Math.max(-9,...a.holds.map(h=>A[h].at));continue;}for(const h of a.holds)a.at=Math.max(a.at,A[h].at+HOLD);}
 for(const g of A)if(g.by>=0){A[g.by].at=Math.max(A[g.by].at,g.at+.1);g.at=A[g.by].at;}
 const seen=new Map(),CC=.13,TT=.14,occ=(x,y,z,t)=>Math.floor(x/CC)+','+Math.floor(y/CC)+','+Math.floor(z/CC)+','+Math.floor(t/TT);
 const can=n=>gf[0][0][n]<1e8,posts=first.posts.filter(p=>!p.free&&can(G.nearest(p.x,0,p.z,floor))),seats=first.seats.filter(s=>!s.free);let pi=0,si=0;
 const t3=new V3(),side=new V3();
 const chained=a=>{if(a.chain)return a.chain;const c=a.chain=chainOf(a),top=c.line[0]||a.s.p,qz=v=>Math.round(v/.12)*.12;a.anc=G.nearest(qz(top.x+c.out.x*.04),2,qz(top.z+c.out.z*.04),roof);return c;};
 function build(a,start,gate,v){let {line,out}=a.low?{line:[],out:a.back}:chained(a),anc=a.anc,g=gates[gate],idx;
  if(a.low)idx=G.walk(start,anchorField(anc)[v]);else idx=[...G.walk(start,gf[gate][v]),...G.walk(g,anchorField(anc)[v]).slice(1)];
  if(idx.length<4||!a.low&&!idx.includes(g)||idx[idx.length-1]!==anc)return null;
  for(let i=0;i<idx.length;i++)for(let j=Math.min(idx.length-1,i+16);j>i+1;j--)if(G.P[idx[i]].distanceTo(G.P[idx[j]])<.095){idx.splice(i+1,j-i-1);break;}
  let P=idx.map(n=>G.P[n].clone()),Nn=idx.map(n=>G.Nn[n].clone()),W=idx.map(()=>0);const K=a.K;
  if(a.low){const o=stepOff(a.s.p);for(let i=o.P.length-1;i>=0;i--){P.push(o.P[i]);Nn.push(o.N[i]);W.push(i<3?1:.7);}}
  for(const p of line){P.push(p);Nn.push(out);W.push(1);}P.push(a.s.p.clone());Nn.push(a.back.clone());W.push(1);
  // even steps, softened, then lifted clear of the soil
  const even=(P,Nn,W,ds)=>{const p2=[P[0].clone()],n2=[Nn[0].clone()],w2=[W[0]];let rest=ds;for(let i=1;i<P.length;i++){const L=P[i].distanceTo(P[i-1]);let at=rest;while(at<=L){const k=at/L;p2.push(P[i-1].clone().lerp(P[i],k));n2.push(Nn[i-1].clone().lerp(Nn[i],k));w2.push(lerp(W[i-1],W[i],k));at+=ds;}rest=at-L;}p2.push(P[P.length-1].clone());n2.push(Nn[Nn.length-1].clone());w2.push(1);return [p2,n2,w2];};
  [P,Nn,W]=even(P,Nn,W,.03);
  const blur=(L,r)=>L.map((x,i)=>{if(i===0||i===L.length-1)return x.clone();const m=Math.min(r,i,L.length-1-i),o=new V3();for(let j=-m;j<=m;j++)o.add(L[i+j]);return o.multiplyScalar(1/(2*m+1));});
  const wr=Math.max(2,Math.round(K.hl/.03*.7));P=blur(blur(P,3),2);Nn=blur(blur(Nn,wr),2);
  const off=(a.r2-.5)*.06,moved=[],aside=[];
  for(let i=0;i<P.length;i++){const nn=Nn[i].normalize();if(W[i]>.6)continue;t3.subVectors(P[Math.min(P.length-1,i+1)],P[Math.max(0,i-1)]).normalize();side.crossVectors(t3,nn);const q=P[i].clone().addScaledVector(side,off*Math.min(1,i/8));if(!inSoil(t3.copy(q).addScaledVector(nn,.02))&&inSoil(t3.copy(q).addScaledVector(nn,-.03)))moved[i]=1;aside[i]=side.clone();}
  {const m=P.map((p,i)=>{let c=0,k=0;for(let j=-4;j<=4;j++)if(i+j>=0&&i+j<P.length){c++;k+=moved[i+j]||0;}return k/c;});P.forEach((p,i)=>{if(aside[i])p.addScaledVector(aside[i],off*Math.min(1,i/8)*soft(m[i]));});}
  const lift=P.map((p,i)=>{if(W[i]>.6&&!a.low)return 0;const nn=Nn[i],h=new V3().subVectors(P[Math.min(P.length-1,i+1)],P[Math.max(0,i-1)]).normalize();let l=0;for(;l<.14;l+=.006){let ok=true;for(const e of [-.85,-.4,0,.4,.85]){t3.copy(p).addScaledVector(h,e*K.hl).addScaledVector(nn,l+.004);if(inSoil(t3)||a.low&&inQueen(t3)){ok=false;break;}}if(ok)break;}return l;});
  for(let i=0;i<P.length;i++){let s=0,m=0;for(let j=-2;j<=2;j++)if(lift[i+j]!==undefined){s=Math.max(s,lift[i+j]*(1-Math.abs(j)*.2));}P[i].addScaledVector(Nn[i],s);}
  {const w=P.findIndex((p,i)=>W[i]>.6),q=blur(P,2);for(let i=0;i<w-2;i++)P[i].copy(q[i]);}
  [P,Nn,W]=even(P,Nn,W,.03);
  // the timetable backwards from the moment she reaches her place
  const T=new Float32Array(P.length),V=[];const vm=K.v*(.82+.36*R());T[P.length-1]=a.at;let L=0;for(let i=P.length-2;i>=0;i--){const d=P[i].distanceTo(P[i+1]);L+=d;const v=lerp(vm,vm*.62,W[i])*(1+.13*Math.sin(i*.21+a.r*9))*clamp(.35+L/.12,.35,1);T[i]=T[i+1]-d/v;}
  let bad=0;const cells=[];for(let i=0;i<P.length;i+=2){if(T[i]<-.2)continue;const c=occ(P[i].x,P[i].y,P[i].z,T[i]);cells.push(c);bad+=(seen.get(c)||0)*(1-W[i]*.75);}
  return {P,Nn,W,T,L,bad,cells,start};}
 const order=[...come].sort((x,y)=>x.at-y.at),ringNodes=seats.map(s=>{const p=ringAt(s.u,s.D+.06);return {n:G.nearest(p[0],0,p[1],floor)};}).filter(o=>can(o.n));
 for(const a of order){let best=null;const c=[];
  for(let k=0;k<14;k++){let st,hold=null;
   if(a.size==='soldier'&&pi<posts.length){const p=posts[pi];st=G.nearest(p.x,0,p.z,floor);hold={yaw:p.yaw,pose:'guard_hold'};}
   else if(a.size==='small'&&si<ringNodes.length&&a.r<.8){st=ringNodes[si].n;const p=G.P[st],gq={x:0,z:0};queenGap(p.x,p.z,gq);hold={yaw:yawOf(-gq.x,-gq.z)+(a.r3-.5),pose:'idle'};}
   else{const w=R()<.5?-1:1;const u=R();st=u<.16?G.nearest(mouth.x+.62,1.75,0,floor):u<.42?G.nearest(w*(1.75+R()*.75),0,2.3+R()*.9,floor):G.nearest(w*(.55+R()*.5),0,2.6+R()*.8,floor);}
   if(!a.low)chained(a);const af=anchorField(a.anc),v=k%vars,gs=gates.map((g,i)=>[(gf[i][v][st]+af[v][g])*(1+.22*R()),i]).sort((x,y)=>x[0]-y[0]);const b=build(a,st,gs[k%3][1],v);if(!b)continue;b.hold=hold;const score=b.bad*.35+b.L;if(!best||score<best.score){best=b;best.score=score;}}
  if(!best){a.lost=true;continue;}
  if(best.hold){if(a.size==='soldier')pi++;else si++;}
  a.path=best;for(const c of best.cells)seen.set(c,(seen.get(c)||0)+1);
  // each point's turn
  const {P,Nn}=best;best.Q=P.map((p,i)=>{const w=Math.max(1,Math.min(3,P.length-1-i,i)),h=new V3().subVectors(P[Math.min(P.length-1,i+w)],P[Math.max(0,i-w)]);if(h.lengthSq()<1e-10)h.set(0,-1,0);return frameQ(h,Nn[i],new Q4());});for(let i=1;i<best.Q.length;i++)if(best.Q[i].dot(best.Q[i-1])<0){const q=best.Q[i];q.set(-q.x,-q.y,-q.z,-q.w);}
  for(let k=0;k<2;k++)best.Q=best.Q.map((q,i)=>{const o=new Q4(0,0,0,0);for(let j=-2;j<=2;j++){const e=best.Q[clamp(i+j,0,P.length-1)];o.x+=e.x;o.y+=e.y;o.z+=e.z;o.w+=e.w;}return o.normalize();});
  best.S=[0];best.C=[0];for(let i=1;i<P.length;i++){const d=P[i].distanceTo(P[i-1]);best.S.push(best.S[i-1]+d/a.K.fast);best.C.push(best.C[i-1]+d/a.K.climb);}
 }
 const S={A,G,lost:A.filter(a=>a.lost).length};S.in_=drawIn(Math.round(BACK/REC),Math.round((BACK+a0(A)+.1)/REC),f=>upNow(S,f*REC));return S;}
const a0=A=>Math.max(...A.filter(a=>a.path).map(a=>a.at));

// ======================================================================================= drawing
let sims={};
function sim(n){if(sims[n])return sims[n];const a=down(n);const b=up(n,a);return sims[n]={a,b};}
let EX=null;
const FX=new T3.Group();
function extras(S){if(EX)return EX;scene.add(FX);
 // the wall with its hole: the old mesh loses the faces of the cubes that go; new faces stand behind them
 const {room,idx,late,hole}=wallWith(HOLE.gone,(q,b,sh)=>(b?sh:.8)*(.75+.95*clamp((q[0]/4-mouth.x)/1.2)));
 // the lumps
 const soilMat=new T3.ShaderMaterial({uniforms:{map:{value:room.material.uniforms.map.value},...U},vertexShader:`varying vec2 vU;varying vec3 vN;varying vec3 vP;void main(){vec4 p=instanceMatrix*vec4(position,1.);vP=p.xyz;vN=normalize(mat3(instanceMatrix)*normal);vU=uv*.06+vec2(instanceMatrix[0][0]*3.1,instanceMatrix[1][1]*2.7);gl_Position=projectionMatrix*viewMatrix*p;}`,
  fragmentShader:`uniform sampler2D map;varying vec2 vU;varying vec3 vN;varying vec3 vP;${LIGHT}void main(){float s=.62+.3*max(0.,vN.y)+.12*abs(vN.z);gl_FragColor=vec4(texture2D(map,vU).rgb*s*lampOn(vP)*warm,1.);}`});
 const lumps=new T3.InstancedMesh(new T3.BoxGeometry(1,1,1),soilMat,S.a.B.length);lumps.frustumCulled=false;FX.add(lumps);
 // soft shadows on the ground under every ant
 shades(S.a.N+30,FX);
 // daylight: the bright end of the hole, the beam, its spot on the floor, dust in it
 const add=(frag,vert='varying vec2 vU;varying vec3 vP;void main(){vU=uv;vP=position;gl_Position=projectionMatrix*viewMatrix*vec4(position,1.);}')=>new T3.ShaderMaterial({uniforms:{on:{value:0},t:{value:0}},transparent:true,depthWrite:false,side:T3.DoubleSide,blending:T3.AdditiveBlending,vertexShader:vert,fragmentShader:'uniform float on;uniform float t;varying vec2 vU;varying vec3 vP;'+frag});
 const mats=[];const from=new V3(mouth.x+.34,mouth.y+.22,0),to=new V3(mouth.x-1.28,0,.10),dir=to.clone().sub(from),len=dir.length();dir.normalize();
 const bg=new T3.BufferGeometry(),bp=[],bu=[];const s1=new V3(0,0,1).addScaledVector(dir,-dir.z).normalize(),s2=dir.clone().cross(s1);
 for(let c=0;c<14;c++){const a=Math.PI*c/14,w=s1.clone().multiplyScalar(Math.cos(a)).addScaledVector(s2,Math.sin(a)),q=[[0,-1],[0,1],[1,1],[1,-1]].map(([e,f])=>from.clone().addScaledVector(dir,e*len*1.0).addScaledVector(w,f*lerp(.20,.30,e))),uu=[[0,0],[1,0],[1,1],[0,1]];for(const i of [0,1,2,0,2,3]){bp.push(...q[i].toArray());bu.push(...uu[i]);}}
 bg.setAttribute('position',new T3.Float32BufferAttribute(bp,3));bg.setAttribute('uv',new T3.Float32BufferAttribute(bu,2));
 const beam=add(`void main(){float x=abs(vU.x*2.-1.),e=pow(1.-x,1.6)*(1.-.62*vU.y)*smoothstep(0.,.10,vU.y)*step(0.,vP.y);gl_FragColor=vec4(vec3(1.,.86,.62)*e*.052*on,1.);}`);const bm=new T3.Mesh(bg,beam);bm.frustumCulled=false;bm.renderOrder=3;FX.add(bm);mats.push(beam);
 const pg=new T3.PlaneGeometry(1.05,.66);pg.rotateX(-Math.PI/2);pg.translate(to.x,.006,to.z);const pool=add(`void main(){vec2 d=abs(vU*2.-1.);float e=smoothstep(1.,.45,length(d*vec2(1.,1.)));gl_FragColor=vec4(vec3(.42,.27,.15)*e*on,1.);}`);const pm=new T3.Mesh(pg,pool);pm.renderOrder=0;FX.add(pm);mats.push(pool);
 const eg=new T3.PlaneGeometry(.9,.9);eg.rotateY(-Math.PI/2);eg.translate(mouth.x+1.05,mouth.y+.85,0);const day=new T3.Mesh(eg,new T3.ShaderMaterial({uniforms:{on:{value:1}},side:T3.DoubleSide,vertexShader:'void main(){gl_Position=projectionMatrix*viewMatrix*vec4(position,1.);}',fragmentShader:'uniform float on;void main(){gl_FragColor=vec4(vec3(1.,.93,.78)*on,1.);}'}));FX.add(day);mats.push(day.material);
 const dn=90,dg=new T3.BufferGeometry(),dp=[],dr=[];const R=seeded(5);for(let i=0;i<dn;i++){dp.push(R(),R(),R());dr.push(R());}dg.setAttribute('position',new T3.Float32BufferAttribute(dp,3));dg.setAttribute('r',new T3.Float32BufferAttribute(dr,1));
 const dust=add(`void main(){vec2 d=gl_PointCoord*2.-1.;float e=step(max(abs(d.x),abs(d.y)),.8);gl_FragColor=vec4(vec3(1.,.88,.66)*e*vU.x*on,1.);}`,`attribute float r;uniform float t;varying vec2 vU;varying vec3 vP;void main(){float e=fract(position.x+t*(.015+.02*r)),a=position.y*6.283+t*.15*(r-.5),w=sqrt(position.z)*mix(.17,.27,e);vec3 p=vec3(${from.toArray().map(v=>v.toFixed(3))})+vec3(${dir.toArray().map(v=>v.toFixed(4))})*e*${len.toFixed(3)}+vec3(${s1.toArray().map(v=>v.toFixed(4))})*cos(a)*w+vec3(${s2.toArray().map(v=>v.toFixed(4))})*sin(a)*w;vP=p;vU=vec2(sin(e*3.14)*(.25+.45*r),0.);gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);gl_PointSize=(1.3+2.0*r)*2.4/gl_Position.w*${(H/720).toFixed(3)};}`);const du=new T3.Points(dg,dust);du.frustumCulled=false;du.renderOrder=4;FX.add(du);mats.push(dust);
 return EX={room,idx,late,hole,lumps,mats,from,dir,len};}
const inBeam=(x,y,z)=>{const e=EX;v0.set(x,y,z).sub(e.from);const s=v0.dot(e.dir);if(s<0||s>e.len+.2)return 0;v0.addScaledVector(e.dir,-s);return soft(1.4-v0.length()/.24);},v0=new V3();
const qa=new Q4(),qb=new Q4(),qc=new Q4(),pa=new V3(),pb=new V3();
function light(t){return t<BREAK?0:t<CUT?soft((t-BREAK-.08)/.45)*(1+.05*Math.sin(t*1.3)):.62;}
function drawDown(S,t){const {rec,N,frames,A}=S,x=clamp(t/REC,0,frames-1.0001),f=Math.floor(x),k=x-f;
 for(let i=0;i<N;i++){const a=(f*N+i)*F,b=((f+1)*N+i)*F;if(rec[a+13]<0||rec[b+13]<0)continue;pa.set(rec[a],rec[a+1],rec[a+2]).lerp(pb.set(rec[b],rec[b+1],rec[b+2]),k);qa.set(rec[a+3],rec[a+4],rec[a+5],rec[a+6]).slerp(qb.set(rec[b+3],rec[b+4],rec[b+5],rec[b+6]),k);
  const same=rec[a+7]===rec[b+7]&&rec[a+9]===rec[b+9],o=k<.5?a:b,ta=same&&rec[b+8]>=rec[a+8]?lerp(rec[a+8],rec[b+8],k):rec[o+8],tb=same&&rec[b+10]>=rec[a+10]?lerp(rec[a+10],rec[b+10],k):rec[o+10],mx=same?lerp(rec[a+11],rec[b+11],k):rec[o+11];
  const op=rec[a+12]+(EX.on?EX.on*.9*inBeam(pa.x,pa.y+.03,pa.z):0),p2=rec[o+9];put(A[i].size,ID[rec[o+7]],ta,pa,qa,A[i].K?op:Math.min(1.1,op),1,p2>=0?ID[p2]:null,tb,p2>=0?mx:0);
  const d=rec[a+13];if(d>0&&A[i].K){const h=pa.y;ww.set(pa.x,0,pa.z);vv.set(0,0,-1).applyQuaternion(qa);flat(yawOf(vv.x,vv.z),sQ);shadow(ww,sQ,A[i].K,d*(h>.3?.5:1));}}}
/** Where she is on the way up at time t; gives back [pose,t,pose2,t2,mix,shadow,how far on the rope]. */
function upAt(a,t,o,q){const T=t-BACK;
  const s=a.s,hang=()=>{carried(s.p,t,o);q.copy(lean(s.p,t)).multiply(s.q);return [s.pose,t+s.phase*POSE[a.size][s.pose].T,null,0,0,0];};
  if(a.stay||!a.path)return a.stay?hang():null;const b=a.path,n=b.P.length;
  const spd=1.3,H=1.6/spd;if(T>=a.at){const w=T-a.at;hang();q.copy(qc.copy(b.Q[n-1]).slerp(q,soft(w/.55)));
   if(w<.16)return ['climb',(b.C[n-1])*.48,'hook_on',w*spd,w/.16,0];if(w<H-.4)return ['hook_on',w*spd,null,0,0,0];if(w<H)return ['hook_on',w*spd,s.pose,t+s.phase*POSE[a.size][s.pose].T,soft((w-H+.4)/.4),0];return hang();}
  if(T<b.T[0]){if(!b.hold)return null;const w=b.T[0]-T,tn=.45;o.copy(b.P[0]);flat(b.hold.yaw,q);const p=b.hold.pose;if(w>tn)return [p,t+a.r*9,null,0,0,1];const k=soft(1-w/tn);q.slerp(b.Q[0],k);return [p,t+a.r*9,a.size==='soldier'?'walk_open':'walk_fast',-w*2*.24,soft((tn-w)/.2),1];}
  let lo=0,hi=n-1;while(hi-lo>1){const m=(lo+hi)>>1;if(b.T[m]<=T)lo=m;else hi=m;}const k=(T-b.T[lo])/(b.T[hi]-b.T[lo]||1);o.copy(b.P[lo]).lerp(b.P[hi],k);q.copy(b.Q[lo]).slerp(b.Q[hi],k);const w=lerp(b.W[lo],b.W[hi],k);if(w>0){carried(o,t,vv);o.lerp(vv,w);}
  const run=a.load>=0?'walk_carry':a.size==='soldier'?'walk_open':'walk_fast',x=lerp(b.S[lo],b.S[hi],k),c=lerp(b.C[lo],b.C[hi],k);return [run,x*POSE[a.size][run].T,'climb',c*.48,soft(w),1-w,w];}
function upIn(S,a,t,o,q){const r=upAt(a,t,o,q),e=S.in_&&S.in_.get(a.i);if(r&&e){const x=t/REC-e.f0,i=Math.floor(x),n=e.s.length,g=k=>k<0||k>=n?null:e.s[k],A=g(i),B=g(i+1),c=t-BACK>=a.at?soft(1-(t-BACK-a.at)/.5):1;if(A)o.addScaledVector(A,(B?1-(x-i):1)*c);if(B)o.addScaledVector(B,(x-i)*c);else if(x>=n&&e.s[n-1])o.addScaledVector(e.s[n-1],c);}return r;}
function drawUp(S,t){const A=S.A,T=t-BACK,at=(a,o,q)=>upIn(S,a,t,o,q);let there=0;for(const a of A)if(a.at<T)there++;
 for(const a of A){if(a.by>=0)continue;const r=at(a,pa,qa);if(r){put(a.size,r[0],r[1],pa,qa,(r[5]>0?1:openAt(a.s,Math.max(100,there)))+EX.on*.9*inBeam(pa.x,pa.y,pa.z),1,r[2],r[3],r[4]);shadow(pa,qa,a.K,r[5]);}
  if(a.load>=0){const g=A[a.load];if(r){vv.set(0,1.0*a.K.u,-12.2*a.K.u).applyQuaternion(qa).add(pa);const k=soft((T-a.at-.1)/.7);qb.copy(qa).slerp(g.s.q,k);carried(g.s.p,t,ww);vv.lerp(ww,k);put('grub','curl',t+g.s.phase*5,vv,qb,1,1);}}}}
function draw(a){const S=sim(Math.min(a.n||500,SL.length)),t=a.t;extras(S);const E=EX,down=t<(CUT+BACK)/2;SH.begin();E.on=light(t);
 const fade=Math.min(soft((CUT-.03-t)/.32)+(down?0:1),down?1:soft((t-BACK)/.34));U.warm.value.set(1,.95,.86).multiplyScalar(fade);
 E.mats.forEach(m=>{m.uniforms.on.value=(m===E.mats[2]?1:E.on)*fade;if(m.uniforms.t)m.uniforms.t.value=t;});scene.background.setRGB(.07*fade,.047*fade,.03*fade);
 const open=t>=BREAK;E.room.geometry.setDrawRange(0,open?E.idx.length:E.idx.length+E.late.length);E.hole.visible=open;
 for(let i=0;i<S.a.B.length;i++){const b=S.a.B[i],w=(t-b.t0)/STEP;const kk=b.key,j=clamp(Math.floor(w),0,kk.length-1),e=kk[j];const show=open||b.crumb&&w>0;sM.compose(pb.set(e[0],e[1],e[2]),qb.set(e[3],e[4],e[5],e[6]),sS.setScalar(show?b.s*(b.crumb?1:.985):1e-5));E.lumps.setMatrixAt(i,sM);}E.lumps.instanceMatrix.needsUpdate=true;
 if(down)drawDown(S.a,t);else drawUp(S.b,t);
 roots(t);
 for(const b of BROOD)put('grub','curl',t+b.ph*5,b.p,FLAT(b.yaw),.8,.6);for(const m of NURSES){put(m.size,'idle',t+m.ph*POSE[m.size].idle.T,m.p,FLAT(m.yaw),.85+.9*E.on*inBeam(m.p.x,.03,m.p.z),1);shadow(m.p,FLAT(m.yaw),KS[m.size],1);}
 put('queen','idle',t,new V3(QP[0],0,QP[1]),FLAT(QY),.8+.5*E.on*inBeam(.4,.2,.05),1);
 queenShadow();SH.done();}
/** All who hang at time t of the way up, the roots, and those on their way. */
function upNow(S,t){const T=t-BACK,holds=holdsNow(),walkers=[],p=new V3(),q=new Q4();for(const a of S.A){if(a.by>=0)continue;const r=upIn(S,a,t,p,q);if(!r)continue;if(a.stay||T>=a.at)holds.add(p,q,a.size,a.i);else if(T>=a.path.T[0])walkers.push({i:a.i,size:a.size,p:p.clone(),q:q.clone(),x:+(a.at-T).toFixed(2)});}
 for(const o of D.roots)holds.root(carried(v0.set(...o.from),t,new V3()),carried(v0.set(...o.to),t,new V3()),o.thick/2);return {holds,walkers};}
const air=n=>onAir(BACK,23.4,.1,t=>upNow(sim(n).b,t));
const her=n=>inHer(BACK,23.4,.1,t=>upNow(sim(n).b,t));
/** Numbers for the maker: what the eye may miss. */
function check(n){const S=sim(n),{rec,N,frames,A}=S.a,out={n:N,stay:A.filter(a=>a.stay).length,lumps:A.filter(a=>a.lump).length,lost:S.b.lost,posts:S.a.posts.filter(p=>!p.free).length,states:{},under:0,wall:0,jump:[],maxY:0};
 for(const a of A)out.states[a.st]=(out.states[a.st]||0)+1;out.firstGo=Math.min(...A.map(a=>a.tl));out.lastGo=Math.max(...A.filter(a=>!a.stay).map(a=>a.tl));
 for(let f=1;f<frames;f++)for(let i=0;i<N;i++){const a=(f*N+i)*F,b=a-N*F;if(rec[a+13]<0||rec[b+13]<0)continue;if(rec[a+1]<-.001)out.under++;if(rec[a+1]<.2&&rec[a+13]>0&&FL(rec[a],rec[a+2])<.02)out.wall++;const d=Math.hypot(rec[a]-rec[b],rec[a+1]-rec[b+1],rec[a+2]-rec[b+2]);let dq=Math.abs(rec[a+3]*rec[b+3]+rec[a+4]*rec[b+4]+rec[a+5]*rec[b+5]+rec[a+6]*rec[b+6]);dq=2*Math.acos(Math.min(1,dq))*57.3;if(d>.2||dq>28)out.jump.push([+(f*REC).toFixed(2),i,+d.toFixed(3),Math.round(dq)]);}
 // feet: how far she goes sideways, and how far her steps and her way disagree, in blocks a second, of those who walk
 {const side=[],off=[],h=new V3(),q=new Q4();for(let f=1;f<frames;f++)for(let i=0;i<N;i++){const a=(f*N+i)*F,b=a-N*F;if(!A[i].K||rec[a+13]<=0||rec[b+13]<=0||rec[a+9]>=0||rec[b+9]>=0||!/walk/.test(ID[rec[a+7]])||rec[a+7]!==rec[b+7])continue;h.set(0,0,-1).applyQuaternion(q.set(rec[a+3],rec[a+4],rec[a+5],rec[a+6]));const dx=rec[a]-rec[b],dy=rec[a+1]-rec[b+1],dz=rec[a+2]-rec[b+2],n=ID[rec[a+7]],al=dx*h.x+dy*h.y+dz*h.z,sd=Math.abs(dx*h.z-dz*h.x),st=(rec[a+8]-rec[b+8])/POSE[A[i].size][n].T*(n==='walk'?A[i].K.walk:A[i].K.fast);side.push(sd/REC);off.push(Math.abs(al-st)/REC);}
  const p=(l,k)=>{l.sort((x,y)=>x-y);return +(l[Math.floor(l.length*k)]||0).toFixed(3);};out.feet={n:side.length,side:[p(side,.5),p(side,.9),p(side,.99)],off:[p(off,.5),p(off,.9),p(off,.99)]};}
 out.jumps=out.jump.length;out.jump=out.jump.slice(0,14);
 const B=S.b.A.filter(a=>a.path);out.up={start:Math.min(...B.map(a=>a.path.T[0])),lastStart:Math.max(...B.map(a=>a.path.T[0])),lastAt:Math.max(...B.map(a=>a.at)),len:B.reduce((s,a)=>s+a.path.L,0)/B.length,bad:B.reduce((s,a)=>s+a.path.bad,0)/B.length};
 let turn=0;for(const a of B)for(let i=1;i<a.path.Q.length;i++){const d=2*Math.acos(Math.min(1,Math.abs(a.path.Q[i].dot(a.path.Q[i-1]))))*57.3;if(d>45)turn++;}out.up.sharp=turn;return out;}
return {draw,check,air,her,sim,CUT,BACK,BREAK,HOLE,mouth};};
let DROP=null;                                          // (made when it is first asked for: the other acts pay nothing)
ACTS.drop=a=>{DROP=DROP||makeDrop();DROP.draw(a);};

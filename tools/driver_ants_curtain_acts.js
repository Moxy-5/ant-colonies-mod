// What is on the stage in each kind of picture. An act draws with put(...).
const ACTS={};
const DOWN=new Q4().setFromRotationMatrix(new M4().makeBasis(new V3(-1,0,0),new V3(0,0,1),new V3(0,1,0))); // head down, her back to +z
ACTS.one=a=>{put(a.size,a.pose,a.t,new V3(0,0,0),DOWN,1,1);};
const TAU=Math.PI*2,MO=D.motion;
D.roofY=2;
/** The sway of the whole and its breath: how far a point p is carried from its place at time t, into o (docs: curtain.md, "How it moves"). */
/** 1 where all hang free, 0 on the queen's back and on the floor: who stands on something does not sway. */
const freeAt=y=>{const k=Math.min(1,Math.max(0,(y-MO.stands[0])/(MO.stands[1]-MO.stands[0])));return k*k*(3-2*k);};
function carried(p,t,o){const h=Math.max(0,D.roofY-p.y),fr=freeAt(p.y),k=Math.pow(h/1.3,1.6)*fr,s=MO.sway,b=MO.breathe;
 const br=b.out*Math.sin(TAU*t/b.seconds-h*1.3)*Math.min(1,h/.4)*fr;
 return o.set(p.x+s.far[0]*k*Math.sin(TAU*t/s.seconds[0]+p.x*.7)+br*p.x,p.y-br*.18*h,p.z+s.far[1]*k*Math.sin(TAU*t/s.seconds[1]+p.x*.9+1)+br*2.2*p.z);}
/** The lean that goes with the sway, so that the chains hang along their own line. */
const leanQ=new Q4(),leanE=new T3.Euler();
function lean(p,t){const h=Math.max(.001,D.roofY-p.y),s=MO.sway,g=1.6*Math.pow(h/1.3,.6)/1.3*freeAt(p.y);
 return leanQ.setFromEuler(leanE.set(s.far[1]*g*Math.sin(TAU*t/s.seconds[1]+p.x*.9+1)*-1,0,s.far[0]*g*Math.sin(TAU*t/s.seconds[0]+p.x*.7)));}
/** The shiver, w={t:when,at:[x,y,z] where it begins}: it runs through at `speed` blocks a second and dies out with the way it has gone.
 *  stare: 0 to 1, how far a soldier has turned to whoever it is (her pose with _stare). shake: 0 to 1, how much she trembles; draw: 0 to 1, how far the mass has drawn itself in there (quick to come, slow to go). */
function shiver(p,t,w){const o={shake:0,draw:0,stare:0};if(!w)return o;const m=MO.shiver,d=Math.hypot(p.x-w.at[0],p.y-w.at[1],p.z-w.at[2]),x=t-w.t-d/m.speed,far=Math.max(0,1-d/m.reach);if(x<0)return o;
 if(x<m.seconds)o.shake=Math.sin(Math.PI*Math.pow(x/m.seconds,.45))*far;
 const g=m.stare,y=x-g.after,ease=k=>k<=0?0:k>=1?1:k*k*(3-2*k);if(d<g.reach&&y>0)o.stare=ease(y/g.in)*(1-ease((y-g.in-g.seconds)/g.out));
 const u=x/m.slow;if(u<1)o.draw=far*(u<.2?ease(u/.2):Math.pow(Math.cos((u-.2)/.8*Math.PI/2),2));return o;}
/** Drawn in: up towards the roof and in towards the middle, the more the lower. */
function pulled(p,k){k*=freeAt(p.y);if(k){const m=MO.shiver,h=D.roofY-p.y;const q=Math.min(1,h/.6);p.y+=k*m.up*h;p.x*=1-k*q*m.in_;p.z*=1-k*q*m.in_*1.6;}return p;}
const SL=D.slots.map(s=>({...s,p:new V3(...s.at),q:new Q4(...s.turn)}));
const COUNTS=D.counts;
const openAt=(s,n)=>{const c=COUNTS;if(n<=c[0])return s.open[0]??.5;for(let i=1;i<c.length;i++)if(n<=c[i]){const a=s.open[i-1]??s.open[i]??.5,b=s.open[i]??a;return a+(b-a)*(n-c[i-1])/(c[i]-c[i-1]);}return s.open[c.length-1]??.5;};
const here=new V3(),turned=new Q4(),jit=new Q4(),jitE=new T3.Euler();
let GIVE=null;                                          // {slot: how far she gives way under a new one}
/** The first n of the curtain at time t. w: a shiver. dx: moved aside. only(i): which ones. */
function hang(n,t,dx=0,only=null,w=null){for(let i=0;i<Math.min(n,SL.length);i++){if(only&&!only(i))continue;const s=SL[i];carried(s.p,t,here);turned.copy(lean(s.p,t)).multiply(s.q);
  const k=shiver(s.p,t,w);let e=0;if(k.shake){const m=MO.shiver,a=TAU*m.hertz*t+s.p.x*11+s.p.y*17+s.p.z*7;here.x+=k.shake*m.far*Math.sin(a);here.z+=k.shake*m.far*Math.cos(a*.83);
   turned.multiply(jit.setFromEuler(jitE.set(k.shake*m.turn*Math.sin(a*.9),k.shake*m.turn*Math.cos(a),0)));e=k.shake*.35;}
  pulled(here,k.draw);
  if(GIVE&&GIVE[i])here.y-=GIVE[i];
  here.x+=dx;const pose=s.alone&&n<=s.alone[1]?s.alone[0]:s.pose,T=POSE[s.size][pose].T,g=k.stare&&s.size==='soldier'&&POSE.soldier[s.pose+'_stare']?s.pose+'_stare':null;put(s.size,pose,t+s.phase*T+e,here,turned,openAt(s,n),1,g,t+s.phase*3,g?k.stare:0);}}
/** Those who climb about over the first n. */
const qa=new Q4(),qb=new Q4(),va=new V3(),vb=new V3();
function climbers(n,t,dx=0,many=99,sh=null){let key=0;for(const c in D.walks)if(n>=+c)key=+c;if(!key)return;(D.walks[key]||[]).slice(0,many).forEach((w,i)=>{const P=POSE[w.size][w.pose],N=w.path.length,u=((t/w.seconds+i*.37)%1+1)%1*N,a=Math.floor(u)%N,b=(a+1)%N,k=u-Math.floor(u),A=w.path[a],B=w.path[b];
  va.set(A[0],A[1],A[2]).lerp(vb.set(B[0],B[1],B[2]),k);qa.set(A[3],A[4],A[5],A[6]).slerp(qb.set(B[3],B[4],B[5],B[6]),k);carried(va,t,here);pulled(here,shiver(va,t,sh).draw);here.x+=dx;
  const sa=A[7],sb=b?B[7]:w.steps;put(w.size,w.pose,(sa+(sb-sa)*k)*P.T,here,qa,.95,1);});}
/** The roots hang from the roof too: the ones the ants hold on to go with them. */
const rp=new V3(),ROOT0=ROOTS_MOVE?ROOTS_MOVE.geometry.attributes.position.array.slice():null;
function roots(t,sh=null,only=1){if(!ROOTS_MOVE)return;const a=ROOTS_MOVE.geometry.attributes.position;for(let i=0;i<ROOT0.length;i+=3){rp.set(ROOT0[i],ROOT0[i+1],ROOT0[i+2]);carried(rp,t,here);pulled(here,shiver(rp,t,sh).draw*only);a.array[i]=here.x;a.array[i+1]=here.y;a.array[i+2]=here.z;}a.needsUpdate=true;}
const FLAT=(yaw)=>new Q4().setFromAxisAngle(new V3(0,1,0),yaw);
function queen(t,x=0,z=.05,yaw=Math.PI*.5+.18){put('queen','idle',t,new V3(x,0,z),FLAT(yaw),.8,1);}
ACTS.day=a=>{queen(a.t);roots(a.t,a.shiver);hang(a.n,a.t,0,null,a.shiver);climbers(a.n,a.t,0,99,a.shiver);if(a.court!==false)court(a.t);};
// --- on the floor round the queen: eggs and grubs in little heaps, and the small ones who look after them
const BROOD=(()=>{const rnd=seeded(4711),out=[];for(const [cx,cz,n] of [[-.55,.42,7],[.45,.45,9],[.15,-.42,6],[-.95,-.05,4]])for(let i=0;i<n;i++){const a=rnd()*TAU,d=Math.sqrt(rnd())*.13;out.push({p:new V3(cx+d*Math.cos(a)*1.3,-.004+(d<.05?.03:0),cz+d*Math.sin(a)),yaw:rnd()*TAU,ph:rnd()});}return out;})();
const NURSES=(()=>{const rnd=seeded(99),out=[];for(let i=0;i<16;i++){const b=BROOD[Math.floor(rnd()*BROOD.length)].p,a=rnd()*TAU,d=.13+rnd()*.1;out.push({size:rnd()<.7?'small':'medium',p:new V3(b.x+d*Math.cos(a)*1.4,0,b.z+d*Math.sin(a)),yaw:Math.atan2(d*Math.cos(a),d*Math.sin(a))+(rnd()-.5)*.8,ph:rnd()});}return out;})();
const RUNS=(()=>{const rnd=seeded(2024),out=[];for(let i=0;i<14;i++)out.push({size:rnd()<.6?'small':'medium',a:1.22+rnd()*.3,b:.68+rnd()*.3,turn:rnd()<.5?-1:1,ph:rnd(),wob:rnd()*6,x:(rnd()-.5)*.3});return out;})();
/** Those who run round the queen: a closed way each, the clip kept to the ground she covers. */
function runners(t,open=.85){for(const r of RUNS){const L=TAU*Math.sqrt((r.a*r.a+r.b*r.b)/2),v=r.size==='small'?.42:.55,pos=u=>{const w=TAU*u*r.turn;return [r.x+r.a*Math.cos(w)+.05*Math.sin(5*w+r.wob),r.b*Math.sin(w)+.04*Math.sin(4*w+r.wob*2)];};
  const u=t*v/L+r.ph,p=pos(u),q=pos(u+.004);const yaw=Math.atan2(-(q[0]-p[0]),-(q[1]-p[1]));put(r.size,'walk',t*v/(7.3*KIND[r.size].unit)*POSE[r.size].walk.T+r.ph*3,new V3(p[0],0,p[1]+.05),FLAT(yaw),open,1);}}
function court(t){runners(t);for(const b of BROOD)put('grub','curl',t+b.ph*5,b.p,FLAT(b.yaw),.8,.6);for(const n of NURSES)put(n.size,'idle',t+n.ph*POSE[n.size].idle.T,n.p,FLAT(n.yaw),.85,1);}
// --- one ant joins: she runs down over a chain, past its last ant, lets herself down till only her hind claws hold, and hangs
const basisQ=(head,back)=>{const z=head.clone().normalize().negate(),y=back.clone().addScaledVector(z,-back.dot(z)).normalize(),x=y.clone().cross(z);return new Q4().setFromRotationMatrix(new M4().makeBasis(x,y,z));};
const midOf=(size,q)=>{const u=KIND[size].unit;return new V3(0,3*u,u).applyQuaternion(q);};
SL.forEach(s=>s.mid=s.p.clone().add(midOf(s.size,s.q)));
/** The way down to slot j: over the one she will hang on, the one that hangs on, and so on; o: the side she comes down on. */
function wayTo(j,o,up=6){const out=[SL[j].mid.clone()];let i=j;for(let k=0;k<up;k++){const hs=SL[i].holds.filter(h=>SL[h].mid.y>SL[i].mid.y+.02&&SL[h].size!=='grub');
  if(!hs.length){let b=-1,v=-9;for(let q=0;q<Math.min(1000,SL.length);q++){const m=SL[q].mid,c=SL[i].mid,dy=m.y-c.y,d=Math.hypot(m.x-c.x,(m.z-c.z)*.6);if(SL[q].size==='grub'||SL[q].size==='soldier'||dy<.08||dy>.2||d>.16)continue;const w=m.dot(o)*3-d-Math.abs(dy-.13)*2;if(w>v){v=w;b=q;}}if(b<0)break;hs.push(b);} // (no holder higher up: the one most in front)
  i=hs.reduce((a,b)=>Math.hypot(SL[a].mid.x-SL[i].mid.x,SL[a].mid.z-SL[i].mid.z)<Math.hypot(SL[b].mid.x-SL[i].mid.x,SL[b].mid.z-SL[i].mid.z)?a:b);
  out.unshift(SL[i].mid.clone().addScaledVector(o,SL[i].size==='soldier'?.10:.072));}
 return new T3.CatmullRomCurve3(out,false,'centripetal');}
const JOIN={};
function joins(j,t,t0,o=new V3(0,0,1),pace=.17,n=1000){const s=SL[j],J=JOIN[j]||(JOIN[j]={c:wayTo(j,o,6)}),c=J.c,L=c.getLength(),last=.13,Tc=(L-last)/pace,P=POSE[s.size];
 let x=t-t0,u,q,pose='climb',pt=x*pace/(3.2/.62*KIND[s.size].unit)*P.climb.T,pose2=null,t2=0,mix=0;
 if(x<0)return false;
 if(x<Tc)u=x*pace/L;else{const k=Math.min(1,(x-Tc)/1.6),e=k*(2-k);u=(L-last+last*e)/L;mix=Math.min(1,(x-Tc)/.3);pose2='hook_on';t2=Math.min(1.599,x-Tc);
  if(x-Tc>1.6){const k2=Math.min(1,(x-Tc-1.6)/.5);pose='hook_on';pt=1.599;pose2=s.pose;t2=t+s.phase*P[s.pose].T;mix=k2*k2*(3-2*k2);}}
 const catchT=x-Tc-1.15,dip=catchT>0?.03*Math.exp(-3.2*catchT)*Math.sin(Math.min(Math.PI*3,9*catchT)):0; // she lets go in front, drops a little, the claws catch, and the chain gives
 GIVE={};{let i=j,f=.75;for(let k=0;k<4;k++){const h=SL[i].holds.filter(h=>SL[h].mid.y>SL[i].mid.y+.02);if(!h.length)break;for(const q of h)GIVE[q]=dip*f;i=h[0];f*=.6;}}
 const p=c.getPointAt(Math.min(1,Math.max(0,u))),g=c.getTangentAt(Math.min(1,Math.max(0,u)));q=basisQ(g,o);const e=Math.min(1,Math.max(0,(x-Tc)/1.5));q.slerp(s.q,e*e*(3-2*e));
 carried(p,t,here);here.y-=dip;here.sub(midOf(s.size,q));put(s.size,pose,pt,here,q,.95,1,pose2,t2,mix);return true;}
/** The ends of the long thin chains: slots nobody hangs on, the lowest first. */
const ENDS=(()=>{const held=new Set();SL.forEach(s=>s.holds.forEach(h=>held.add(h)));return SL.map((s,i)=>i).filter(i=>!held.has(i)&&SL[i].layer==='core'&&SL[i].size!=='grub').sort((a,b)=>SL[a].mid.y-SL[b].mid.y);})();
window.ends=()=>ENDS.map(i=>[i,SL[i].size,...SL[i].mid.toArray().map(v=>+v.toFixed(3))]);
ACTS.close=a=>{queen(a.t);roots(a.t,a.shiver);const j=a.joins;GIVE=null;if(j!=null)joins(j,a.t,a.t0,new V3(...(a.side||[0,0,1])));hang(a.n,a.t,0,i=>i!==j,a.shiver);climbers(a.n,a.t,0,99,a.shiver);GIVE=null;court(a.t);};
// where they lie after a fright (slot.fallen): only to look at it
ACTS.fallen=a=>{queen(a.t);SL.slice(0,a.n).forEach(s=>{const f=s.fallen;put(s.size,s.size==='grub'?'curl':'idle',a.t+s.phase*3,new V3(f[0],f[1],f[2]),FLAT(f[3]),.8,1);});};

// What is on the stage in each kind of picture. An act draws with put(...).
const ACTS={};
const DOWN=new Q4().setFromRotationMatrix(new M4().makeBasis(new V3(-1,0,0),new V3(0,0,1),new V3(0,1,0))); // head down, her back to +z
ACTS.one=a=>{put(a.size,a.pose,a.t,new V3(0,0,0),DOWN,1,1);};
const TAU=Math.PI*2,MO=D.motion;
/** Where the hanging mass carries a point p at time t: the sway of the whole and its breath (docs: curtain.md, "How it moves"). */
function carried(p,t,o){const h=Math.max(0,D.roofY-p.y),k=Math.pow(h/1.3,1.6);
 const s=MO.sway,b=MO.breathe,br=b.in_out*Math.sin(TAU*(t/b.seconds)-h*1.3)*Math.min(1,h/.4);
 o.set(p.x+s.far[0]*k*Math.sin(TAU*t/s.seconds[0]+p.x*.7)+br*p.x*1.2,p.y,p.z+s.far[1]*k*Math.sin(TAU*t/s.seconds[1]+p.x*.9+1)+br*p.z*3);return o;}
D.roofY=2;
const SL=D.slots.map(s=>({...s,p:new V3(...s.at),q:new Q4(...s.turn)}));
const openAt=(s,n)=>{const c=[100,250,500,1000];if(n<=c[0])return s.open[0]??.5;for(let i=1;i<4;i++)if(n<=c[i]){const a=s.open[i-1]??s.open[i]??.5,b=s.open[i]??a;return a+(b-a)*(n-c[i-1])/(c[i]-c[i-1]);}return s.open[3]??.5;};
const here=new V3();
function hang(n,t,dx=0,only=null){for(let i=0;i<Math.min(n,SL.length);i++){if(only&&!only(i))continue;const s=SL[i];carried(s.p,t,here);here.x+=dx;const T=POSE[s.size][s.pose].T;
  put(s.size,s.pose,t+s.phase*T,here,s.q,openAt(s,n),1);}}
const FLAT=(yaw)=>new Q4().setFromAxisAngle(new V3(0,1,0),yaw);
function queen(t,x=0,z=.05,yaw=Math.PI*.5+.18){put('queen','idle',t,new V3(x,0,z),FLAT(yaw),.8,1);}
ACTS.day=a=>{queen(a.t);hang(a.n,a.t);};

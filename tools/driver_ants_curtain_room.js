// The room: a hollow dug out under a tree in cubes of 4 pixels, open at the front as if a player had dug in from there. Roof at 2, floor at 0.
const ROOM=new T3.Group();scene.add(ROOM);
const seeded=s=>()=>{s=(s*16807)%2147483647;return s/2147483647};
function soilTex(cols,seed){const rnd=seeded(seed),cv=document.createElement('canvas');cv.width=cv.height=64;const g=cv.getContext('2d');
 for(let y=0;y<64;y++)for(let x=0;x<64;x++){const k=rnd();let i=0,s=0;for(;i<cols.length-1;i++){s+=cols[i][3];if(k<s)break;}g.fillStyle=`rgb(${cols[i].slice(0,3).join()})`;g.fillRect(x,y,1,1);}
 const t=new T3.CanvasTexture(cv);t.magFilter=T3.NearestFilter;t.minFilter=T3.NearestMipmapLinearFilter;t.anisotropy=4;t.wrapS=t.wrapT=T3.RepeatWrapping;return t;}
const noise=(x,y,z)=>{const s=Math.sin(x*127.1+y*311.7+z*74.7)*43758.5453;return s-Math.floor(s);};
const smoothN=(x,y,z)=>{let s=0;const a=Math.floor(x),b=Math.floor(y),c=Math.floor(z),f=v=>v*v*(3-2*v),u=f(x-a),v=f(y-b),w=f(z-c);
 for(let i=0;i<8;i++){const p=i&1,q=i>>1&1,r=i>>2&1;s+=noise(a+p,b+q,c+r)*(p?u:1-u)*(q?v:1-v)*(r?w:1-w);}return s;};
function solid(i,j,k){const x=(i+.5)/4,y=(j+.5)/4,z=(k+.5)/4;
 if(y<0)return true;if(z>1.5)return false;
 const n=smoothN(x*1.7+9,y*1.9+3,z*1.7+5)-.5;
 if(y>2)return true;
 const w=2.0-.34*Math.pow(Math.max(0,y-1.1),1.5)-(z>.9?.25:0)+n*.7,d=1.42+n*.5;
 if(Math.abs(x)>w)return true;if(z<-d)return true;
 if(Math.abs(x)>1.45&&z<-.95+n)return true;
 return false;}
function quads(P,N,U,C,p,n,uv,c){for(const i of [0,1,2,0,2,3]){P.push(...p[i]);N.push(...n);U.push(...uv[i]);C.push(c[i],c[i],c[i]);}}
function meshOf(P,N,U,C,tex){const g=new T3.BufferGeometry();g.setAttribute('position',new T3.Float32BufferAttribute(P,3));g.setAttribute('normal',new T3.Float32BufferAttribute(N,3));
 g.setAttribute('uv',new T3.Float32BufferAttribute(U,2));g.setAttribute('color',new T3.Float32BufferAttribute(C,3));const m=new T3.Mesh(g,roomMat(tex));ROOM.add(m);return m;}
if(D.bare)scene.background=new T3.Color(0xb9a27c);
else{
 const P=[],N=[],Uv=[],C=[],A=1/4;
 const DIRS=[[1,0,0,.62],[-1,0,0,.62],[0,1,0,1],[0,-1,0,.5],[0,0,1,.8],[0,0,-1,.8]];
 const s=(i,j,k)=>solid(i,j,k)?1:0;
 for(let i=-26;i<26;i++)for(let j=-2;j<15;j++)for(let k=-10;k<(j<0?30:7);k++){if(!solid(i,j,k))continue;
  for(const [a,b,c,sh] of DIRS){if(solid(i+a,j+b,k+c))continue;
   const n=[a,b,c],u=a?[0,0,1]:[1,0,0],v=b?[0,0,1]:[0,1,0],p=[],uv=[],col=[];
   for(const [e,f] of [[0,0],[1,0],[1,1],[0,1]]){const q=[i+(a>0?1:0)+u[0]*e+v[0]*f,j+(b>0?1:0)+u[1]*e+v[1]*f,k+(c>0?1:0)+u[2]*e+v[2]*f];p.push(q.map(t=>t*A));
    // corner shade: how many of the four cubes in front of this corner are soil
    let o=0;for(const e2 of [0,-1])for(const f2 of [0,-1]){const w=[i,j,k].map((t,x)=>t+n[x]);const du=(e?1:0)+e2,dv=(f?1:0)+f2;o+=s(w[0]+u[0]*du+v[0]*dv,w[1]+u[1]*du+v[1]*dv,w[2]+u[2]*du+v[2]*dv);}
    col.push(sh*(1-.17*o)*(.93+.14*noise(i,j,k)));uv.push(a?[q[2]/16,q[1]/16]:b?[q[0]/16,q[2]/16]:[q[0]/16,q[1]/16]);}
   quads(P,N,Uv,C,p,n,uv,col);}}
 meshOf(P,N,Uv,C,soilTex([[146,96,66,.30],[128,82,56,.28],[162,110,76,.18],[112,71,49,.14],[176,126,90,.06],[96,62,44,.04]],7));
 // the roots: pale, a chain of little beams, the ones the ants hang on (from the file) and thin ones at the edges
 const RP=[],RN=[],RU=[],RC=[];
 const beam=(a,b,w,t)=>{const A=new V3(...a),B=new V3(...b),d=B.clone().sub(A),len=d.length();d.normalize();const x=new V3(0,0,1).cross(d).normalize(),z=d.clone().cross(x);
  const c=(e,s,f)=>A.clone().addScaledVector(d,e*(len+w*.35)).addScaledVector(x,s*w/2).addScaledVector(z,f*w/2).toArray();
  for(const [s1,f1,s2,f2,n,sh] of [[-1,1,1,1,z,.88],[1,1,1,-1,x,.7],[1,-1,-1,-1,z.clone().negate(),.88],[-1,-1,-1,1,x.clone().negate(),.7]])
   quads(RP,RN,RU,RC,[c(0,s1,f1),c(0,s2,f2),c(1,s2,f2),c(1,s1,f1)],n.toArray(),[[t,0],[t+w/4,0],[t+w/4,len/4],[t,len/4]],[sh,sh,sh,sh]);
  quads(RP,RN,RU,RC,[c(1,-1,1),c(1,1,1),c(1,1,-1),c(1,-1,-1)],d.toArray(),[[t,0],[t+w/4,0],[t+w/4,w/4],[t,w/4]],[.6,.6,.6,.6]);};
 for(const [q,rt] of D.roots.entries())rt.points.forEach((p,i)=>{const o=rt.points[i+1];if(o){const w=rt.width*(1-.55*i/rt.points.length);beam(p,o,w,q*.13+i*.07);
   if(i>2&&noise(q,i,3)>.62){const e=[p[0]+(noise(q,i,1)-.5)*.3,p[1]-.10-.1*noise(q,i,2),p[2]+(noise(q,i,4)-.5)*.3];beam(p,e,w*.5,.3);}}});
 const rnd=seeded(77);for(let n=0;n<34;n++){const side=rnd()<.5?-1:1;let p=[side*(1.05+rnd()*.95),2.02,-1.2+rnd()*2.6],dx=0,dz=0;const L=3+Math.floor(rnd()*8),w=.014+rnd()*.02;
  for(let i=0;i<L;i++){dx=dx*.7+(rnd()-.5)*.09;dz=dz*.7+(rnd()-.5)*.09;const q=[p[0]+dx,p[1]-.075,p[2]+dz];beam(p,q,w*(1-i/L*.5),rnd());p=q;}}
 meshOf(RP,RN,RU,RC,soilTex([[201,176,133,.4],[184,156,113,.3],[218,196,154,.2],[164,134,94,.1]],31));
}

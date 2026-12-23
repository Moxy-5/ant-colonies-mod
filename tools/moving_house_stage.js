// Draws the film "Moving house": the land (moving_house_world.js) in pixel colours worked out in the shader, 16 to a block, a low sun that casts real shadows, and hundreds of ants,
// one instanced mesh per size and bone. An ant's body comes from her clips; her feet stand exactly where they are told (the leg solver is that of driver_ants.py).
// Ant space: her model's units, she faces -z, +x is her true right, y up (the file's x is mirrored, so the file's "leg_l" is her true right: SIDE here is the only place that knows).
// The whole of window.STAGE is listed at the foot of this file.
(()=>{'use strict';
const T3=THREE,V3=T3.Vector3,Q4=T3.Quaternion,M4=T3.Matrix4,W=D.w,H=D.h,SS=D.ss||1,RAD=Math.PI/180;
const r=new T3.WebGLRenderer({antialias:true,preserveDrawingBuffer:true,powerPreference:'high-performance'});r.setPixelRatio(SS);r.setSize(W,H);r.outputEncoding=T3.LinearEncoding;r.autoClear=false;document.body.appendChild(r.domElement);
const scene=new T3.Scene(),casts=new T3.Scene(),antCasts=new T3.Scene();for(const s of [scene,casts,antCasts])s.autoUpdate=true;
const cam=new T3.PerspectiveCamera(40,W/H,.015,400);
// ================================================================ light
const U={eye:{value:new V3()},sun:{value:new V3()},sunCol:{value:new V3()},disc:{value:new V3()},moon:{value:new V3()},sky0:{value:new V3()},sky1:{value:new V3()},glow:{value:new V3()},amb:{value:new V3()},low:{value:new V3()},
 night:{value:0},time:{value:0},expo:{value:1},haze:{value:.014},
 mapA:{value:null},mapB:{value:null},mapT:{value:null},matA:{value:new M4()},matB:{value:new M4()},matT:{value:new M4()},texA:{value:.01},texB:{value:.02},spanA:{value:60},spanT:{value:4},
 vol:{value:null},volAt:{value:new V3()},volSize:{value:new V3(1,1,1)},worn:{value:null},wornAt:{value:new T3.Vector4(0,0,1,1)}};
// k: 0 late golden sun, .5 dusk, 1 first night with a moon. Colours are linear light.
const KEYS=[
 {k:0,  el:25,sun:[2.75,1.62,.80],sky0:[.86,.62,.42],sky1:[.20,.34,.60],glow:[1.0,.46,.13],amb:[.33,.37,.48],low:[.21,.16,.12],expo:.80,night:0},
 {k:.3, el:17,sun:[2.9,1.32,.50], sky0:[.86,.48,.28],sky1:[.16,.24,.48],glow:[1.3,.45,.10], amb:[.31,.32,.46],low:[.20,.14,.105],expo:.84,night:0},
 {k:.5, el:14,sun:[1.8,.74,.33],  sky0:[.72,.35,.27], sky1:[.11,.16,.38],glow:[1.3,.36,.08], amb:[.27,.265,.43],low:[.16,.115,.11],expo:.95,night:.12},
 {k:.62,el:14,sun:[.0,.0,.0],     sky0:[.52,.27,.30], sky1:[.07,.11,.30],glow:[.95,.25,.08], amb:[.25,.265,.47],low:[.12,.105,.125],expo:1.1,night:.45},
 {k:1,  el:14,sun:[.27,.40,.72], sky0:[.085,.115,.225],sky1:[.014,.026,.085],glow:[.15,.065,.055],amb:[.10,.138,.285],low:[.045,.055,.10],expo:1.25,night:1}];
const AZ=[.30,-.954],MOON=new V3(-.42,.78,-.55).normalize();let kNow=0;
// fill: more light in the shadows, for a scene that plays in the dark of a tree.
function light(k,fill=1){kNow=k=Math.min(1,Math.max(0,k));let i=0;while(i<KEYS.length-2&&KEYS[i+1].k<k)i++;const a=KEYS[i],b=KEYS[i+1],f=(k-a.k)/(b.k-a.k),n=(p)=>a[p]+(b[p]-a[p])*f,v=(p,o)=>o.set(...a[p].map((x,j)=>x+(b[p][j]-x)*f));
 v('sun',U.sunCol.value);v('sky0',U.sky0.value);v('sky1',U.sky1.value);v('glow',U.glow.value);v('amb',U.amb.value);v('low',U.low.value);U.amb.value.multiplyScalar(fill);U.low.value.multiplyScalar(fill);U.expo.value=n('expo');U.night.value=n('night');
 const e=n('el')*RAD,s=e-Math.max(0,k-.1)*24*RAD;U.disc.value.set(AZ[0]*Math.cos(s),Math.sin(s),AZ[1]*Math.cos(s));if(k<=.62)U.sun.value.set(AZ[0]*Math.cos(e),Math.sin(e),AZ[1]*Math.cos(e));else U.sun.value.copy(MOON);U.moon.value.copy(MOON);}
const COMMON=`precision highp sampler3D;
 uniform vec3 eye,sun,sunCol,disc,moon,sky0,sky1,glow,amb,low;uniform float night,time,expo,haze;
 uint hu(uvec3 v){v=v*1664525u+1013904223u;v.x+=v.y*v.z;v.y+=v.z*v.x;v.z+=v.x*v.y;v^=v>>16u;v.x+=v.y*v.z;v.y+=v.z*v.x;v.z+=v.x*v.y;return v.x^v.z;}
 float h3(ivec3 p){return float(hu(uvec3(p+ivec3(40000)))>>8u)/16777216.;}
 vec3 lin(vec3 c){return c*c*(c*.305306+.682171)+c*.012523;}
 vec3 skyOf(vec3 d){float h=max(d.y,0.);vec3 c=mix(sky0,sky1,pow(smoothstep(0.,.75,h),.55));vec2 f=normalize(d.xz+1e-5),g=normalize(disc.xz);float a=max(0.,dot(f,g));
  return c+glow*(pow(a,5.)*exp(-h*4.5)*.62+pow(max(0.,dot(d,normalize(vec3(disc.x,max(disc.y,.0),disc.z)))),60.)*.7);}
 vec3 far(vec3 c,vec3 p){vec3 d=p-eye;float l=length(d);d/=l;float k=1.-exp(-pow(l*haze,1.55));return mix(c,skyOf(vec3(d.x,max(0.,d.y*.6)+.012,d.z)),k);}
 vec3 done(vec3 c){c=mix(c,dot(c,vec3(.3,.55,.15))*vec3(.70,.93,1.42),night*.58)*expo;       // (at night the eye loses the colours)
  c=(c*(2.51*c+.03))/(c*(2.43*c+.59)+.14);c=clamp(c,0.,1.);return pow(c,vec3(1./2.2));}`;
const LIT=`uniform sampler2D mapA,mapB,mapT;uniform mat4 matA,matB,matT;uniform float texA,texB,spanA,spanT;uniform sampler3D vol;uniform vec3 volAt,volSize;
 float tap(sampler2D m,vec2 uv,float z){return step(z,texture2D(m,uv).r);}
 float soften(sampler2D m,vec3 q){vec2 n=vec2(textureSize(m,0)),p=q.xy*n-.5,f=fract(p),b=floor(p);float s=0.,w=0.;                  // a tent four texels wide
  for(int y=-1;y<=2;y++)for(int x=-1;x<=2;x++){vec2 o=vec2(x,y);vec2 a=max(vec2(0.),2.-abs(o-f));float g=a.x*a.y;s+=g*tap(m,(b+o+.5)/n,q.z);w+=g;}return s/w;}
 float shade(vec3 p,vec3 n){float g=1.-max(0.,dot(n,sun));vec3 q=(matA*vec4(p+n*(texA*(1.2+2.4*g)+.0012),1.)).xyz,e=abs(q-.5);float k=smoothstep(.44,.49,max(e.x,e.y));float s=k<1.?soften(mapA,q):1.;
  if(k>0.){vec3 w=(matB*vec4(p+n*texB*(1.2+2.4*g),1.)).xyz;vec3 c=abs(w-.5);float t=max(c.x,c.y)<.49?soften(mapB,w):1.;s=mix(s,t,k);}return s;}
 float open_(vec3 p){vec3 q=(p-volAt)/volSize,e=abs(q-.5);float k=smoothstep(.47,.5,max(max(e.x,e.y),e.z));return mix(texture(vol,clamp(q,0.,1.)).r,1.,k);}
 // what stands close over a place, seen from straight above: the soft shade under a body
 float under(vec3 p){vec3 q=(matT*vec4(p+vec3(0.,.002,0.),1.)).xyz;vec3 e=abs(q-.5);if(max(e.x,e.y)>.49)return 1.;float s=0.,w=0.;vec2 u=vec2(1./spanT);
  for(int i=0;i<16;i++){float a=float(i)*2.39996,d=sqrt((float(i)+.5)/16.);float z=texture2D(mapT,q.xy+vec2(cos(a),sin(a))*d*.045*u).r;float up=(q.z-z)*60.;s+=step(.0005,up)*(1.-smoothstep(.05,.30,up))*(1.2-d);w+=1.2-d;}return 1.-.62*s/w;}`;
// ================================================================ the land
const MATS=['grass','dirt','bark','stone','leaves','water','soil','tuft','pod'];
const landMat=new T3.ShaderMaterial({uniforms:U,side:T3.DoubleSide,vertexShader:`attribute vec4 info;varying vec3 vP,vL,vN,vM;varying vec4 vI;
 void main(){vL=position;vN=normal;vI=vec4(info.xyz,floor(info.w+.5));vM=normalize(mat3(modelMatrix)*normal);vec4 p=modelMatrix*vec4(position,1.);vP=p.xyz;gl_Position=projectionMatrix*viewMatrix*p;}`,
 fragmentShader:`varying vec3 vP,vL,vN,vM;varying vec4 vI;uniform sampler2D worn;uniform vec4 wornAt;${COMMON}${LIT}
 float bare(vec2 xz){vec2 q=(xz-wornAt.xy)/wornAt.zw;if(q.x<0.||q.y<0.||q.x>1.||q.y>1.)return 0.;return texture2D(worn,q).r;}
 vec3 pick(vec3 a,vec3 b,vec3 c,vec3 d,float h){return h<.34?a:h<.62?b:h<.86?c:d;}
 float blot(ivec3 c){return h3(c+ivec3(0,0,900))<.55?h3(ivec3(c.x>>1,c.y,c.z)):h3(c);}                                      // some pixels go in pairs, as in the game's own soil
 vec3 dirt(float h){return pick(vec3(.60,.405,.285),vec3(.55,.365,.255),vec3(.65,.445,.315),vec3(.505,.33,.23),h);}
 vec3 trod(float h){return pick(vec3(.665,.53,.41),vec3(.625,.49,.375),vec3(.70,.57,.45),vec3(.585,.45,.34),h);}
 vec3 grass(float h){return pick(vec3(.655,.63,.37),vec3(.605,.59,.335),vec3(.71,.675,.42),vec3(.55,.55,.305),h);}
 // one pixel of a face; c: its place on the face, l: which face; a: see-through
 vec4 texel(ivec2 c,int l,int m,vec3 n){ivec3 k=ivec3(c,l);float h=blot(k),a=1.;vec3 o;
  if(m==0){vec2 q=(vec2(c)+.5)/16.;
   if(abs(n.y)>.5){o=bare(q)>.5?trod(h):grass(h);}
   else{vec2 xz=(abs(n.x)>.5?vec2(vL.x-n.x*.03,q.x):vec2(q.x,vL.z-n.z*.03));float d=(vI.y-q.y)*16.;float f=2.+floor(h3(ivec3(c.x,l,7))*3.2)+(h3(ivec3(c.x>>1,l,9))<.3?1.:0.);bool b=bare(xz)>.5;
    o=d<f&&!b?grass(h)*(d>f-1.?.80:.93):dirt(h);if(b&&d<1.)o=trod(h);if(!b&&d>=f&&d<f+1.)o*=.86;}}
  else if(m==1)o=dirt(h);
  else if(m==2||m==8){int g=int(vI.z+.5);bool end=g==0?abs(n.x)>.5:g==1?abs(n.y)>.5:abs(n.z)>.5;bool turn=!end&&(g==0||(g==2&&abs(n.x)>.5));                // bark: long dashes along the grain
   ivec2 s=turn?c:c.yx;                                                                                                                                 // s.x along, s.y across
   if(end){float q=h3(ivec3(c>>1,l+5));o=mix(vec3(.47,.40,.32),vec3(.58,.50,.40),.35*h+.65*q);}
   else{int w=s.y;float r0=h3(ivec3(w>>1,l,3));int len=5+int(r0*7.);float seg=h3(ivec3((s.x+int(r0*40.))/len+900,w>>(r0<.5?1:0),l)),fine=h3(ivec3(s.x>>2,w,l+77));
    o=seg<.17?vec3(.315,.265,.215):seg<.42?vec3(.435,.375,.31):seg<.74?vec3(.50,.44,.365):seg<.92?vec3(.555,.49,.41):vec3(.61,.545,.455);o*=.93+.13*fine;}
   if(m==8){o=mix(vec3(.40,.275,.185),vec3(.56,.40,.27),h);}}
  else if(m==3)o=pick(vec3(.56,.53,.50),vec3(.62,.59,.55),vec3(.50,.475,.45),vec3(.67,.635,.59),h);
  else if(m==4){float q=h3(ivec3(c>>1,l));a=h3(k+ivec3(3,1,4))<.24?0.:1.;o=pick(vec3(.40,.44,.20),vec3(.33,.375,.165),vec3(.48,.51,.25),vec3(.27,.31,.14),.6*h+.4*q);}
  else if(m==6){float t=h3(ivec3(floor(vL*4.-n*.1)));o=dirt(h)*(.98+.22*t);}
  else o=vec3(.3);
  return vec4(lin(o),a);}
 vec4 blade(){vec2 c=floor(vec2((vI.x-10.)*12.,vI.y*16.));int s1=int(floor(vI.w+.5));float tall=vI.z*16.,s=float(s1);float a=0.;vec3 o=vec3(0.);                       // a tuft: thin blades that lean out
  for(int i=0;i<8;i++){float r0=h3(ivec3(i,int(s),1)),r1=h3(ivec3(i,int(s),2)),r2=h3(ivec3(i,int(s),3));float top=tall*(.42+.58*r1),k=c.y/max(1.,top);if(c.y>=top)continue;float x=floor(2.5+7.*r0+(r2-.5)*8.*k*k);
   if(abs(c.x-x)<.5){a=1.;o=mix(vec3(.47,.455,.25),mix(vec3(.69,.62,.40),vec3(.61,.58,.34),r2),k)*(.9+.2*r0);if(k>.82&&r1>.6)o=vec3(.75,.66,.45);}}return vec4(lin(o),a);}
 void main(){vec3 n=normalize(vM);bool back=dot(n,eye-vP)<0.;int m=int(vI.x+.5);vec3 alb;float a=1.,wrap=0.;
  if(m>=10){vec4 b=blade();if(b.a<.5)discard;alb=b.rgb;n=vec3(0.,1.,0.);wrap=.15;}
  else{vec3 f=vN;vec2 uv=abs(f.x)>.5?vL.zy:abs(f.y)>.5?vL.xz:vL.xy;float dp=dot(vL,abs(f));int l=int(floor(dp*8.+.25))*7+(abs(f.x)>.5?1:abs(f.y)>.5?2:3)*4000;
   if(m==5){vec2 p=floor(vP.xz*16.)/16.;vec3 d=normalize(vP-eye);float q=sin(p.x*5.+p.y*2.+time*.9)+sin(p.y*6.3-p.x*3.1-time*.7)+1.4*h3(ivec3(floor(vP.xz*16.),1));
    vec3 e=reflect(d,normalize(vec3(.03*q-.05,1.,.02*q)));float fr=.10+.75*pow(1.-max(0.,-d.y),3.);vec3 deep=lin(vec3(.20,.27,.27)+.035*step(1.6,q))*(amb*1.4+sunCol*.10);
    vec3 c=mix(deep,skyOf(vec3(e.x,abs(e.y),e.z)),fr)*mix(.45,1.,open_(vP+vec3(0.,.1,0.)));c+=sunCol*.05*step(2.4,q)*shade(vP,vec3(0.,1.,0.));gl_FragColor=vec4(done(far(c,vP)),1.);return;}
   vec2 p=uv*16.+.0005;vec2 w=fwidth(uv*16.);float ww=max(w.x,w.y);ivec2 c=ivec2(floor(p-.5));vec2 t=clamp((fract(p-.5)-.5)/max(w,vec2(1e-4))+.5,0.,1.);          // sharp pixels, their edges one screen pixel soft
   if(m==4){vec4 q=texel(ivec2(floor(p)),l,m,f);if(ww<1.6&&q.a<.5)discard;alb=mix(q.rgb,lin(vec3(.38,.42,.19)),smoothstep(.8,2.5,ww));wrap=.35;}
   else{vec4 q=mix(mix(texel(c,l,m,f),texel(c+ivec2(1,0),l,m,f),t.x),mix(texel(c+ivec2(0,1),l,m,f),texel(c+ivec2(1,1),l,m,f),t.x),t.y);alb=q.rgb;
    if(ww>1.){vec4 z=vec4(0.);ivec2 b=ivec2(floor(p));int st=int(ww)+1;for(int i=0;i<8;i++)z+=texel(b+ivec2((i*5)%8-4,(i*3)%8-4)*st/3,l,m,f);alb=mix(alb,z.rgb/8.,smoothstep(1.,2.2,ww));}}}
  if(back&&wrap==0.)n=-n;
  float ndl=max(0.,(dot(n,sun)+wrap)/(1.+wrap)),op=open_(vP+n*.127),sh=ndl>0.?shade(m>=10?vP+sun*.09:vP,n):0.;float con=n.y>.5?under(vP):1.;
  float am=.02+.98*pow(op,1.25);vec3 L=(mix(low,amb,.5+.5*n.y)*am+low*.25*am)*con+sunCol*ndl*sh*mix(1.,con,.35)*smoothstep(.0,.12,op);
  gl_FragColor=vec4(done(far(alb*L,vP)),1.);}`});
const hide=`uint hu(uvec3 v){v=v*1664525u+1013904223u;v.x+=v.y*v.z;v.y+=v.z*v.x;v.z+=v.x*v.y;v^=v>>16u;v.x+=v.y*v.z;v.y+=v.z*v.x;v.z+=v.x*v.y;return v.x^v.z;}float h3(ivec3 p){return float(hu(uvec3(p+ivec3(40000)))>>8u)/16777216.;}`;
const depthLand=new T3.ShaderMaterial({side:T3.DoubleSide,vertexShader:`attribute vec4 info;varying vec4 vI;varying vec3 vP;void main(){vI=info;vP=position;gl_Position=projectionMatrix*viewMatrix*modelMatrix*vec4(position,1.);}`,
 fragmentShader:`varying vec4 vI;varying vec3 vP;${hide}void main(){int m=int(vI.x+.5);if(m==4&&h3(ivec3(floor(vP*8.)))<.34)discard;
  if(m>=10){float x=(vI.x-10.)*12.,y=vI.y/vI.z;int s=int(floor(vI.w+.5));if(h3(ivec3(int(x),s,4))<.42||y>.35+.65*h3(ivec3(int(x),s,5)))discard;}gl_FragColor=vec4(1.);}`});
const depthAnt=new T3.ShaderMaterial({side:T3.DoubleSide,vertexShader:`void main(){gl_Position=projectionMatrix*viewMatrix*instanceMatrix*vec4(position,1.);}`,fragmentShader:`void main(){gl_FragColor=vec4(1.);}`});
// the faces of boxes as one mesh; info: what it is of, the height its grass hangs from, the way its bark runs
const FACES=[[0,1],[0,-1],[1,1],[1,-1],[2,1],[2,-1]];
function facesOf(boxes,solid){const P=[],N=[],I=[],X=[];let v=0;
 for(const b of boxes){const z=b.mat==='grass'||b.mat==='water'?0:v/4*7%13*.00012,lo=[b.x0-z,b.y0-z,b.z0-z],hi=[b.x1+z,b.y1+z,b.z1+z],m=MATS.indexOf(b.mat),g=b.grain==='x'?0:b.grain==='z'?2:1;
  if(b.mat==='tuft'){const cx=(lo[0]+hi[0])/2,cz=(lo[2]+hi[2])/2,s=(hi[0]-lo[0])/2,t=hi[1]-lo[1],y=lo[1]-.01;for(const [a,c] of [[.71,.71],[.71,-.71]]){for(const [e,f] of [[-1,0],[1,0],[1,1],[-1,1]]){P.push(cx+a*e*.5,y+f*t,cz+c*e*.5);N.push(0,1,0);I.push(10+(e+1)/2,f*t,t,b.seed||1);}X.push(v,v+1,v+2,v,v+2,v+3);v+=4;}continue;}
  for(const [ax,s] of FACES){if(b.mat==='water'&&!(ax===1&&s>0))continue;const u=(ax+1)%3,w=(ax+2)%3,at=s>0?hi[ax]:lo[ax];
   if(solid&&b.mat!=='leaves'&&at>-1e3){let all=true;const nu=Math.min(12,Math.max(2,Math.ceil((hi[u]-lo[u])*4))),nw=Math.min(12,Math.max(2,Math.ceil((hi[w]-lo[w])*4)));       // hidden by what lies against it?
    for(let i=0;i<nu&&all;i++)for(let j=0;j<nw&&all;j++){const q=[0,0,0];q[ax]=at+s*.004;q[u]=lo[u]+(hi[u]-lo[u])*(i+.5)/nu;q[w]=lo[w]+(hi[w]-lo[w])*(j+.5)/nw;all=solid(q[0],q[1],q[2]);}if(all)continue;}
   for(const [i,j] of [[0,0],[1,0],[1,1],[0,1]]){const q=[0,0,0];q[ax]=at;q[u]=i?hi[u]:lo[u];q[w]=j?hi[w]:lo[w];P.push(...q);const n=[0,0,0];n[ax]=s;N.push(...n);I.push(m,b.top!==undefined?b.top:b.y1,g,0);}
   if(s>0)X.push(v,v+1,v+2,v,v+2,v+3);else X.push(v,v+2,v+1,v,v+3,v+2);v+=4;}}
 const g=new T3.BufferGeometry();g.setAttribute('position',new T3.Float32BufferAttribute(P,3));g.setAttribute('normal',new T3.Float32BufferAttribute(N,3));g.setAttribute('info',new T3.Float32BufferAttribute(I,4));g.setIndex(X);return g;}
let world=null,LAND=[],built=null;
function add(s,geo,mat){const m=new T3.Mesh(geo,mat);m.frustumCulled=false;s.add(m);LAND.push([s,m]);return m;}
const nearBox=b=>b.x1>-7&&b.x0<23&&b.z1>-9&&b.z0<9.5;
function setWorld(w){for(const [s,m] of LAND){s.remove(m);m.geometry.dispose();}LAND=[];world=w.world||w;const S=(x,y,z)=>world.solid(x,y,z);built=new Set(world.boxes);
 add(scene,facesOf(world.boxes,S),landMat);
 // what casts a shadow: all that is near, and of what is far only what cannot throw it over the way
 add(casts,facesOf(world.boxes.filter(b=>b.mat!=='water'&&(nearBox(b)||b.z0<-34&&b.mat!=='grass'||b.z0>10&&b.mat!=='grass'||b.x0<-16&&b.mat!=='grass')),null),depthLand);
 // the plain goes on behind the last blocks, into the haze
 const e=world.boxes.reduce((a,b)=>b.mat==='grass'?[Math.min(a[0],b.x0),Math.max(a[1],b.x1),Math.min(a[2],b.z0),Math.max(a[3],b.z1)]:a,[0,0,0,0]),F=360,o={mat:'grass'};
 add(scene,facesOf([[-F,e[0],-F,F],[e[1],F,-F,F],[e[0],e[1],-F,e[2]],[e[0],e[1],e[3],F]].map(([a,b,c,d])=>({x0:a,x1:b,z0:c,z1:d,y0:-9,y1:-1,...o})),null),landMat);
 volume();wornMap();}
/** Boxes put into the world after setWorld, or taken away, are drawn too (the light in the corners is not worked out again). */
function fresh(){if(!world)return;let odd=world.boxes.filter(b=>!built.has(b));if(!odd.length&&world.boxes.length===built.size)return;if(world.boxes.length-odd.length<built.size){setWorld(world);return;}
 odd.forEach(b=>built.add(b));add(scene,facesOf(odd,(x,y,z)=>world.solid(x,y,z)),landMat);add(casts,facesOf(odd,null),depthLand);}
/** How open to the sky each quarter of a block is, for the dark in corners and holes: rays through a grid of eighths. */
function volume(){const at=[-6,-3,-8],n=[28*4,9*4,16*4],G=8,N=[n[0]*2,n[1]*2,n[2]*2],occ=new Uint8Array(N[0]*N[1]*N[2]),id=(i,j,k)=>(k*N[1]+j)*N[0]+i;
 for(const b of world.boxes){if(b.ghost)continue;const a=[b.x0,b.y0,b.z0],c=[b.x1,b.y1,b.z1],l=a.map((v,i)=>Math.max(0,Math.round((v-at[i])*G))),h=c.map((v,i)=>Math.min(N[i],Math.round((v-at[i])*G)));
  for(let k=l[2];k<h[2];k++)for(let j=l[1];j<h[1];j++)occ.fill(1,id(l[0],j,k),Math.max(id(l[0],j,k),id(h[0],j,k)));}
 const D_=[],W_=[];for(let i=0;i<30;i++){const y=.06+.94*(i+.5)/30,a=i*2.39996,s=Math.sqrt(1-y*y);D_.push([Math.cos(a)*s,y,Math.sin(a)*s]);W_.push(.35+y);}const sum=W_.reduce((a,b)=>a+b),ST=[1,2,3,4.2,5.6,7.4,9.6,12.4,16,20.5,26],
 out=new Float32Array(n[0]*n[1]*n[2]).fill(-1);
 for(let k=0,q=0;k<n[2];k++)for(let j=0;j<n[1];j++)for(let i=0;i<n[0];i++,q++){const x=i*2+1,y=j*2+1,z=k*2+1;let full=0;for(let e=0;e<8;e++)full+=occ[id(x-(e&1),y-(e>>1&1),z-(e>>2))];if(full>4)continue;
  let s=0;for(let d=0;d<30;d++){const v=D_[d];let hit=0;for(const t of ST){const a=x+v[0]*t|0,b=y+v[1]*t|0,c=z+v[2]*t|0;if(a<0||b<0||c<0||a>=N[0]||b>=N[1]||c>=N[2])break;if(occ[id(a,b,c)]){hit=1-.35*Math.max(0,(t-12)/14);break;}}s+=W_[d]*(1-hit);}out[q]=s/sum;}
 // inside of what is solid: what its neighbours have, so that nothing dark leaks out of the walls
 const fin=new Uint8Array(out.length);for(let k=0,q=0;k<n[2];k++)for(let j=0;j<n[1];j++)for(let i=0;i<n[0];i++,q++){let v=out[q];if(v<0){let s=0,w=0;for(let c=-1;c<2;c++)for(let b=-1;b<2;b++)for(let a=-1;a<2;a++){const x=i+a,y=j+b,z=k+c;if(x<0||y<0||z<0||x>=n[0]||y>=n[1]||z>=n[2])continue;const u=out[(z*n[1]+y)*n[0]+x];if(u>=0){s+=u;w++;}}v=w?s/w:0;}fin[q]=Math.round(255*v);}
 const t=new T3.DataTexture3D(fin,...n);t.format=T3.RedFormat;t.type=T3.UnsignedByteType;t.minFilter=t.magFilter=T3.LinearFilter;t.unpackAlignment=1;t.needsUpdate=true;if(U.vol.value)U.vol.value.dispose();U.vol.value=t;U.volAt.value.set(...at);U.volSize.value.set(...n.map(v=>v/4));}
/** Where the grass is trodden away, pixel by pixel: along the way, ragged, and round the holes. */
function wornMap(){const w=world.worn,x0=-6,z0=-9,nx=28*16,nz=18*16,o=new Uint8Array(nx*nz),h=(i,k)=>{const s=Math.sin(i*127.1+k*311.7)*43758.5453;return s-Math.floor(s);},sm=(x,z)=>{const a=Math.floor(x),b=Math.floor(z),f=v=>v*v*(3-2*v),u=f(x-a),v=f(z-b);return (h(a,b)*(1-u)+h(a+1,b)*u)*(1-v)+(h(a,b+1)*(1-u)+h(a+1,b+1)*u)*v;};
 if(w.trail.length>1)for(let k=0;k<nz;k++)for(let i=0;i<nx;i++){const x=x0+(i+.5)/16,z=z0+(k+.5)/16;let d=trailGap(w.trail,x,z)-w.half;if(d<1.6)for(const [a,c,q] of w.patches)d=Math.min(d,(Math.hypot(x-a,z-c)-q)*.8);if(d>.7)continue;
  const e=d+(sm(i/5,k/5)-.5)*.34+(h(i,k)-.5)*.17;o[k*nx+i]=e<0||e<.16&&h(i+9,k)<.18?255:0;if(d<-.12&&sm(i/3+40,k/3)>.93)o[k*nx+i]=0;}
 const t=new T3.DataTexture(o,nx,nz,T3.RedFormat,T3.UnsignedByteType);t.unpackAlignment=1;t.magFilter=t.minFilter=T3.NearestFilter;t.needsUpdate=true;if(U.worn.value)U.worn.value.dispose();U.worn.value=t;U.wornAt.value.set(x0,z0,nx/16,nz/16);}
// ================================================================ the sky
{const m=new T3.Mesh(new T3.PlaneGeometry(2,2),new T3.ShaderMaterial({uniforms:{...U,inv:{value:new M4()}},depthWrite:false,depthTest:false,vertexShader:`uniform mat4 inv;varying vec3 vD;uniform vec3 eye;void main(){vec4 p=inv*vec4(position.xy,1.,1.);vD=p.xyz/p.w-eye;gl_Position=vec4(position.xy,0.,1.);}`,
 fragmentShader:`varying vec3 vD;${COMMON}
 vec2 onDisc(vec3 d,vec3 m){vec3 x=normalize(cross(vec3(0.,1.,0.),m)),y=cross(m,x);float w=dot(d,m);return w>0.?vec2(dot(d,x),dot(d,y))/w:vec2(9.);}
 void main(){vec3 d=normalize(vD);vec3 c=skyOf(d);
  vec2 q=abs(onDisc(d,disc));if(max(q.x,q.y)<.055&&d.y>-.01)c+=vec3(9.,5.2,2.)*(1.-smoothstep(.25,.6,night));
  if(night>.1){vec2 m=onDisc(d,moon);if(max(abs(m.x),abs(m.y))<.05){ivec2 p=ivec2(floor(m/.0125+8.));c=mix(c,vec3(.95,1.05,1.25)*(h3(ivec3(p,3))<.3?.72:1.),smoothstep(.3,.8,night));}
   else{vec3 a=abs(d);vec2 s=a.y>a.x&&a.y>a.z?d.xz/a.y:a.x>a.z?d.yz/a.x+7.:d.xy/a.z+19.;ivec2 p=ivec2(floor(s*150.));float h=h3(ivec3(p,5));if(h>.9972&&d.y>.05)c+=vec3(.7,.8,1.)*(.3+.9*h3(ivec3(p,6)))*smoothstep(.45,1.,night)*smoothstep(.05,.3,d.y);}}
  if(d.y>.02){vec2 p=(eye.xz+d.xz/d.y*46.+vec2(time*.25,0.))/7.;ivec2 k=ivec2(floor(p));float n=.6*h3(ivec3(k>>2,8))+.4*h3(ivec3(k>>1,9));float o=step(.66,n+.12*h3(ivec3(k,10)));float f=exp(-length(d.xz/d.y)*.12)*smoothstep(.02,.12,d.y);
   c=mix(c,sky0*.75+glow*.45+amb*.35,o*.5*f);}
  gl_FragColor=vec4(done(c),1.);}`}));m.frustumCulled=false;m.renderOrder=-9;scene.add(m);scene.userData.sky=m;}
// ================================================================ the ants
const waits=[],KIND={},SIDE={l:'r',r:'l'};
const antMat=tex=>new T3.ShaderMaterial({uniforms:{...U,map:{value:tex}},side:T3.DoubleSide,
 // the shine and the warm edge are worked out at the corners of the boxes, as for one round body (each corner's `round` way), in steps as the game's overlay has them
 vertexShader:`attribute vec4 round;attribute vec2 tint;varying vec2 vU,vT;varying vec3 vP,vN;varying vec3 vS;uniform vec3 eye,sun;
 void main(){vU=uv;vT=tint;vec4 p=instanceMatrix*vec4(position,1.);vP=p.xyz;vN=normalize(mat3(instanceMatrix)*normal);vec3 g=normalize(mat3(instanceMatrix)*round.xyz),e=normalize(eye-vP),u=normalize(vec3(-.15,1.,.25));
  float a=pow(max(0.,dot(g,normalize(sun+e))),18.),b=pow(max(0.,dot(g,normalize(u+e))),10.),f=pow(1.-abs(dot(g,e)),2.5)*max(0.,.25+dot(g,sun))*(.35+.65*max(0.,-dot(e,sun)));
  vS=floor(vec3(a,b,f)*round.w*20.+.5)/20.;gl_Position=projectionMatrix*viewMatrix*p;}`,
 fragmentShader:`uniform sampler2D map;varying vec2 vU,vT;varying vec3 vP,vN;varying vec3 vS;${COMMON}${LIT}
 void main(){vec4 c=texture2D(map,vU);if(c.a<.1)discard;vec3 n=normalize(vN);if(dot(n,eye-vP)<0.)n=-n;float ndl=max(0.,dot(n,sun)),sh=shade(vP,n),op=open_(vP+vec3(0.,.03,0.)),am=.02+.98*pow(op,1.25);sh*=smoothstep(0.,.12,op);
  vec3 alb=lin(c.rgb)*1.25*vT.x+.004,L=(mix(low,amb,.5+.5*n.y)*1.15)*am+sunCol*ndl*sh;
  vec3 o=alb*L+sunCol*sh*(vS.x*.085+vS.z*.16)*(1.+3.*night)+(amb*1.25+sky0*.12)*am*(vS.y*(.16+.12*night)+.012);
  gl_FragColor=vec4(done(far(o,vP)),1.);}`});
const FV={west:[[1,1,1],[1,1,0],[1,0,0],[1,0,1]],east:[[0,1,0],[0,1,1],[0,0,1],[0,0,0]],north:[[1,1,0],[0,1,0],[0,0,0],[1,0,0]],south:[[0,1,1],[1,1,1],[1,0,1],[0,0,1]],up:[[1,1,1],[0,1,1],[0,1,0],[1,1,0]],down:[[1,0,0],[0,0,0],[0,0,1],[1,0,1]]};
// --- small affine sums: 12 numbers, rows [r r r t]
const mulA=(o,oi,a,ai,b,bi)=>{for(let i=0;i<3;i++){const p=a[ai+i*4],q=a[ai+i*4+1],s=a[ai+i*4+2],t=a[ai+i*4+3];const x0=p*b[bi]+q*b[bi+4]+s*b[bi+8],x1=p*b[bi+1]+q*b[bi+5]+s*b[bi+9],x2=p*b[bi+2]+q*b[bi+6]+s*b[bi+10],x3=p*b[bi+3]+q*b[bi+7]+s*b[bi+11]+t;TMP[i*4]=x0;TMP[i*4+1]=x1;TMP[i*4+2]=x2;TMP[i*4+3]=x3;}for(let i=0;i<12;i++)o[oi+i]=TMP[i];};
const TMP=new Float64Array(12),onA=(m,i,p,o)=>{const x=p[0],y=p[1],z=p[2];o[0]=m[i]*x+m[i+1]*y+m[i+2]*z+m[i+3];o[1]=m[i+4]*x+m[i+5]*y+m[i+6]*z+m[i+7];o[2]=m[i+8]*x+m[i+9]*y+m[i+10]*z+m[i+11];return o;};
const cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]],sub=(a,b)=>[a[0]-b[0],a[1]-b[1],a[2]-b[2]],dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],len=a=>Math.hypot(a[0],a[1],a[2]),unit=a=>{const l=len(a)||1;return [a[0]/l,a[1]/l,a[2]/l];};
const M12=m=>{const e=m.elements;return [e[0],e[4],e[8],e[12],e[1],e[5],e[9],e[13],e[2],e[6],e[10],e[14]];};
/** A turn round a pivot, put behind a bone's own: pitch (nose up), yaw (to her left), roll (her right side up), degrees. */
function about(m,i,p,pitch,yaw,roll){if(!pitch&&!yaw&&!roll)return;const a=pitch*RAD,b=yaw*RAD,c=roll*RAD,ca=Math.cos(a),sa=Math.sin(a),cb=Math.cos(b),sb=Math.sin(b),cc=Math.cos(c),sc=Math.sin(c);   // Rz*Ry*Rx, as the clips have it
 const R=[cc*cb,cc*sb*sa-sc*ca,cc*sb*ca+sc*sa,0,sc*cb,sc*sb*sa+cc*ca,sc*sb*ca-cc*sa,0,-sb,cb*sa,cb*ca,0];for(let j=0;j<3;j++)R[j*4+3]=p[j]-(R[j*4]*p[0]+R[j*4+1]*p[1]+R[j*4+2]*p[2]);mulA(m,i,m,i,R,0);}
// a turn that takes the piece (along a, bent in the plane with normal n) to (b, m): rows of 9
const frame=(x,n)=>{x=unit(x);const d=dot(n,x);n=unit([n[0]-x[0]*d,n[1]-x[1]*d,n[2]-x[2]*d]);return [x,n,cross(x,n)];};
const fromTo=(A,B)=>{const o=[];for(let i=0;i<3;i++)for(let j=0;j<3;j++)o.push(B[0][i]*A[0][j]+B[1][i]*A[1][j]+B[2][i]*A[2][j]);return o;};
const setTurn=(m,i,R,to,from)=>{for(let j=0;j<3;j++){m[i+j*4]=R[j*3];m[i+j*4+1]=R[j*3+1];m[i+j*4+2]=R[j*3+2];m[i+j*4+3]=to[j]-(R[j*3]*from[0]+R[j*3+1]*from[1]+R[j*3+2]*from[2]);}};
for(const [name,a] of Object.entries(D.models)){
 const im=new Image(),tex=new T3.Texture(im);tex.magFilter=tex.minFilter=T3.NearestFilter;tex.generateMipmaps=false;waits.push(new Promise(ok=>{im.onload=()=>{tex.needsUpdate=true;ok();};im.onerror=()=>{window.trouble='no picture '+name;ok();};}));im.src=a.png;
 const N=(D.room_for||{})[name]||8,mat=antMat(tex),k=KIND[name]={name,unit:a.unit,N,n:0,mesh:[],index:{},tint:new T3.InstancedBufferAttribute(new Float32Array(N*2),2),bones:a.bones.map(b=>({name:b.name,p:[-b.pivot[0],b.pivot[1],b.pivot[2]],r:b.rotation||[0,0,0],pa:-1}))};
 a.bones.forEach((b,i)=>k.index[b.name]=i);a.bones.forEach((b,i)=>{if(b.parent)k.bones[i].pa=k.index[b.parent];});
 const pts=b=>b.cubes.flatMap(q=>q.c.map(c=>[-c[0],c[1],c[2]]));
 a.bones.forEach((b,bi)=>{const P=[],Nn=[],Uv=[];
  for(const q of b.cubes){const mid=[0,1,2].map(i=>q.c.reduce((s,c)=>s+(i?c[i]:-c[i]),0)/8);for(const f in FV){const uv=q.uv[f];if(!uv)continue;const [u,v,us,vs]=uv;
   const p=FV[f].map(([x,y,z])=>{const c=q.c[x*4+y*2+z];return [-c[0],c[1],c[2]];}),t=[[u+us,v],[u,v],[u,v+vs],[u+us,v+vs]],fm=[0,1,2].map(i=>p.reduce((s,c)=>s+c[i],0)/4);
   let n=unit(cross(sub(p[1],p[0]),sub(p[3],p[0])));const s=dot(n,sub(fm,mid))<0?-1:1;n=n.map(v=>v*s);
   for(const i of (s>0?[0,1,2,0,2,3]:[0,2,1,0,3,2])){P.push(...p[i]);Nn.push(...n);Uv.push(t[i][0]/a.tw,1-t[i][1]/a.th);}}}
  if(!P.length){k.mesh.push(null);return;}
  // the round body behind the boxes: each corner's way out from the middle line of its part; legs and feelers keep their faces and shine less
  const R=[],lo=[9e9,9e9,9e9],hi=[-9e9,-9e9,-9e9];for(let i=0;i<P.length;i++){lo[i%3]=Math.min(lo[i%3],P[i]);hi[i%3]=Math.max(hi[i%3],P[i]);}
  const thin=/leg|antenna/.test(b.name),half=[0,1,2].map(i=>(hi[i]-lo[i])/2||1),c0=[0,1,2].map(i=>(hi[i]+lo[i])/2);
  for(let i=0;i<P.length;i+=3){const d=[0,1,2].map(j=>(P[i+j]-c0[j])/half[j]),f=[Nn[i],Nn[i+1],Nn[i+2]];const v=unit(thin?f:[d[0]/half[0]*1.2+f[0]*.35/half[0],d[1]/half[1]*1.2+f[1]*.35/half[1],(/head/.test(b.name)?.5:1)*(Math.pow(Math.abs(d[2]),3)*Math.sign(d[2])/half[2]*1.6+f[2]*.3/half[2])]);
   R.push(...v,/leg/.test(b.name)?.26:/thorax|petiole/.test(b.name)?.6:/head/.test(b.name)?.62:/mandible/.test(b.name)?.8:/antenna/.test(b.name)?.4:1);}
  const g=new T3.BufferGeometry();g.setAttribute('position',new T3.Float32BufferAttribute(P,3));g.setAttribute('normal',new T3.Float32BufferAttribute(Nn,3));g.setAttribute('uv',new T3.Float32BufferAttribute(Uv,2));g.setAttribute('round',new T3.Float32BufferAttribute(R,4));g.setAttribute('tint',k.tint);
  const m=new T3.InstancedMesh(g,mat,N),c=new T3.InstancedMesh(g,depthAnt,N);c.instanceMatrix=m.instanceMatrix;for(const x of [m,c]){x.frustumCulled=false;x.count=0;}m.instanceMatrix.setUsage(T3.DynamicDrawUsage);scene.add(m);antCasts.add(c);k.mesh.push([m,c]);});
 // legs in her true order l1 l2 l3 r1 r2 r3: hip, knee, ankle, and the tip that touches the ground, as the model stands
 if(k.index.leg_l1_foot!==undefined)k.legs=['l1','l2','l3','r1','r2','r3'].map(s=>{const f='leg_'+SIDE[s[0]]+s[1],i=[f,f+'_lower',f+'_foot'].map(n=>k.index[n]),q=pts(a.bones[i[2]]),y=Math.min(...q.map(p=>p[1])),low=q.filter(p=>p[1]<y+.06),tip=[0,1,2].map(j=>low.reduce((s,p)=>s+p[j],0)/low.length);
  const [hip,knee,ankle]=i.map(j=>k.bones[j].p),A=sub(knee,hip),B=sub(ankle,knee),n=cross(A,B);return {i,hip,knee,ankle,tip,la:len(A),lb:len(B),A:frame(A,n),B:frame(B,n),toe:sub(tip,ankle),side:s[0]==='l'?-1:1,yaw:Math.atan2(tip[0]-hip[0],tip[2]-hip[2])};});
 k.jaw=['mandible_r','mandible_l'].filter(n=>k.index[n]!==undefined).map(n=>{const q=pts(a.bones[k.index[n]]).sort((a,b)=>a[2]-b[2]).slice(0,8);return [k.index[n],[0,1,2].map(j=>q.reduce((s,p)=>s+p[j],0)/q.length)];});     // (her left one first)
 k.belly=['gaster_front','gaster_back','gaster_1','gaster_2','gaster_3','gaster_4','gaster_5','terminal'].map(n=>k.index[n]).filter(i=>i!==undefined);
 k.top=k.bones.map((b,i)=>/^(head|antenna|mandible)/.test(b.name)?i:-1).filter(i=>i>=0);k.thorax=k.index.thorax;k.clips={};k.L=new Float64Array(k.bones.length*12);k.M=new Float64Array(k.bones.length*12);
 // each frame's moves, bone by bone, against the bone above
 const m=new M4(),q=new M4(),clip=p=>{const n=p.frames.length,nb=k.bones.length,F=new Float32Array(n*nb*12);p.frames.forEach((fr,f)=>k.bones.forEach((b,i)=>{const v=fr[b.name]||[0,0,0,0,0,0];
   m.makeTranslation(b.p[0]-v[3],b.p[1]+v[4],b.p[2]+v[5]).multiply(q.makeRotationZ((v[2]+b.r[2])*RAD)).multiply(q.makeRotationY(-(v[1]+b.r[1])*RAD)).multiply(q.makeRotationX(-(v[0]+b.r[0])*RAD));if(v.length>6)m.multiply(q.makeScale(v[6],v[7],v[8]));m.multiply(q.makeTranslation(-b.p[0],-b.p[1],-b.p[2]));F.set(M12(m),(f*nb+i)*12);}));return {T:p.seconds,loop:p.loop!==false,n,F};};
 for(const [n,p] of Object.entries((D.poses||{})[name]||{}))k.clips[n]=clip(p);k.clips.still=clip({seconds:1,frames:[{}]});}
// --- one body's pose: k.M holds, bone by bone, where the model's points go (still in her own units)
const need=(k,n)=>{const c=k.clips[n||'still'];if(!c)throw new Error('no clip '+k.name+' '+n);return c;};
function lay(k,c,t,only,w){const nb=k.bones.length,f=c.loop?(((t/c.T)%1)+1)%1*c.n:Math.min(1,Math.max(0,t/c.T))*(c.n-1),a=Math.min(c.n-1,Math.floor(f)),b=c.loop?(a+1)%c.n:Math.min(c.n-1,a+1),x=f-a,A=a*nb*12,B=b*nb*12,L=k.L,F=c.F;
 const one=(i)=>{for(let j=i*12,e=j+12;j<e;j++){const v=F[A+j]+(F[B+j]-F[A+j])*x;L[j]=w>=1?v:L[j]+(v-L[j])*w;}};if(only)for(const i of only)one(i);else for(let i=0;i<nb;i++)one(i);}
const square=(L,j)=>{const x=unit([L[j],L[j+4],L[j+8]]);let y=[L[j+1],L[j+5],L[j+9]];const d=dot(x,y);y=unit([y[0]-x[0]*d,y[1]-x[1]*d,y[2]-x[2]*d]);const z=cross(x,y);for(let i=0;i<3;i++){L[j+i*4]=x[i];L[j+i*4+1]=y[i];L[j+i*4+2]=z[i];}};
const v3=[0,0,0],hipAt=[0,0,0];let lastMiss=0;
function pose(o){const k=KIND[o.kind];if(!k)throw new Error('no such body '+o.kind);const L=k.L,M=k.M,nb=k.bones.length;
 lay(k,need(k,o.clip),o.t||0,null,1);if(o.mix>0&&o.clip2)lay(k,need(k,o.clip2),o.t2||0,null,Math.min(1,o.mix));if(o.headClip)lay(k,need(k,o.headClip),o.headT||0,k.top,o.headMix===undefined?1:o.headMix);
 if(o.mix>0&&o.mix<1||o.headMix<1)for(let i=0;i<nb;i++)square(L,i*12);
 const ix=k.index,ex=(n,p,y,r)=>{const i=typeof n==='number'?n:ix[n];if(i!==undefined)about(L,i*12,k.bones[i].p,p||0,y||0,r||0);};
 if(o.up)L[ix.body*12+7]+=o.up;if(o.head)ex('head',o.head[0],o.head[1],o.head[2]);if(o.waist)ex('petiole',-o.waist[0],-o.waist[1]);if(o.belly)o.belly.forEach((b,i)=>b&&k.belly[i]!==undefined&&ex(k.belly[i],-b[0],-b[1]));
 if(o.jaws){ex('mandible_r',0,o.jaws);ex('mandible_l',0,-o.jaws);}
 for(let i=0;i<nb;i++){const a=k.bones[i].pa;if(a<0)for(let j=0;j<12;j++)M[i*12+j]=L[i*12+j];else mulA(M,i*12,M,a*12,L,i*12);}
 lastMiss=0;if(o.feet&&k.legs)legs(k,o);return k;}
/** The six legs, solved in her own space: hip from the thorax, knee up and outwards, the tip exactly on its point, the foot turned with the leg. */
function legs(k,o){const u=k.unit*(o.size||1),[x,y,z,w]=o.quat||[0,0,0,1],P=o.pos,M=k.M;
 const back=(a,b,c)=>{const tx=2*(-y*c+z*b),ty=2*(-z*a+x*c),tz=2*(-x*b+y*a);return [a+w*tx+(-y*tz+z*ty),b+w*ty+(-z*tx+x*tz),c+w*tz+(-x*ty+y*tx)];};             // the world seen from her
 k.legs.forEach((g,n)=>{const f=o.feet[n];if(!f)return;const goal=back((f[0]-P[0])/u,(f[1]-P[1])/u,(f[2]-P[2])/u);onA(M,k.thorax*12,g.hip,hipAt);const hip=[hipAt[0],hipAt[1],hipAt[2]];
  const swing=Math.atan2(goal[0]-hip[0],goal[2]-hip[2])-g.yaw,c=Math.cos(swing),s=Math.sin(swing);let R3=[c,0,s,0,1,0,-s,0,c];
  if(f.length>3){const q=back(f[3],f[4],f[5]),a=cross([0,1,0],q),d=1+q[1];if(d>.05){const e=1/d,t=[1-e*(a[1]*a[1]+a[2]*a[2]),e*a[0]*a[1]-a[2],e*a[0]*a[2]+a[1],e*a[0]*a[1]+a[2],1-e*(a[0]*a[0]+a[2]*a[2]),e*a[1]*a[2]-a[0],e*a[0]*a[2]-a[1],e*a[1]*a[2]+a[0],1-e*(a[0]*a[0]+a[1]*a[1])],m=[];for(let i=0;i<3;i++)for(let j=0;j<3;j++)m.push(t[i*3]*R3[j]+t[i*3+1]*R3[3+j]+t[i*3+2]*R3[6+j]);R3=m;}}
  const T=g.toe,an=[goal[0]-(R3[0]*T[0]+R3[1]*T[1]+R3[2]*T[2]),goal[1]-(R3[3]*T[0]+R3[4]*T[1]+R3[5]*T[2]),goal[2]-(R3[6]*T[0]+R3[7]*T[1]+R3[8]*T[2])];
  let d=sub(an,hip),D0=len(d)||1e-6;const most=.995*(g.la+g.lb),least=Math.abs(g.la-g.lb)*1.02+1e-6,D1=Math.min(most,Math.max(least,D0));let ankle=an;
  if(D1!==D0){ankle=[hip[0]+d[0]*D1/D0,hip[1]+d[1]*D1/D0,hip[2]+d[2]*D1/D0];lastMiss=Math.max(lastMiss,Math.abs(D1-D0)*u);d=sub(ankle,hip);}
  const dh=unit(d),flat=Math.hypot(d[0],d[2]),pull=Math.min(1,flat/(.35*g.la)),out=unit([d[0]*pull+g.side*(1-pull)*g.la,0,d[2]*pull]),pole=[out[0]*.15,1,out[2]*.15];
  const a=(g.la*g.la-g.lb*g.lb+D1*D1)/(2*D1),h=Math.sqrt(Math.max(0,g.la*g.la-a*a)),pd=dot(pole,dh);let way=[pole[0]-dh[0]*pd,pole[1]-dh[1]*pd,pole[2]-dh[2]*pd];way=len(way)<.02?out:unit(way);
  const knee=[hip[0]+a*dh[0]+h*way[0],hip[1]+a*dh[1]+h*way[1],hip[2]+a*dh[2]+h*way[2]],p=sub(knee,hip),q=sub(ankle,knee),nn=cross(p,q);
  setTurn(M,g.i[0]*12,fromTo(g.A,frame(p,nn)),hip,g.hip);setTurn(M,g.i[1]*12,fromTo(g.B,frame(q,nn)),knee,g.knee);setTurn(M,g.i[2]*12,R3,ankle,g.ankle);});}
const root=new Float64Array(12);
function rootOf(o,k){const [x,y,z,w]=o.quat||[0,0,0,1],u=k.unit*(o.size||1),p=o.pos;root[0]=(1-2*(y*y+z*z))*u;root[1]=2*(x*y-z*w)*u;root[2]=2*(x*z+y*w)*u;root[3]=p[0];root[4]=2*(x*y+z*w)*u;root[5]=(1-2*(x*x+z*z))*u;root[6]=2*(y*z-x*w)*u;root[7]=p[1];root[8]=2*(x*z-y*w)*u;root[9]=2*(y*z+x*w)*u;root[10]=(1-2*(x*x+y*y))*u;root[11]=p[2];}
let calls=0;const O=new Float64Array(12);
function ant(o){const k=pose(o);STAGE.miss[calls++]=lastMiss;if(k.n>=k.N)throw new Error('no room for one more '+o.kind+' (room_for)');const n=k.n++;rootOf(o,k);
 for(let b=0;b<k.mesh.length;b++){const m=k.mesh[b];if(!m)continue;mulA(O,0,root,0,k.M,b*12);const e=m[0].instanceMatrix.array,i=n*16;e[i]=O[0];e[i+1]=O[4];e[i+2]=O[8];e[i+3]=0;e[i+4]=O[1];e[i+5]=O[5];e[i+6]=O[9];e[i+7]=0;e[i+8]=O[2];e[i+9]=O[6];e[i+10]=O[10];e[i+11]=0;e[i+12]=O[3];e[i+13]=O[7];e[i+14]=O[11];e[i+15]=1;}
 k.tint.setXY(n,o.bright===undefined?1:o.bright,0);return calls-1;}
/** Where a point of a bone (her own units, +x her right, -z ahead) is in the world. */
function where(o,bone,point){const k=pose(o);rootOf(o,k);const p=onA(k.M,k.index[bone]*12,point||k.bones[k.index[bone]].p,[0,0,0]);return onA(root,0,p,[0,0,0]);}
/** The middle between the tips of her jaws; its .quat: how her head is turned there. */
function jaws(o){const k=pose(o);rootOf(o,k);const a=k.jaw.map(([i,p])=>onA(k.M,i*12,p,[0,0,0])),m=[0,1,2].map(j=>(a[0][j]+a[1][j])/2),out=onA(root,0,m,[0,0,0]),i=k.index.head*12,M=k.M,q=new Q4().setFromRotationMatrix(new M4().set(M[i],M[i+1],M[i+2],0,M[i+4],M[i+5],M[i+6],0,M[i+8],M[i+9],M[i+10],0,0,0,0,1));
 out.quat=new Q4(...(o.quat||[0,0,0,1])).multiply(q).toArray();return out;}
// ================================================================ things
const bx=(x0,y0,z0,x1,y1,z1,mat,o)=>({x0,y0,z0,x1,y1,z1,mat,top:99,...o}),p16=(...a)=>a.map(v=>v/16);
const THINGS={
 // a dry seed pod, .56 long and .19 thick, a little curved, its seeds showing as bumps; its middle is at 0
 pod:[...[-4.5,-3,-1.5,0,1.5,3].flatMap((x,i)=>{const z=[.5,.1,-.2,-.2,.1,.5][i],w=[.9,1.35,1.5,1.5,1.35,1][i];return [bx(...p16(x,-w*.72,z-w),...p16(x+1.51,w*.72,z+w),'pod',{grain:'x'}),bx(...p16(x+.35,-w*.72-.3,z-w*.55),...p16(x+1.15,w*.72+.3,z+w*.55),'pod',{grain:'x'})];}),bx(...p16(-5.3,-.22,.45),...p16(-4.4,.22,.85),'pod',{grain:'x'}),bx(...p16(4.45,-.3,.55),...p16(4.95,.3,1.05),'pod',{grain:'x'})],
 stone:[bx(-.1875,-.0625,-.25,.1875,.25,.25,'stone'),bx(-.125,.25,-.1875,.125,.3125,.125,'stone')],
 crumb:[bx(-.03125,-.03125,-.03125,.03125,.03125,.03125,'soil')]};
const HAVE={};let used={};
function prop(name,pos,quat,scale){const a=HAVE[name]||(HAVE[name]=[]),i=used[name]=(used[name]||0)+1;if(!THINGS[name])throw new Error('no such thing '+name);
 if(a.length<i){if(!a.geo)a.geo=facesOf(THINGS[name],null);const m=new T3.Mesh(a.geo,landMat),c=new T3.Mesh(a.geo,depthLand);m.frustumCulled=c.frustumCulled=false;scene.add(m);casts.add(c);a.push([m,c]);}
 for(const m of a[i-1]){m.visible=true;m.position.set(...pos);m.quaternion.set(...(quat||[0,0,0,1]));m.scale.setScalar(scale||1);}}
// ================================================================ a frame
function begin(){for(const n in KIND)KIND[n].n=0;calls=0;STAGE.miss.length=0;used={};for(const n in HAVE)for(const p of HAVE[n])p[0].visible=p[1].visible=false;}
function end(){fresh();for(const n in KIND){const k=KIND[n];k.tint.needsUpdate=true;k.tint.updateRange.count=k.n*2;for(const m of k.mesh)if(m){const a=m[0].instanceMatrix;a.updateRange.count=Math.max(16,k.n*16);a.needsUpdate=true;m[0].count=m[1].count=k.n;m[0].visible=m[1].visible=k.n>0;}}}
let view={from:[7,6,9],to:[7,-.5,0],fov:45};
function look(c){view=c;cam.fov=c.fov||40;cam.up.set(...(c.up||[0,1,0]));cam.position.set(...c.from);cam.lookAt(...c.to);cam.updateProjectionMatrix();cam.updateMatrixWorld();U.eye.value.set(...c.from);const s=scene.userData.sky.material.uniforms.inv.value;s.copy(cam.projectionMatrixInverse).premultiply(cam.matrixWorld);}
const target=n=>{const t=new T3.WebGLRenderTarget(n,n,{minFilter:T3.NearestFilter,magFilter:T3.NearestFilter,generateMipmaps:false});t.depthTexture=new T3.DepthTexture(n,n,T3.UnsignedIntType);t.depthTexture.format=T3.DepthFormat;t.depthTexture.minFilter=t.depthTexture.magFilter=T3.NearestFilter;return t;};
const MA=target(4096),MB=target(4096),MT=target(2048),light1=new T3.OrthographicCamera(-1,1,1,-1,1,161),half=new M4().set(.5,0,0,.5,0,.5,0,.5,0,0,.5,.5,0,0,0,1);U.mapA.value=MA.depthTexture;U.mapB.value=MB.depthTexture;U.mapT.value=MT.depthTexture;
/** One picture of depths, seen along `dir` round a place, R to each side; the place keeps to the picture's own grid, so that still edges stay still. */
function depths(t,at,dir,R,mat,scenes,back,deep){const c=light1;c.left=c.bottom=-R;c.right=c.top=R;c.near=.1;c.far=deep;c.up.set(0,Math.abs(dir.y)>.99?0:1,Math.abs(dir.y)>.99?-1:0);c.position.copy(dir);c.lookAt(0,0,0);c.updateMatrixWorld();
 const g=2*R/t.width,x=new V3().setFromMatrixColumn(c.matrixWorld,0),y=new V3().setFromMatrixColumn(c.matrixWorld,1),z=new V3().setFromMatrixColumn(c.matrixWorld,2),q=x.clone().multiplyScalar(Math.round(at.dot(x)/g)*g).addScaledVector(y,Math.round(at.dot(y)/g)*g).addScaledVector(z,at.dot(z)+back);
 c.position.copy(q);c.updateMatrixWorld();c.updateProjectionMatrix();c.matrixWorldInverse.copy(c.matrixWorld).invert();mat.multiplyMatrices(half,c.projectionMatrix).multiply(c.matrixWorldInverse);r.setRenderTarget(t);r.clear();for(const s of scenes)r.render(s,c);return g;}
function render(){const f=new V3(...view.from),t=new V3(...view.to),d=t.clone().sub(f),l=d.length(),R0=Math.min(13,Math.max(.5,l*Math.tan(cam.fov*RAD/2)*cam.aspect*1.25+.12)),R=Math.pow(1.12,Math.ceil(Math.log(R0)/Math.log(1.12))),up=new V3(0,1,0);
 U.texA.value=depths(MA,t,U.sun.value,R,U.matA.value,[casts,antCasts],70,140);U.texB.value=depths(MB,new V3(8,0,0),U.sun.value,42,U.matB.value,[casts,antCasts],90,180);const S=Math.min(9,R);depths(MT,t,up,S,U.matT.value,[antCasts],30,60);U.spanT.value=2*S;
 r.setRenderTarget(null);r.clear();r.render(scene,cam);}
const small=document.createElement('canvas');small.width=W;small.height=H;const pen=small.getContext('2d',{alpha:false});pen.imageSmoothingQuality='high';
/** The picture as a jpeg (base64), W x H, however finely it was drawn. */
function jpeg(q=.94){render();let c=r.domElement;if(SS!==1){pen.drawImage(c,0,0,W,H);c=small;}return c.toDataURL('image/jpeg',q).slice(23);}
light(0);
const STAGE=window.STAGE={setWorld,begin,ant,prop,end,light,look,render,jpeg,miss:[],world:where,jaws,
 /** The six standing foot points of a kind (her own units, true sides l1 l2 l3 r1 r2 r3, facing -z). */
 footOf:n=>KIND[n].legs.map(g=>[g.tip[0],0,g.tip[2]]),unitOf:n=>KIND[n].unit,clips:n=>Object.fromEntries(Object.entries(KIND[n].clips).map(([a,c])=>[a,c.T])),
 /** Seconds of the film, for the water and the clouds. */
 time:t=>{U.time.value=t;},room:n=>KIND[n].N,things:THINGS,U,KEYS};
window.ready=Promise.all(waits).then(()=>1);
})();

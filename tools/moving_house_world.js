// The land of the film "Moving house" (tools/moving_house_page.html draws it, tools/march*.js walks on it): boxes in blocks, y up, the way along +x.
// Pure JS: loads in node with require, and pasted into a page. The blocks stand on a grid whose edges are at n+.5; everything is in whole pixels (1/16).
class World{
 constructor(){this.boxes=[];this.cells=new Map();this.worn={trail:[],half:.42,patches:[]};}
 /** Puts a box; returns it. opts.ghost: drawn, not solid; opts.grain: 'x'|'y'|'z', the way bark runs; opts.top: the height its grass fringe hangs from. */
 box(x0,y0,z0,x1,y1,z1,mat,opts){
  const b={x0:Math.min(x0,x1),y0:Math.min(y0,y1),z0:Math.min(z0,z1),x1:Math.max(x0,x1),y1:Math.max(y0,y1),z1:Math.max(z0,z1),mat,...opts};
  this.boxes.push(b);if(!b.ghost)this._each(b,(k)=>{let c=this.cells.get(k);if(!c)this.cells.set(k,c=[]);c.push(b);});return b;}
 /** Takes a box away again. */
 drop(b){const i=this.boxes.indexOf(b);if(i>=0)this.boxes.splice(i,1);if(!b.ghost)this._each(b,k=>{const c=this.cells.get(k),j=c?c.indexOf(b):-1;if(j>=0)c.splice(j,1);});}
 _each(b,f){for(let i=Math.floor(b.x0);i<Math.ceil(b.x1);i++)for(let k=Math.floor(b.z0);k<Math.ceil(b.z1);k++)f((i+2048)*4096+k+2048);}
 _at(x,z){return this.cells.get((Math.floor(x)+2048)*4096+Math.floor(z)+2048);}
 /** Is this place inside something? (a box holds its lower faces, not its upper ones: standing on a top is not inside) */
 solid(x,y,z){const c=this._at(x,z);if(c)for(let i=0;i<c.length;i++){const b=c[i];if(x>=b.x0&&x<b.x1&&y>=b.y0&&y<b.y1&&z>=b.z0&&z<b.z1)return true;}return false;}
 /** The top of the highest solid box at x,z whose top is not above yTop; -Infinity where there is none. */
 height(x,z,yTop=1e9){let h=-Infinity;const c=this._at(x,z);if(c)for(let i=0;i<c.length;i++){const b=c[i];if(b.y1>h&&b.y1<=yTop+1e-9&&x>=b.x0&&x<b.x1&&z>=b.z0&&z<b.z1)h=b.y1;}return h;}
 /** Cuts a hole of this size out of all solid boxes put so far (what is left under a grass top is dirt). */
 cut(x0,y0,z0,x1,y1,z1){for(const b of this.boxes.filter(b=>!b.ghost&&b.x0<x1&&b.x1>x0&&b.y0<y1&&b.y1>y0&&b.z0<z1&&b.z1>z0)){this.drop(b);
  const o={};for(const k of ['grain','top'])if(b[k]!==undefined)o[k]=b[k];
  const p=(a,c,d,e,f,g)=>{if(e-a>1e-6&&f-c>1e-6&&g-d>1e-6)this.box(a,c,d,e,f,g,b.mat==='grass'&&f<b.y1-1e-6?'dirt':b.mat,o);};
  const ya=Math.max(b.y0,y0),yb=Math.min(b.y1,y1),xa=Math.max(b.x0,x0),xb=Math.min(b.x1,x1);
  p(b.x0,b.y0,b.z0,b.x1,ya,b.z1);p(b.x0,yb,b.z0,b.x1,b.y1,b.z1);p(b.x0,ya,b.z0,xa,yb,b.z1);p(xb,ya,b.z0,b.x1,yb,b.z1);
  p(xa,ya,b.z0,xb,yb,Math.max(b.z0,z0));p(xa,ya,Math.min(b.z1,z1),xb,yb,b.z1);}}
}
const dice=s=>()=>{s=(s*16807)%2147483647;return s/2147483647;};
const soft01=(v,a,b)=>{v=Math.min(1,Math.max(0,(v-a)/(b-a)));return v*v*(3-2*v);};
const px=v=>Math.round(v*16)/16,q4=v=>Math.round(v*4)/4;
function trailGap(trail,x,z){let b=1e9;for(let i=1;i<trail.length;i++){const [a,c]=trail[i-1],[e,f]=trail[i],l=(e-a)**2+(f-c)**2||1,k=Math.min(1,Math.max(0,((x-a)*(e-a)+(z-c)*(f-c))/l));b=Math.min(b,Math.hypot(a+(e-a)*k-x,c+(f-c)*k-z));}return b;}
/** The ground as whole blocks: high(i,k) is the top of the block whose middle is i,k; neighbours of one height become one box. */
function ground(w,i0,k0,i1,k1,high){const W=i1-i0,H=[],done=new Uint8Array(W*(k1-k0));for(let k=k0;k<k1;k++)for(let i=i0;i<i1;i++)H.push(high(i,k));
 const at=(i,k)=>(k-k0)*W+i-i0;
 for(let k=k0;k<k1;k++)for(let i=i0;i<i1;i++){if(done[at(i,k)])continue;const h=H[at(i,k)];if(h===null)continue;
  let e=i+1;while(e<i1&&!done[at(e,k)]&&H[at(e,k)]===h&&e-i<16)e++;
  let f=k+1;for(;f<k1&&f-k<16;f++){let ok=true;for(let j=i;j<e&&ok;j++)ok=!done[at(j,f)]&&H[at(j,f)]===h;if(!ok)break;}
  for(let b=k;b<f;b++)for(let a=i;a<e;a++)done[at(a,b)]=1;
  w.box(i-.5,h-4,k-.5,e-.5,h,f-.5,'grass',{top:h});}}
/** Soft hills in whole blocks, only far from the way; flat: how wide the flat land is. */
const rise=(i,k,cx,flatX,flatZ)=>{const dx=Math.max(0,Math.abs(i-cx)-flatX),dz=Math.max(0,Math.abs(k)-flatZ),d=Math.hypot(dx,dz);if(!d)return 0;
 const n=Math.sin(i*.083+1.3)*Math.cos(k*.071+.4)+.6*Math.sin(i*.041-k*.057+2.2)+.35*Math.sin(i*.19+k*.13);
 return Math.max(0,Math.round(soft01(d,4,46)*(4.2+3.4*n)+soft01(d,2,12)*n*.6));};
/** A flat-topped savanna tree; far: only drawn. s: how big. */
function flatTree(w,x,y,z,s,R,far=true){const o={ghost:far},T=(a,b,c,d,e,f)=>w.box(px(a),px(b),px(c),px(d),px(e),px(f),'bark',o),h=y+(3+R()*2)*s,t=.3*s;let cx=x,cz=z,lx=(R()-.5)*1.6*s,lz=(R()-.5)*1.2*s,N=4;
 for(let i=0;i<N;i++){T(cx-t,y+(h-y)*i/N-(i?0:.5),cz-t,cx+t,y+(h-y)*(i+1)/N+.1,cz+t);if(i<N-1){cx+=lx/N;cz+=lz/N;}}
 const g=(a,b,r,p,hh)=>{r=Math.max(1,Math.round(r));for(let k=-r;k<=r;k++){const m=Math.round(Math.sqrt(Math.max(0,r*r+.8-k*k))+.1);if(m>0)w.box(px(a-m+.0),px(p),px(b+k-.5),px(a+m),px(p+hh),px(b+k+.5),'leaves',{ghost:true});}};
 g(cx,cz,2.7*s,h,.75);g(cx+(R()-.5)*s,cz+(R()-.5)*s,1.7*s,h+.75,.6);const a=R()*6.3;g(cx+Math.cos(a)*2.4*s,cz+Math.sin(a)*2*s,1.5*s,h-.8*s,.6);
 const ex=cx+Math.cos(a)*1.4*s,ez=cz+Math.sin(a)*1.2*s;T(Math.min(cx,ex),h-.9*s,ez-.15*s,Math.max(cx,ex),h-.6*s,ez+.15*s);}
/** Far trees, tufts and stones round a way. */
function wild(w,trail,x0,x1,seed,no=()=>false){const R=dice(seed);
 const cx=(x0+x1)/2;for(let n=0,t=0;n<46&&t<900;t++){const x=Math.round(cx+(R()-.5)*120),z=Math.round((R()-.5)*120);if(Math.abs(z)<15&&x>x0-16&&x<x1+16)continue;if(z>0&&z<24&&x>x0-5&&x<x1+5)continue;const h=w.height(x+.01,z+.01);if(!(h>-50))continue;flatTree(w,x,h,z,.75+R()*.6,R);n++;}
 for(let n=0,t=0;n<230&&t<4000;t++){const near=n<120,x=px(near?x0-3+R()*(x1-x0+6):cx+(R()-.5)*60),z=px(near?(R()-.5)*13:(R()-.5)*50);const off=trailGap(trail,x,z);if(off<(z>0?1.5:.95)||off<2.6&&R()<.5||no(x,z))continue;const h=w.height(x,z);
  if(!(h>-50)||[[.3,0],[-.3,0],[0,.3],[0,-.3]].some(([a,b])=>w.height(x+a,z+b)!==h))continue;const s=.375,l=px(.25+R()*.5);w.box(x-s,h,z-s,x+s,h+l,z+s,'tuft',{ghost:true,seed:Math.floor(R()*999)});n++;}
 for(let n=0,t=0;n<34&&t<900;t++){const x=px(x0-1+R()*(x1-x0+2)),z=px((R()-.5)*8),a=px(.1+R()*.2),b=px(.1+R()*.2),c=px(.08+R()*.14);if(trailGap(trail,x,z)<.72+a||no(x,z))continue;const h=w.height(x,z);
  if(!(h>-50)||[[a,b],[-a,b],[a,-b],[-a,-b]].some(([e,f])=>w.height(x+e,z+f)!==h))continue;w.box(x-a/2,h-.0625,z-b/2,x+a/2,h+c,z+b/2,'stone');n++;}}
/** A root that creeps away in steps: from a place, the way it goes, how long, how high and wide it begins. */
function root(w,x,y,z,dx,dz,len,high,wide,R,o={}){const N=Math.max(3,Math.round(len/.25));let s=0;for(let i=0;i<N;i++){const k=i/(N-1),h=.09+(high-.09)*(1-k)**2.3,v=Math.max(.125,px(wide*(1-.62*k))),ax=Math.abs(dx)>Math.abs(dz);
  s+=(R()-.5)*.1;const p=(q)=>px(q-v/2)+v/2,a=ax?px(x+dx*i*.25):p(x+dx*i*.25+s),c=ax?p(z+dz*i*.25+s):px(z+dz*i*.25),L=.1875;
  w.box(a-(ax?L:v/2),y-.25,c-(ax?v/2:L),a+(ax?L:v/2),y+px(h),c+(ax?v/2:L),'bark',{grain:ax?'x':'z',...o});}}
/** A crown of leaf blocks round a place. */
function crown(w,x,y,z,rx,ry,rz,R){for(let j=-Math.ceil(ry);j<=ry;j++)for(let k=-Math.ceil(rz);k<=rz;k++){const q=1-(j/ry)**2-(k/rz)**2;if(q<=0)continue;let m=Math.round(rx*Math.sqrt(q)+(R()-.5)*1.3);if(m<1)continue;const a=Math.round((R()-.5)*1.2);w.box(x-m+a,y+j-.5,z+k-.5,x+m+a,y+j+.5,z+k+.5,'leaves',{ghost:true});}}
/** Dug-out crumbs: a low heap of 4-pixel cubes. rows: how many cubes each layer has across. */
function heap(w,x,y,z,rx,rz,R,no=()=>false){x=q4(x);z=q4(z);for(let i=-rx;i<=rx;i++)for(let k=-rz;k<=rz;k++){const d=Math.hypot(i/rx,k/rz)+R()*.3;const a=x+i*.25,c=z+k*.25;if(d>1.05||no(a,c))continue;const n=d<.6?2:1;w.box(a,y-.0625,c,a+.25,y+n*.25*(n===1?(R()<.5?.5:1):1),c+.25,'soil');}}

function movingHouse(){const w=new World(),R=dice(4711);
 const edge=k=>Math.abs(k)<4?0:Math.round(2.2*Math.sin(k*.23+(k>0?2.4:.9))+1.6*Math.sin(k*.11+.5)-(k<0?1.2:1.5));   // the drop is straight at the way, and wanders off further away
 const trail=[[-1.4,0],[.5,0],[1.4,.02],[2.1,.18],[2.9,.38],[3.6,.34],[4.3,.12],[4.9,0],[6.2,0],[7,0],[9.1,0],[9.8,-.14],[10.6,-.3],[11.4,-.22],[12.1,-.04],[12.6,0],[14.9,0]];
 const bank=(i,k)=>i>=14&&i<=19&&k>=-3&&k<=(i>17?2:3)&&!(i===14&&(k===-3||k===3));    // where the new tree stands
 ground(w,-64,-66,80,66,(i,k)=>{const h=rise(i,k,7,15,13);if(i<=5+edge(k))return h;return bank(i,k)?0:h-1;});
 // --- the water: one block and a bit, across; further off it bends in whole blocks
 const run=(k0,k1,x)=>{w.cut(x,-2,k0,x+1.25,9,k1);w.box(x,-2,k0,x+1.25,-1.3,k1,'water',{ghost:true});};run(-5.5,6.5,7.5);
 for(const [s,L] of [[-1,[5.5,9.5,8.5, 9.5,12.5,10.5, 12.5,18.5,11.5, 18.5,23.5,13.5, 23.5,33.5,14.5, 33.5,60.5,16.5]],[1,[6.5,11.5,8.5, 11.5,18.5,9.5, 18.5,30.5,10.5]]]){let was=7.5;for(let i=0;i<L.length;i+=3){const a=L[i],b=L[i+1],x=L[i+2],z=s<0?[-a-1,-a]:[a,a+1];if(s<0)run(-b,-a-1,x);else run(a+1,b,x);
  w.cut(was,-2,z[0],x+1.25,9,z[1]);w.box(was,-2,z[0],x+1.25,-1.3,z[1],'water',{ghost:true});was=x;}}
 // the fallen branch over it, let into both banks, level with the ground
 w.cut(7,-1.375,-.25,9.25,-1,.25);const bk={grain:'x'};w.box(7,-1.375,-.25,9.25,-1,.25,'bark',bk);
 for(const [a,b,z] of [[7,9.125,-.3125],[7.125,9.25,.25]]){w.cut(a,-1.3125,z,b,-1,z+.0625);w.box(a,-1.3125,z,b,-1.0625,z+.0625,'bark',bk);}    // rounder than a plank
 for(const [a,c,l,h] of [[9.1875,.5,.375,.125],[9.5,.625,.4375,.125],[9.875,.8125,.375,.0625]])w.box(a,-1.0625,c,a+l,-1+h,c+.1875,'bark',bk);    // its thin end lies beside the way
 w.box(7.6875,-1.3125,-.5,7.875,-1.125,-.25,'bark',{grain:'z'});w.box(7.75,-1.3125,-.75,7.875,-1.1875,-.5,'bark',{grain:'z'});w.box(8.3125,-1.3125,.25,8.5,-1.125,.4375,'bark',{grain:'z'});
 // --- the old tree: its foot, the hole in it, the trunk, its roots, its crown
 const B=(a,b,c,d,e,f,o)=>w.box(a,b,c,d,e,f,'bark',o);
 w.box(-2.5,-.5,-1.5,-1.5,.75,1.5,'soil');w.box(-1.5,-.5,-1.5,.25,.75,-.5,'soil');w.box(-1.5,-.5,.5,.25,.75,1.5,'soil');    // the dark way in is lined with soil
 w.cut(-1.75,-.0,-.5,-1.5,.5,.25);
 B(.25,-.5,-1.25,.5,1.25,-.5);B(.25,-.5,.5,.5,1.25,1.25);B(-2.5,.75,-1.5,.25,1.5,1.5);B(.25,.75,-.5,.5,1.375,.5);B(.5,.75,-.625,.625,1,.4375,{grain:'z'});B(.5,-.25,-.75,.625,.875,-.5);B(.5,-.25,.5,.6875,.75,.6875);
 B(-2.75,-.5,-1.25,-2.5,1.25,1.25);B(-2.25,-.5,-1.75,0,1.25,-1.5);B(-2.25,-.5,1.5,0,1.25,1.75);
 B(-2.25,1.5,-1.25,.25,3,1.25);B(-2.5,1.5,-.75,-2.25,2.25,.75);B(.25,1.375,-.75,.375,2.25,.25);B(-1.75,1.5,1.25,-.5,2.25,1.4375);B(-1.75,1.5,-1.4375,-.5,2.5,-1.25);
 B(-2.25,3,-1.25,.0,7.5,1);B(-2,7.5,-1,-.25,10,.75);
 B(0,5,-.5,1.5,5.75,.25,{grain:'x'});B(1.5,5.25,-.375,2.5,6.75,.375);B(-3.75,5.75,-.5,-2.25,6.5,.25,{grain:'x'});B(-4.25,6,-.5,-3.5,7.5,.25);B(-1.5,5.5,1,-.75,6.25,2.5,{grain:'z'});B(-1.5,5.75,2.25,-.75,7.25,3);
 root(w,.6,0,-1.05,.80,-.55,1.9,.9,.5,R);root(w,.6,0,1.15,.75,.62,1.7,1.0,.5,R);root(w,-.4,0,1.85,.35,.95,1.9,1.1,.5625,R);root(w,-2,0,1.8,-.5,.9,1.6,.9,.5,R);
 root(w,-.6,0,-1.85,.4,-.9,1.8,1.0,.5,R);root(w,-2.8,0,.6,-.95,.3,1.8,.9,.5,R);root(w,-2.8,0,-.8,-.9,-.5,1.7,.9,.5,R);
 crown(w,-1,9,0,5.2,2.4,4.6,R);crown(w,2,8,.5,2.8,1.5,2.4,R);crown(w,-4.5,8.5,-1,2.6,1.5,2.4,R);crown(w,-1,8.2,3.4,2.4,1.4,1.8,R);
 heap(w,1.75,0,-1.5,3,2,R,(a,c)=>a<1.1);
 // --- the new tree on its bank: two trunks that lean together, a big root arched over the hole
 w.cut(13.5,-1,-.5,15.25,-.25,.5);w.cut(15.25,-1,-.5,15.5,-.5,.25);
 // what one sees of the way in is soil: the bank itself. The arch over it:
 B(13.125,-1.25,-.9375,13.5,-.5,-.5);B(13.125,-1.25,.5,13.5,-.375,.875);B(13.1875,-.5,-.875,13.5,-.125,-.5625);B(13.25,-.25,-.75,13.5,.125,.75,{grain:'z'});B(13.1875,-.375,.5625,13.5,0,.8125);B(12.8125,-1.25,-1.0625,13.125,-.8125,-.75,{grain:'x'});B(12.875,-1.25,.6875,13.125,-.75,.9375,{grain:'x'});
 B(13.5,-.0625,-.5,14.25,.25,.5,{grain:'x'});B(14,0,-.75,14.75,.5,.75);
 const lean=(x,z,X,Z,h,t,n)=>{for(let i=0;i<n;i++){const k=i/(n-1),a=px(x+(X-x)*k),c=px(z+(Z-z)*k),r=px(t*(1-.22*k));B(a-r,i?px(h*i/n)-.0625:-.25,c-r,a+r,px(h*(i+1)/n),c+r);}};
 lean(14.7,-1.4,15.5,-.3,4,.625,13);lean(15.9,1.5,15.6,.25,4,.5625,13);
 B(14.875,3.9375,-.75,16.125,6,.625);B(15,6,-.5,16,8,.5);B(13.5,5,-.25,14.875,5.625,.25,{grain:'x'});B(12.75,5.25,-.25,13.5,6.75,.25);B(16.125,4.75,-.25,17.75,5.375,.25,{grain:'x'});B(17.5,5,-.25,18.125,6.75,.25);
 root(w,14.1,0,-1.7,-.6,-.35,.9,.7,.5,R);root(w,14.7,0,-2.2,.3,-.9,1.0,.7,.4375,R);root(w,15.4,0,1.9,-.95,.35,1.5,.75,.5,R);root(w,16.5,0,1.9,.85,.4,1.2,.75,.4375,R);root(w,15.9,0,-1.4,.9,-.4,1.6,.7,.4375,R);
 // roots that come over the edge of the bank and creep away on the ground below
 for(const [z,s] of [[1.5,1],[-1.75,-1]]){B(13.5,-.0625,z-.1875,14.5,.1875,z+.1875,{grain:'x'});B(13.375,-.4375,z-.1875,13.5,.125,z+.1875);B(13.25,-.75,z-.1875+s*.0625,13.5,-.125,z+.125+s*.0625);B(13.125,-1.25,z-.125+s*.125,13.4375,-.5625,z+.125+s*.125);B(12.8125,-1.25,z-.125+s*.1875,13.1875,-.8125,z+.125+s*.1875,{grain:'x'});B(12.4375,-1.25,z-.0625+s*.25,12.875,-.875,z+.125+s*.25,{grain:'x'});B(12.125,-1.25,z-.0625+s*.3125,12.5,-.9375,z+.0625+s*.3125,{grain:'x'});}
 crown(w,15.5,8,0,4.4,1.7,4,R);crown(w,12.5,7.3,-.5,2.4,1.2,2.2,R);crown(w,18.3,7.4,.6,2.4,1.2,2.2,R);
 heap(w,12,-1,1.25,2,1,R);
 w.worn={trail,half:.42,patches:[[1.1,0,.95],[1.7,-1.3,.8],[12.7,0,.8],[12,1.3,.55],[5.4,0,.6],[7.2,0,.45],[9.1,0,.45]]};
 const no=(x,z)=>x<.9&&x>-3.5&&Math.abs(z)<2.6||x>12.6&&x<18&&Math.abs(z)<2.4;
 wild(w,trail,-3,18,99,no);
 return {world:w,trail,half:.42,narrow:[{name:'old_hole',from:[-1.5,0],to:[.625,0],half:.46},{name:'bridge',from:[7.5,0],to:[8.75,0],half:.23},{name:'new_hole',from:[13.125,0],to:[15.25,0],half:.46}],
  places:{old_hole:[.5,0,0],old_dark:[-1.3,0,0],old_heap:[1.75,0,-1.4],step:[5.5,0,0],step_foot:[5.5,-1,0],bridge0:[7.5,-1,0],bridge1:[8.75,-1,0],water:[8.125,-1.3,1],pod:[10.6,-1,-.3],new_heap:[12.1,-1,1.35],new_hole:[13.5,-1,0],new_dark:[15,-1,0],old_tree:[-1,0,0],new_tree:[15.5,0,0]}};}

/** The test strips: 14 blocks of plain grass, the way along x at z 0 (the trap is at x 7.5). */
function course(name){const w=new World();let trail=[[0,0],[14,0]],narrow=[],places={start:[0,0,0],end:[14,0,0]};const up=name==='step_up'?1:name==='step_down'?-1:0;
 if(name==='corner'){trail=[[0,0],[7,0],[7,7]];places={start:[0,0,0],end:[7,0,7],corner:[7,0,0]};}
 ground(w,-34,-46,50,40,(i,k)=>{const h=rise(i,k,7,14,13);return i>=8?h+up:h;});
 if(up){places.step=[7.5,Math.max(0,up),0];places.end=[14,up,0];}
 if(name==='narrow'){w.box(7,-.0625,-.6875,7.5,.4375,-.11,'stone');w.box(7.0625,-.0625,.11,7.5625,.375,.75,'stone');narrow=[{name:'stones',from:[7,0],to:[7.5625,0],half:.11}];places.gap=[7.28,0,0];}
 // walls right across the way with gaps in them: [from x, to x, the open places in z]
 const walls={two:[[7,7.5,[[-.36,-.14],[.14,.36]]]],unequal:[[7,7.5,[[-.40,-.28],[.05,.27]]]],offset:[[7,7.4,[[-.38,-.16]]],[8.2,8.6,[[.16,.38]]]]}[name]||[];
 for(const [x0,x1,open] of walls){let z=-.82;for(const [a,b] of [...open,[.82,.82]]){if(a>z)w.box(x0,-.0625,z,x1,4,a,'stone');z=b;}}
 if(name==='hole'){w.cut(6.5,-1,0,7.5,9,1);places.hole=[7,-1,.5];}
 if(name==='blocked')places.stone=[7,0,0];           // the stone that comes: w.box(6.8,-.0625,-.25,7.2,.3125,.25,'stone') at the moment it falls; the page draws it from then on
 w.worn={trail,half:.42,patches:name==='corner'?[[7,0,.6]]:[]};wild(w,trail,0,name==='corner'?9:14,77,name==='hole'?(x,z)=>x>5.8&&x<8.2&&z>-1&&z<2:()=>false);
 return {world:w,trail,half:.42,narrow,places};}
if(typeof module!=='undefined')module.exports={World,movingHouse,course,trailGap};

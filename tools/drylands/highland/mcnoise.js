// Minecraft 1.21.1's own climate noises from a world seed (so the page stands on real land, river line included).
const crypto=require('crypto');const M=(1n<<64n)-1n,rot=(x,k)=>((x<<BigInt(k))|(x>>BigInt(64-k)))&M;
const mix=x=>{x=((x^(x>>30n))*0xBF58476D1CE4E5B9n)&M;x=((x^(x>>27n))*0x94D049BB133111EBn)&M;return x^(x>>31n)};
class Rnd{constructor(a,b){this.a=a;this.b=b;if(!a&&!b){this.a=0x9E3779B97F4A7C15n;this.b=0x6A09E667F3BCC909n}}
 long(){const l=this.a;let m=this.b;const r=(rot((l+m)&M,17)+l)&M;m^=l;this.a=(rot(l,49)^m^((m<<21n)&M))&M;this.b=rot(m,28);return r}
 double(){return Number(this.long()>>11n)*1.1102230246251565e-16}
 int(n){const B=BigInt(n);let m=(this.long()&0xffffffffn)*B,q=m&0xffffffffn;if(q<B){const t=((1n<<32n)-B)%B;while(q<t){m=(this.long()&0xffffffffn)*B;q=m&0xffffffffn}}return Number(m>>32n)}
 fork(){const a=this.long(),b=this.long();return s=>{const h=crypto.createHash('md5').update(s).digest();return new Rnd(h.readBigUInt64BE(0)^a,h.readBigUInt64BE(8)^b)}}}
const GR=[[1,1,0],[-1,1,0],[1,-1,0],[-1,-1,0],[1,0,1],[-1,0,1],[1,0,-1],[-1,0,-1],[0,1,1],[0,-1,1],[0,1,-1],[0,-1,-1],[1,1,0],[0,-1,1],[-1,1,0],[0,-1,-1]];
function improved(r){const xo=r.double()*256,yo=r.double()*256,zo=r.double()*256,p=new Uint8Array(256);for(let i=0;i<256;i++)p[i]=i;for(let i=0;i<256;i++){const k=r.int(256-i),t=p[i];p[i]=p[i+k];p[i+k]=t}
 const P=i=>p[i&255],g=(h,x,y,z)=>{const q=GR[h&15];return q[0]*x+q[1]*y+q[2]*z},f=t=>t*t*t*(t*(t*6-15)+10),L=(t,a,b)=>a+t*(b-a);
 return(x,y,z)=>{x+=xo;y+=yo;z+=zo;const i=Math.floor(x),j=Math.floor(y),k=Math.floor(z);x-=i;y-=j;z-=k;const u=f(x),v=f(y),w=f(z),a=P(i),b=P(i+1),aa=P(a+j),ab=P(a+j+1),ba=P(b+j),bb=P(b+j+1);
  return L(w,L(v,L(u,g(P(aa+k),x,y,z),g(P(ba+k),x-1,y,z)),L(u,g(P(ab+k),x,y-1,z),g(P(bb+k),x-1,y-1,z))),L(v,L(u,g(P(aa+k+1),x,y,z-1),g(P(ba+k+1),x-1,y,z-1)),L(u,g(P(ab+k+1),x,y-1,z-1),g(P(bb+k+1),x-1,y-1,z-1))))}}
function perlin(r,first,amps){const pos=r.fork(),lv=amps.map((a,i)=>a?improved(pos('octave_'+(first+i))):null),n=amps.length;return(x,y,z)=>{let s=0,d=2**first,e=2**(n-1)/(2**n-1);for(let i=0;i<n;i++){if(lv[i])s+=amps[i]*lv[i](x*d,y*d,z*d)*e;d*=2;e/=2}return s}}
function normal(r,first,amps){const a=perlin(r,first,amps),b=perlin(r,first,amps),ix=amps.map((v,i)=>v?i:-1).filter(i=>i>=0),sp=ix[ix.length-1]-ix[0],f=(1/6)/(.1*(1+1/(sp+1))),K=1.0181268882175227;return(x,y,z)=>(a(x,y,z)+b(x*K,y*K,z*K))*f}
module.exports=seed=>{const s=BigInt.asUintN(64,BigInt(seed)),l=s^0x6A09E667F3BCC909n,r=new Rnd(mix(l),mix((l+0x9E3779B97F4A7C15n)&M)).fork();
 const N=(k,f,a)=>normal(r('minecraft:'+k),f,a),off=N('offset',-3,[1,1,1,0]),n={t:N('temperature',-10,[1.5,0,1,0,0,0]),h:N('vegetation',-8,[1,1,0,0,0,0]),c:N('continentalness',-9,[1,1,2,2,2,1,1,1,1]),w:N('ridge',-7,[1,2,1,0,0,0])};
 return(x,z)=>{const X=x*.25+off(x*.25,0,z*.25)*4,Z=z*.25+off(z*.25,x*.25,0)*4;return{t:n.t(X,0,Z),h:n.h(X,0,Z),c:n.c(X,0,Z),w:n.w(X,0,Z)}}};

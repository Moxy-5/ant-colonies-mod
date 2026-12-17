// How high the steppes would stand and how steep the climb, on four seeds, by how much steppe lies round a spot
// (docs/plans/highland.md, "The rule for the land"): node tools/drylands/highland/lift.js
const mk=require('./mcnoise.js');const cl=v=>Math.min(1,Math.max(0,v)),sm=t=>{t=cl(t);return t*t*(3-2*t)};
const C=32,N=288,W=[];for(const seed of ['-3635740773639857461','1','20261106','424242']){const f=mk(seed),F={seed};for(const k of 'chtw')F[k]=new Float32Array(N*N);for(let i=0;i<N;i++)for(let j=0;j<N;j++){const v=f((i-N/2)*C,(j-N/2)*C);for(const k of 'chtw')F[k][i*N+j]=v[k]}W.push(F)}
const q=(a,p)=>a.length?a.sort((x,y)=>x-y)[Math.floor(a.length*p)]:0;
for(const R of [320,448,576])for(const soft of [.06]){const lands={flats:[],thorn:[],gold:[],steppe:[],wet:[]},peaks=[],small=[],sl=[];
 const ker=[];let sum=0;const r=Math.ceil(R/C);for(let a=-r;a<=r;a++)for(let b=-r;b<=r;b++){const d=Math.hypot(a,b)*C/R;if(d<1){const w=(1-d*d)**2;ker.push([a,b,w]);sum+=w}}
 for(const F of W){const s=new Float32Array(N*N),id=new Uint8Array(N*N),L=new Float32Array(N*N);
  for(let k=0;k<N*N;k++){const c=F.c[k],h=F.h[k],t=F.t[k];const thorn=Math.min(t-.30,h+.24),flats=Math.min(-.32-h,t-.09,.56-t),m=Math.min((c-.40)*.8,.02-h,-thorn,-flats,t-.05,.6-t);s[k]=sm(.5+m/soft);id[k]=m>0?4:h>.02||c<-.1||t<.05||t>.6?5:flats>0?1:thorn>0?2:3}
  for(let i=r;i<N-r;i++)for(let j=r;j<N-r;j++){let v=0;for(const [a,b,w] of ker)v+=s[(i+a)*N+j+b]*w;v/=sum;L[i*N+j]=1-Math.exp(-v/.45)}
  const nm=['','flats','thorn','gold','steppe','wet'];for(let i=r+1;i<N-r-1;i++)for(let j=r+1;j<N-r-1;j++){const k=i*N+j;lands[nm[id[k]]].push(L[k]);const g=Math.hypot(L[k+N]-L[k-N],L[k+1]-L[k-1])/(2*C);if(L[k]>.08)sl.push(g)}
  const seen=new Uint8Array(N*N);for(let k=0;k<N*N;k++){const I=k/N|0,J=k%N;if(id[k]!==4||seen[k]||I<r+2||J<r+2||I>N-r-3||J>N-r-3)continue;let n=0,m=0;const st=[k];seen[k]=1;while(st.length){const p=st.pop();n++;m=Math.max(m,L[p]);for(const o of [1,-1,N,-N])if(p+o>0&&p+o<N*N&&id[p+o]===4&&!seen[p+o]){seen[p+o]=1;st.push(p+o)}}(n>=100?peaks:small).push(m)}}
 const typ=q(peaks,.5),k=32/typ;console.log('\nR',R,'steppes over 320 across:',peaks.length,'heights 10/50/90/max',[.1,.5,.9,.999].map(p=>(q(peaks,p)*k).toFixed(0)).join(' '),'| smaller ones',small.length,'median',(q(small,.5)*k).toFixed(0));
 console.log('  slope half 1 in',(1/(q(sl,.5)*k)).toFixed(1),' tenth 1 in',(1/(q(sl,.9)*k)).toFixed(1),' worst 1 in',(1/(q(sl,.995)*k)).toFixed(1));for(const n in lands)console.log('  ',n.padEnd(7),'blocks up 50/90/99%',[.5,.9,.99].map(p=>(q(lands[n],p)*k).toFixed(0)).join(' '));}

// How much of a savanna (shape 8 of the dump: 0.00, 0.60, 0.30) lies at least N blocks from river water.
//   node tools/drylands/far.js <folder of dumps>
const fs=require('fs');
for (const seed of ['-3635740773639857461','1','20261106','424242']) {
const b=fs.readFileSync(require('path').join(process.argv[2],'drylands_seed_'+seed+'.bin'));const side=b.readInt32BE(0),cnt=b.readInt32BE(8);let o=12+cnt*12;const n=side*side;
const codes=new Uint8Array(b.buffer,b.byteOffset+o+20*n+8*n,n);
const d=new Float32Array(n).fill(1e9),D=1.41421356;for(let c=0;c<n;c++)if(codes[c]===5||codes[c]===17)d[c]=0;
for(let i=0;i<side;i++)for(let j=0;j<side;j++){const c=i*side+j;let v=d[c];if(i>0){v=Math.min(v,d[c-side]+1);if(j>0)v=Math.min(v,d[c-side-1]+D);if(j<side-1)v=Math.min(v,d[c-side+1]+D)}if(j>0)v=Math.min(v,d[c-1]+1);d[c]=v}
for(let i=side-1;i>=0;i--)for(let j=side-1;j>=0;j--){const c=i*side+j;let v=d[c];if(i<side-1){v=Math.min(v,d[c+side]+1);if(j>0)v=Math.min(v,d[c+side-1]+D);if(j<side-1)v=Math.min(v,d[c+side+1]+D)}if(j<side-1)v=Math.min(v,d[c+1]+1);d[c]=v}
let sys=0;const far={64:0,96:0,128:0,160:0,200:0,250:0,300:0};let land=0;
for(let c=0;c<n;c++){if(codes[c]>=1&&codes[c]<=5){sys++;for(const k in far)if(d[c]*32>=k)far[k]++}}
console.log('seed',seed,'share of the savanna at least N blocks from river water:',Object.entries(far).map(([k,v])=>k+': '+(100*v/sys).toFixed(1)+'%').join(', '));
}

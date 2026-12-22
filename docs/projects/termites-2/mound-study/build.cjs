const fs=require('fs'),p=require('path'),src=p.join(process.cwd(),'savanna/src/main/resources/assets/antcolonies/textures/block'),out='docs/projects/termites-2/'
const urls=['setting','dry','old','fresh'].map(n=>'data:image/png;base64,'+fs.readFileSync(p.join(src,'termite_mound_'+n+'_side.png')).toString('base64'))
const plans=Object.fromEntries([4,8,13].map(h=>[h,fs.readFileSync(p.join(__dirname,'seed_42_max13_stage_'+h+'.txt'),'utf8').trim().split(/\r?\n/).map(row=>row.trim().split(/\s+/).map(x=>isNaN(+x)?x:+x))]))
const cathedral=Object.fromEntries([4,8,13].map(h=>[h,fs.readFileSync(p.join(__dirname,'seed_42_cathedral_'+h+'.txt'),'utf8').trim().split(/\r?\n/).map(row=>row.trim().split(/\s+/).map(x=>isNaN(+x)?x:+x))]))
let js=require('esbuild').buildSync({entryPoints:[p.join(__dirname,'study.mjs')],nodePaths:require.resolve.paths('three'),bundle:true,minify:true,write:false,define:{CATHEDRAL:JSON.stringify(cathedral),PLANS:JSON.stringify(plans),TEXTURES:JSON.stringify(urls)}}).outputFiles[0].text
const lic=fs.readFileSync(p.join(p.dirname(require.resolve('three')),'../LICENSE'),'utf8')
fs.writeFileSync(out+'Mound-viewer.html',fs.readFileSync(p.join(__dirname,'shell.txt'),'utf8').replace('APPHERE',()=>js.replaceAll('</script','<\\/script'))+'<!--'+lic+'-->')





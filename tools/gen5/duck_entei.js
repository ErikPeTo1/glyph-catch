// Entei by Hail to the Duck (made in Glyph Museum), 25x25 as shown on the Glyph Matrix: '-' = off the circle
const {PNG}=require('pngjs');const fs=require('fs');const {preview}=require('./conv');
const RES=__dirname+'/../../app/src/main/res/drawable/';
const rows=`------000000ffffffffffffff000000------
----000000ffffffe407ffffff41354c000000----
---0000fffffffffff724ff5456d1ba1affff0000---
--0000ffff5dffa199ffac00cfc99b782cb4ffff0000--
-0000ffffff3563bbffdab600aa9f742c9900ffffff0000-
-00ffffffaad4a6a1ffaca4a65893584861ba355ccdff00-
0000ffacff2f97a4ffffa6ae0000003de0f771469997000000
00ffff00ffdc0037ffaa9d00f9fffffbf1a400354309ffff00
00ffffc78cffffffffd4ebffd1cfd199542e1301111500d600
ffffff00000000ffffffdca4a6050000154543003700ffffff
ffffff508d4c0026ffff97860056ff0954580b2e314100ffff
ffffdc7c007100fff556a4ff3913053b48acb084820000ffff
fffffffff193b40bffffffffff9f462c3b413b99b8ac00ffff
fffffffd54993de0ffffffffffff5f3399002e313f5f6100ff
ffffff001ea83fff8a03438fffffda00b237170000ffffffff
fffffffffb7852ff4100000056ffcb00b03b134800ffffffff
00ffffffff6b45ff0013002035bdd600ae2e004133c1ffff00
00ffffcfe03da69500ff2c00ff3fda005c4300504500ffff00
0000d1d4d213aa2e007100000000d25a522f004c431aff0000
-00d2c7b0152e80000f0311115c35452600a3173f370000-
-0000d89d5d00652c4a37453d8dcb8c1a00de0041430000-
--000097a69924543d3f39358ad4da3313c500330000--
---0000cbcfcdb2b6ae54338dd4ffffdadebf0000---
----000000cdd1d1c5cfdce2ffffffff000000----
------000000d1d4cb6dedffff000000------`.split('\n').map(r=>r.match(/-|[0-9a-f]{2}/g));
rows.forEach((r,y)=>{if(r.length!==25)throw new Error('row '+y+' has '+r.length);});
const mask=PNG.sync.read(fs.readFileSync(RES+'sprite_0025.png'));
const sp=new PNG({width:25,height:25});
rows.flat().forEach((c,i)=>{const a=mask.data[i*4+3];const v=c==='-'||!a?0:parseInt(c,16);sp.data[i*4]=sp.data[i*4+1]=sp.data[i*4+2]=v;sp.data[i*4+3]=a;});
fs.writeFileSync(RES+'sprite_0244.png',PNG.sync.write(sp));
fs.writeFileSync(RES+'matrix_0244.png',PNG.sync.write(preview(sp)));

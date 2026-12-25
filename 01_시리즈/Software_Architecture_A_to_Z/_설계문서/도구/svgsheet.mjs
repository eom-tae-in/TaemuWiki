import {createRequire} from 'module'; import fs from 'fs'; import path from 'path';
const {chromium}=createRequire('/opt/node22/lib/node_modules/')('playwright');
const [out,...files]=process.argv.slice(2);
const b=await chromium.launch(); const p=await b.newPage({viewport:{width:1500,height:900}});
await p.setContent('<body style="margin:8px;display:grid;grid-template-columns:730px 730px;gap:10px;align-items:start">'+files.map((f,i)=>`<div class="s">${fs.readFileSync(f,'utf8').replace(/id="(t|d|hatch|tip-\w+)"/g,(m,a)=>`id="${a}_${i}"`).replace(/url\(#(hatch|tip-\w+)\)/g,(m,a)=>`url(#${a}_${i})`)}</div>`).join('')+'</body>');
await p.screenshot({path:out,fullPage:true}); await b.close();

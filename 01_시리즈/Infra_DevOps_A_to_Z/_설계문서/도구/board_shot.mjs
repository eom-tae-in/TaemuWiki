// Grafana 대시보드를 그림 파일로 저장해요: node board_shot.mjs http://127.0.0.1:포트 나올.png
import {createRequire} from 'module'; const {chromium} = createRequire('/opt/node22/lib/node_modules/')('playwright');
const [url, out] = process.argv.slice(2); const b = await chromium.launch({args: ['--no-proxy-server']}); const p = await b.newPage({viewport: {width: 1280, height: 1010}, deviceScaleFactor: 1.25});
await p.goto(url + '/d/moduta?kiosk&theme=light&from=now-6m&to=now&refresh=', {waitUntil: 'networkidle', timeout: 60000}).catch(() => {}); await p.waitForTimeout(6000); await p.screenshot({path: out}); await b.close();

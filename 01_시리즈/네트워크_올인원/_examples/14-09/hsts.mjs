// http 주소를 열 때 진짜로 무엇이 나가는지 봐요. 크롬의 다른 https 올리기는 꺼서 HSTS만 남겨요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start('--disable-features=HttpsUpgrades,HttpsFirstBalancedModeAutoEnable'), p = await c.newPage();
const open = async (name, url) => {
  const seen = []; const on = async r => { if (r.isNavigationRequest()) { const a = await r.response().catch(() => null); seen.push(`${new URL(r.url()).protocol.slice(0, -1)} ${a ? a.status() : '실패'}`); } };
  p.on('request', on); await p.goto(url).catch(() => {}); await p.waitForTimeout(200); p.off('request', on); say(name, 28, seen.join(', '));
};
await open('처음', 'http://www.example.com/');
await open('http로 HSTS를 받음', 'http://api.example.com/raw/remember');
await open('그 뒤 http로 열면', 'http://api.example.com/');
await open('https로 HSTS를 받음', 'https://example.com/remember');
await open('그 뒤 http로 열면', 'http://example.com/');
await open('서브도메인도', 'http://www.example.com/');
await open('max-age=0을 받음', 'https://example.com/forget');
await open('그 뒤 http로 열면', 'http://example.com/');
await end();

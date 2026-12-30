// 브라우저 각본에서 함께 쓰는 도구. 진짜 크롬을 화면 없이, 기본 설정 그대로 켜요
import { chromium } from 'playwright'; import { spawn } from 'child_process'; import { mkdtempSync } from 'fs';
// const { b, c, end } = await start()   b: 크롬, c: 보통 창(새 프로필). b.newContext()는 저장된 것이 없는 새 창
export async function start(...flags) {
  const chrome = spawn(chromium.executablePath(), ['--headless=new', '--no-sandbox', '--no-first-run', '--remote-debugging-port=0',
    '--user-data-dir=' + mkdtempSync('/tmp/chrome-'), ...flags]);
  const url = await new Promise(ok => { let all = ''; chrome.stderr.on('data', d => { all += d; const m = all.match(/ws:\S+/); if (m) ok(m[0]); }); });
  const b = await chromium.connectOverCDP(url);
  return { b, c: b.contexts()[0], end: async () => { await b.close(); chrome.kill(); } };
}
const wide = s => [...String(s)].reduce((n, c) => n + (c > '\u1100' ? 2 : 1), 0);
// say('이름', 20, '값')   숫자는 앞 칸의 너비예요
export const say = (...parts) => {
  let line = '';
  for (let i = 0; i < parts.length; i++) {
    const next = parts[i + 1], text = String(parts[i]);
    if (typeof next === 'number') { line += text + ' '.repeat(Math.max(1, next - wide(text))); i++; } else line += text;
  }
  console.log(line.trimEnd());
};

// 브라우저 실험이 함께 쓰는 도구예요. 이름으로 부르면 모두 이 컴퓨터(127.0.0.1)로 가요. 바깥 인터넷에는 나가지 않아요.
import { spawn, execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { readFileSync, mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import https from 'node:https';
import http from 'node:http';
import path from 'node:path';
const LAB = path.resolve(import.meta.dirname, '..');
const need = createRequire(import.meta.url);
function playwright() { for (const p of ['playwright', process.env.PLAYWRIGHT, '/opt/node22/lib/node_modules/playwright']) try { return need(p); } catch { } throw new Error('Playwright가 없어요. npm install playwright 뒤에 PLAYWRIGHT에 경로를 적어 주세요'); }

const wide = c => c >= 0x1100 && c !== 0x2192 && c !== 0x2190 && !(c >= 0x2010 && c <= 0x2BFF);
export const pad = (s, w) => { s = String(s); let n = 0; for (const c of s) n += wide(c.codePointAt(0)) ? 2 : 1; return s + ' '.repeat(Math.max(0, w - n)); };
export const row = (w, ...cells) => console.log(cells.map((c, i) => i < w.length ? pad(c, w[i]) : c).join('').trimEnd());

const closing = [];
export async function done(code = 0) { for (const f of closing.reverse()) try { await f(); } catch { } process.exit(code); }

let made;
/** 실행할 때마다 새로 만드는 시험용 인증서. 브라우저에는 이 시험에서만 믿으라고 해요. */
export function cert() {
  if (made) return made;
  const dir = mkdtempSync(path.join(tmpdir(), 'as-cert-')); closing.push(() => rmSync(dir, { recursive: true }));
  execFileSync('openssl', ['req', '-x509', '-newkey', 'ec', '-pkeyopt', 'ec_paramgen_curve:P-256', '-nodes', '-days', '1', '-subj', '/CN=as-lab', '-addext', 'subjectAltName=DNS:*.example.test,DNS:*.other.test', '-keyout', `${dir}/k`, '-out', `${dir}/c`], { stdio: 'ignore' });
  return made = { key: readFileSync(`${dir}/k`), cert: readFileSync(`${dir}/c`) };
}
/** 노드로 만든 작은 서버. plain이면 http예요. 포트를 돌려줘요. */
export async function serve(handler, plain = false) {
  const s = plain ? http.createServer(handler) : https.createServer(cert(), handler);
  await new Promise(r => s.listen(0, '127.0.0.1', r)); closing.push(() => { s.closeAllConnections(); s.close(); }); return s.address().port;
}
/** 자바 서버. 설정 클래스 이름과 이름=값을 적어요. */
export async function app(name, ...props) {
  const cp = path.join(LAB, 'java/target/classes') + ':' + readFileSync(path.join(LAB, 'java/target/run.path'), 'utf8').trim();
  const p = spawn('java', ['-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-cp', cp, 'kit.Serve', name, ...props], { stdio: ['pipe', 'pipe', 'inherit'] });
  p.stderr?.resume(); closing.push(() => { p.stdin.end(); p.kill(); });
  return await new Promise((ok, no) => { let all = ''; p.stdout.on('data', d => { all += d; const m = all.match(/READY (\d+)/); if (m) ok(+m[1]); }); p.on('exit', c => no(new Error(`서버가 꺼졌어요(${c}) ${all}`))); });
}
/** 진짜 Chromium. */
export async function chromium(...more) {
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/proxy/i.test(k)));   // 모두 이 컴퓨터로 가니 중계기 설정은 빼요
  const b = await playwright().chromium.launch({ env, args: ['--host-resolver-rules=MAP * 127.0.0.1', ...more] }); closing.push(() => b.close()); return b;
}
export const fresh = (b, o = {}) => b.newContext({ ignoreHTTPSErrors: true, ...o });

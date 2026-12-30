// 같은 API를 세 가지 주소로 불러, 걸린 시간(ms)과 로그인이 이어지는지 견줘요. blocked를 적으면 제3자 쿠키를 막은 크롬이에요
import { start, say } from '/lab/see.mjs';
const flags = process.argv[2] === 'blocked' ? ['--test-third-party-cookie-phaseout'] : [], median = a => a.sort((x, y) => x - y)[1];
say('방법', 22, '첫 조회', 9, '조회', 6, '첫 수정', 9, '다음 수정', 11, '로그인한 뒤', 0);
for (const [name, api, how = ''] of [['프록시', '/api'], ['서브도메인', 'https://api.example.com'], ['다른 사이트', 'https://www.example.net'], ['다른 사이트, 나눔', 'https://www.example.net', '?part']]) {
  const got = [];
  for (let i = 0; i < 3; i++) {
    const { c, end } = await start(...flags), p = await c.newPage(); await p.goto('https://www.example.com/'); await p.waitForTimeout(500);
    got.push(await p.evaluate(async ([api, how]) => {
      const call = async (method, path) => { const t = performance.now(), json = method !== 'GET';
        const r = await fetch(api + path, { method, credentials: 'include', headers: json ? { 'Content-Type': 'application/json' } : {}, body: json ? '{}' : undefined });
        const v = await r.json(); return [Math.round(performance.now() - t), v.name]; };
      const [first] = await call('GET', '/me'), [again] = await call('GET', '/me'); await call('POST', '/login' + how);
      const [, who] = await call('GET', '/me'), [put] = await call('PUT', '/cart'), [next] = await call('PUT', '/cart'); return [first, again, put, next, who];
    }, [api, how])); await end();
  }
  const m = i => median(got.map(g => g[i])); say(name, 22, m(0), 9, m(1), 6, m(2), 9, m(3), 11, got[0][4], 0);
}

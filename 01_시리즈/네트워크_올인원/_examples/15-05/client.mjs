// 접근 토큰이 끝났을 때 갱신을 한 번만 해요.  node client.mjs
let access = 'old', refreshing = null, count = 0;

const server = {                                  // 서버의 흉내: 새 토큰만 받아요
  me: async t => ({ status: t === 'new' ? 200 : 401 }),
  refresh: async () => { count++; await new Promise(r => setTimeout(r, 50)); return 'new'; },
};

async function call() {
  let res = await server.me(access);
  if (res.status !== 401) return res.status;
  refreshing ??= server.refresh().finally(() => { refreshing = null; });  // 이미 갱신 중이면 그것을 기다려요
  access = await refreshing;
  return (await server.me(access)).status;
}

const all = await Promise.all(Array.from({ length: 10 }, call));
console.log(`요청 10개: ${all.join(' ')}, 갱신 ${count}번`);

// 느린 까닭이 서로 다른 요청들을 보내고, 시간이 어느 칸에 쌓이는지 견줘요
import { open, head, W } from './tab.mjs';
const { p, read, row, ask, end } = await open(); head();
const one = async (name, ...urls) => { await ask(urls); const list = await read(); row(name, list.at(-1)); };
await p.goto(W + '/'); await read();
await one('빠른 API', '/api/bikes');
await one('느린 조회 wait=300', '/api/bikes?wait=300');
await one('큰 답 size=1000', '/api/bikes?size=1000');
await one('처음 가는 서버', 'https://www.example.net/api/bikes');
await p.goto(W + ':8443/'); await read();
await one('HTTP/1.1의 일곱째 요청', ...[1, 2, 3, 4, 5, 6, 7].map(i => `/api/bikes?wait=200&n=${i}`));
await end();

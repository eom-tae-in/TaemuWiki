// 개발자 도구의 느리게 하기(throttling)로 50ms를 넣어요. 진짜 먼 길과 견줘요
import { open, head, W } from './tab.mjs';
const { p, cdp, read, row, ask, end } = await open();
if (process.argv[2]) await cdp.send('Network.emulateNetworkConditions', { offline: false, latency: +process.argv[2], downloadThroughput: -1, uploadThroughput: -1 });
await p.goto(W + '/'); await read(); head();
await ask(['https://www.example.net/api/bikes']); row('처음 가는 서버', (await read())[0]);
await ask(['/api/bikes']); row('빠른 API', (await read())[0]); await end();

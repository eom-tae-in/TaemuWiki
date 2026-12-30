// 글 통로 하나짜리 소개서(SDP)를 그대로 봐요.  docker exec mina node /ex/19-07/sdp.mjs
import { start } from '/lab/see.mjs';
const { c, end } = await start(); const p = await c.newPage(); await p.goto('http://172.28.76.5:8080/');
console.log(await p.evaluate(async () => { const pc = new RTCPeerConnection(); pc.createDataChannel('chat'); await pc.setLocalDescription(); return pc.localDescription.sdp; }));
await end(); process.exit();

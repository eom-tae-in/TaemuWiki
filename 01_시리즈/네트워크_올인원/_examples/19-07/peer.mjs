// 화면 하나.  node peer.mjs call|answer 가운데주소 [stun|turn] [video] [초]
import { start, say } from '/lab/see.mjs';
const [role, mid, ...more] = process.argv.slice(2); const has = w => more.includes(w), secs = Number(more.find(w => /^\d+$/.test(w)) ?? 6);
const { c, end } = await start(); const t0 = Date.now(), who = role === 'call' ? 'mina' : '상대';
const p = await c.newPage(); await p.goto(`http://${mid}:8080/`);
await p.exposeFunction('note', (...x) => say(((Date.now() - t0) / 1000).toFixed(1) + '초', 8, who, 6, x.join(' ')));
await p.addScriptTag({ path: '/ex/19-07/call.js' });
await p.evaluate(({ role, mid, stun, turn, video }) => new Promise(ok => {
  const login = { username: 'lab', credential: 'only-for-lab' }, me = Math.random().toString(36).slice(2);
  const iceServers = turn ? [{ urls: `turn:${mid}:3478`, ...login }] : stun ? [{ urls: `stun:${mid}:3478` }] : [];
  const ws = new WebSocket(`ws://${mid}:8080/chat`);
  const sent = {}; let bytes = 0;                          // 시그널링으로 무엇을 몇 번 보냈나
  const signal = { send: t => { const k = Object.keys(JSON.parse(t))[0]; sent[k] = (sent[k] ?? 0) + 1; bytes += t.length; if (k === 'candidate') { const x = JSON.parse(t).candidate.candidate.split(' '); if (x[2] === 'udp') note('주소', x[7], x[4].replace(/^[\w-]{30,}/, '…'), x[5]); } else note(k, t.length + '글자'); ws.send(me + t); } };
  ws.onmessage = e => { if (!e.data.startsWith(me)) signal.onmessage?.({ data: e.data.slice(e.data.indexOf('{')) }); };
  ws.onclose = () => note('시그널링이 끊김');
  ws.onopen = () => {
    const began = performance.now(); let got = 0;
    pc = call(signal, { caller: role === 'call', iceServers, onlyRelay: turn, video,
      onState: async s => {
        note(s); if (s !== 'connected') return;
        await new Promise(r => setTimeout(r, 1000)); const all = [...(await pc.getStats()).values()];
        const pair = all.find(x => x.type === 'candidate-pair' && x.nominated && x.state === 'succeeded');
        const kind = id => all.find(x => x.id === id)?.candidateType;
        note(`고른 길 ${kind(pair.localCandidateId)} → ${kind(pair.remoteCandidateId)}, 시그널링`, JSON.stringify(sent), bytes + '글자');
      },
      onLine: line => { note('통로가 열림,', Math.round(performance.now() - began) + 'ms'); if (role === 'call') { let n = 0; setInterval(() => line.send('안녕 ' + ++n), 1000); } },
      onText: t => { got++; note('받음:', t); } });
    ok();
  };
}), { role, mid, stun: has('stun'), turn: has('turn'), video: has('video') });
await new Promise(r => setTimeout(r, secs * 1000));
if (has('video')) say(who, 6, await p.evaluate(async () => { const x = [...(await pc.getStats()).values()]; const o = x.find(s => s.type === 'outbound-rtp'), t = x.find(s => s.type === 'transport'); return `보낸 화면 ${o?.framesSent}장 ${o?.bytesSent}바이트, 모두 ${t?.bytesSent}바이트, ${t?.dtlsState} ${t?.srtpCipher ?? ''}`; }));
await end(); process.exit();

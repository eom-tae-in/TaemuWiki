// 두 브라우저를 잇는 최소한의 코드. signal은 글을 상대에게 전해 주기만 하면 무엇이든 돼요
function call(signal, { caller, iceServers = [], onlyRelay = false, video = false, onState = () => {}, onText = () => {}, onLine = () => {} }) {
  const pc = new RTCPeerConnection({ iceServers, iceTransportPolicy: onlyRelay ? 'relay' : 'all' });
  const send = part => signal.send(JSON.stringify(part));
  pc.onicecandidate = e => { if (e.candidate) send({ candidate: e.candidate }); };       // 찾는 대로 하나씩 알려요
  pc.onconnectionstatechange = () => onState(pc.connectionState);
  const open = line => { line.onopen = () => onLine(line); line.onmessage = e => onText(e.data, line); };
  pc.ondatachannel = e => open(e.channel);

  const early = [];                                                                     // 소개서보다 먼저 온 주소는 잠시 모아 둬요
  const take = async description => { await pc.setRemoteDescription(description); for (const c of early.splice(0)) await pc.addIceCandidate(c); };
  signal.onmessage = async e => {
    const { offer, answer, candidate } = JSON.parse(e.data);
    if (offer && !caller) { await take(offer); await pc.setLocalDescription(); send({ answer: pc.localDescription }); }
    if (answer && caller) await take(answer);
    if (candidate) pc.remoteDescription ? await pc.addIceCandidate(candidate).catch(() => {}) : early.push(candidate);
  };
  if (video) { const c = document.createElement('canvas'); c.width = 640; c.height = 360; const g = c.getContext('2d'); setInterval(() => { g.fillStyle = `hsl(${Date.now() / 10 % 360} 80% 60%)`; g.fillRect(0, 0, 640, 360); g.fillStyle = '#000'; g.font = '80px serif'; g.fillText(Date.now(), 20, 200); }, 33); for (const t of c.captureStream(30).getTracks()) pc.addTrack(t); }
  if (caller) { open(pc.createDataChannel('chat')); pc.setLocalDescription().then(() => send({ offer: pc.localDescription })); }
  return pc;
}

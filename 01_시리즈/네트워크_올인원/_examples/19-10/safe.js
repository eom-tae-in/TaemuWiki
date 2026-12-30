/** 잃지도 겹치지도 않는 채팅.  const chat = safe(url, m => 화면에 그리기) ; chat.say('글') */
function safe(url, show, { ids = true, fill = true } = {}) {
  let ws, last = 0;                               // 화면에 그린 마지막 번호
  const waiting = new Map();                      // 저장됐다는 답을 못 받은 내 글
  const send = what => ws.readyState === WebSocket.OPEN && ws.send(JSON.stringify(what));

  function open() {
    ws = new WebSocket(fill ? `${url}?after=${last}` : url);
    ws.onopen = () => { for (const [id, text] of waiting) send({ id, text }); };
    ws.onmessage = e => {
      const m = JSON.parse(e.data);
      if (m.ok) { waiting.delete(m.ok); return; }              // 저장됐어요
      if (fill && m.no <= last) return;                        // 이미 그린 글
      if (fill && m.no > last + 1) { send({ after: last }); return; }   // 빈 곳이 있어요
      last = m.no; show(m);
    };
    ws.onclose = () => setTimeout(open, 300 + Math.random() * 300);
  }
  open();
  return {
    say(text) {
      const id = ids ? crypto.randomUUID() : undefined;
      if (id) waiting.set(id, text);
      send({ id, text });
    },
    left: () => waiting.size,
  };
}

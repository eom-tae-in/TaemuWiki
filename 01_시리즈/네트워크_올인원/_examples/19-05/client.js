// 시간을 섞어 다시 붙는 WebSocket 손님
function keep(url, { onText = () => {}, onState = () => {}, first = 1000, most = 30_000, steady = 10_000 } = {}) {
  let tries = 0, ws, wait, calm;
  function open() {
    ws = new WebSocket(url);
    ws.onopen = () => {
      onState('붙음');
      calm = setTimeout(() => { tries = 0; }, steady);        // 한동안 멀쩡해야 처음으로 되돌려요
    };
    ws.onmessage = e => onText(e.data);
    ws.onclose = e => {
      clearTimeout(calm);
      if (e.code === 4001) return onState('로그아웃이라 그만둠');   // 다시 와도 소용없는 까닭
      const limit = Math.min(most, first * 2 ** tries++);
      const rest = Math.random() * limit;
      onState(`${e.code}, ${limit / 1000}초 안에서 ${(rest / 1000).toFixed(1)}초 쉼`);
      wait = setTimeout(open, rest);
    };
  }
  addEventListener('online', () => { if (ws.readyState === 3) { clearTimeout(wait); wait = setTimeout(open, Math.random() * first); } });
  open();
}

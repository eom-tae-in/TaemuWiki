// 소리가 끊기면 기다리지 않고 새로 여는 WebSocket 손님
function chat(url, onText, { quiet = 45_000, onState = () => {} } = {}) {
  let ws, timer;
  function open() {
    const mine = ws = new WebSocket(url);
    const alive = () => {                            // 무엇이든 들리면 시계를 되감아요
      clearTimeout(timer); timer = setTimeout(() => again('조용함'), quiet);
    };
    const again = why => {                           // onclose를 기다리지 않고 버려요
      if (mine !== ws) return;
      clearTimeout(timer); ws = null; mine.close(); onState(why);
      setTimeout(open, 1000 + Math.random() * 2000);
    };
    alive();                                         // 여는 데 걸리는 시간도 함께 재요
    mine.onopen = () => { alive(); onState('붙음'); };
    mine.onmessage = e => { alive(); if (e.data !== 'beat') onText(e.data); };
    mine.onclose = e => again('닫힘 ' + e.code);
  }
  open();
}

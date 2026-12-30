// 502를 만나도 다시 여는 SSE 손님. EventSource는 200이 아닌 답을 받으면 영영 멈춰요
function listen(onNews, onState = () => {}) {
  let last = 0, tries = 0;                       // 마지막으로 받은 번호, 잇달아 실패한 수
  (function open() {
    const es = new EventSource('/stream?last=' + last);
    es.onopen = () => { tries = 0; onState('붙음'); };
    es.addEventListener('order', e => { last = e.lastEventId; onNews(e); });
    es.onerror = () => {
      if (es.readyState !== EventSource.CLOSED) return;   // 브라우저가 알아서 다시 붙어요
      const wait = Math.min(30_000, 1000 * 2 ** tries++) * (0.5 + Math.random() / 2);
      onState('포기해서 새로 열게요');
      setTimeout(open, wait);
    };
  })();
}

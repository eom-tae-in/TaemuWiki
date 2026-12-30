// 7번 방에 들어가는 화면. stompjs가 재연결과 심장 박동을 맡아요
function room(token, onSaid) {
  let again = false;
  const client = new StompJs.Client({
    brokerURL: 'ws://localhost:8080/ws',                    // 바꿀 값
    connectHeaders: { Authorization: 'Bearer ' + token },
    reconnectDelay: 1000, maxReconnectDelay: 30_000,
    reconnectTimeMode: StompJs.ReconnectionTimeMode.EXPONENTIAL,
    // stompjs 7.5.0은 시간을 섞지 않아요. 다시 붙을 때만 3초 안에서 섞어요
    beforeConnect: () => new Promise(go => setTimeout(go, again ? Math.random() * 3000 : 0)),
  });
  client.onConnect = () => {                              // 다시 붙을 때마다 다시 구독해요
    again = true; client.subscribe('/topic/rooms/7', m => onSaid(JSON.parse(m.body)));
  };
  client.onStompError = f => { onSaid({ error: f.headers.message }); client.deactivate(); };
  client.activate();
  return text => client.publish({ destination: '/app/rooms/7', body: text });
}

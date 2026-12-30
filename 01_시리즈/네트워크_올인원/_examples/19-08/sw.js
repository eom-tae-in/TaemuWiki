// 화면이 닫혀 있어도 푸시가 오면 브라우저가 이 파일을 깨워요
self.addEventListener('push', e => {
  const news = e.data.json();
  e.waitUntil((async () => {
    await self.registration.showNotification(news.title, { body: news.body, tag: news.tag });   // tag가 같으면 앞의 알림을 바꿔요
    const shown = await self.registration.getNotifications();
    await fetch('/shown', { method: 'POST', body: `"${news.title}", 떠 있는 알림 ${shown.length}개` });
  })());
});
self.addEventListener('notificationclick', e => { e.notification.close(); e.waitUntil(clients.openWindow('/orders/123')); });

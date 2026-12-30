// 서비스 워커를 걷어 내는 판. /sw.js 자리에 이것을 배포해요
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(caches.keys()
  .then(all => Promise.all(all.map(n => caches.delete(n))))
  .then(() => self.registration.unregister())));

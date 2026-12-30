const NAME = 'shop-v{{v}}', FILES = ['/', '/offline'];

self.addEventListener('install', e => {           // 새 판을 받은 때: 파일을 미리 담아요
  e.waitUntil(caches.open(NAME).then(c => c.addAll(FILES)));
  {{hurry}}
});
self.addEventListener('activate', e =>            // 옛 판이 물러난 때: 옛 캐시를 지워요
  e.waitUntil(caches.keys().then(all =>
    Promise.all(all.filter(n => n !== NAME).map(n => caches.delete(n))))));

self.addEventListener('fetch', e => {             // 이 사이트의 요청이 모두 여기를 지나가요
  if (e.request.mode !== 'navigate') return;      // 화면이 아니면 그냥 보내요
  e.respondWith(caches.match(e.request)
    .then(hit => hit ?? fetch(e.request))
    .catch(() => caches.match('/offline')));
});

// 300ms를 넘긴 API만 골라, 어디에서 시간이 갔는지 우리 서버로 보내요
new PerformanceObserver(list => {
  for (const r of list.getEntries()) {
    if (!r.name.includes('/api/') || r.duration < 300) continue;
    navigator.sendBeacon('/rum', JSON.stringify({
      path: new URL(r.name).pathname,
      server: Math.round(r.responseStart - r.requestStart),
      db: r.serverTiming[0]?.duration,
      all: Math.round(r.duration) }));
  }
}).observe({ type: 'resource', buffered: true });

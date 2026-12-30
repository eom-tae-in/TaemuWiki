// 브라우저에서도 그대로 도는 Long Polling 손님.  node watch.mjs http://localhost:8080
const site = process.argv[2], sleep = ms => new Promise(r => setTimeout(r, ms));
let last = 0;                                   // 마지막으로 받은 번호
while (true) {
  try {
    const r = await fetch(`${site}/news/wait?after=${last}`,
      { signal: AbortSignal.timeout(35_000) });   // 앱의 25초보다 길게
    if (r.status === 204) continue;             // 소식 없음, 곧바로 다시
    if (!r.ok) throw new Error(r.status);
    const news = await r.json();
    last = news.no;
    console.log(news.no, news.text);
  } catch (e) {
    console.log("다시 물을게요:", e.message);
    await sleep(1000 + Math.random() * 2000);   // 한꺼번에 몰리지 않게
  }
}

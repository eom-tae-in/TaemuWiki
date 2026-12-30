// 엣지에서 도는 코드. 손님 옆에서 거를 것만 거르고, 나머지는 원본에 넘겨요
let banned = { at: 0, ids: [] };                             // 이 엣지만의 기억이에요. 다른 엣지와 나누지 않아요

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (path === "/page") return page(env);
    if (path === "/together") return together(env);
    if (path === "/fresh") { banned.at = 0; return new Response("비웠어요\n"); }

    const token = request.headers.get("Authorization");
    const who = await open(token, env.PUBLIC_KEY);
    if (!who) return new Response("토큰이 없거나 틀려요\n", { status: 401 });

    if (Date.now() - banned.at > env.TTL * 1000) {           // 막힌 사람의 목록은 TTL초마다 한 번만 물어요
      const r = await env.ORIGIN.fetch("http://origin/banned");
      banned = { at: Date.now(), ids: await r.json() };
    }
    if (banned.ids.includes(who.sub)) return new Response("막힌 사람이에요\n", { status: 403 });

    const to = new Request(request); to.headers.set("X-User", who.sub);
    return env.ORIGIN.fetch(to);
  },
};

// 서명만 봐요. 공개 키라서 엣지에서 새어도 새 토큰은 못 만들어요
async function open(header, key) {
  const part = (header || "").replace("Bearer ", "").split(".");
  if (part.length !== 3) return null;
  const bytes = (s) => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/")), (c) => c.charCodeAt(0));
  const k = await crypto.subtle.importKey("raw", bytes(key), { name: "Ed25519" }, false, ["verify"]);
  const ok = await crypto.subtle.verify("Ed25519", k, bytes(part[2]), new TextEncoder().encode(part[0] + "." + part[1]));
  const who = ok && JSON.parse(new TextDecoder().decode(bytes(part[1])));
  return who && who.exp > Date.now() / 1000 ? who : null;
}

// 잘못 옮긴 예: 화면 하나를 만들려고 멀리 있는 DB에 차례로 세 번 물어요
async function page(env) {
  const get = async (q) => (await env.ORIGIN.fetch("http://origin/db/" + q)).text();
  const user = await get("user"), station = await get("station"), bikes = await get("bikes");
  return new Response(user + station + bikes);
}

// 덜 나쁜 예: 서로 기다릴 필요가 없으면 한꺼번에 물어요
async function together(env) {
  const get = async (q) => (await env.ORIGIN.fetch("http://origin/db/" + q)).text();
  return new Response((await Promise.all(["user", "station", "bikes"].map(get))).join(""));
}

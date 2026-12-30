"""준비한 요청을 WAF 너머의 앱에 보내고, 통과(200)와 막힘(403)을 세요.  ask.py [보기]"""
import http.client, sys, urllib.parse as u

GOOD = [("bikes", "/bikes/123", None), ("검색", "/search?" + u.urlencode({"q": "전기 자전거"}), None), ("아일랜드 이름", "/search?" + u.urlencode({"q": "O'Brien"}), None),
        ("1+1 행사", "/search?" + u.urlencode({"q": "1+1 행사"}), None), ("24인치", "/search?" + u.urlencode({"q": '24" 바퀴'}), None),
        ("로그인 뒤 돌아갈 곳", "/login?" + u.urlencode({"next": "https://api.example.com/bikes/123"}), None),
        ("주문", "/orders", {"bike": "123", "address": "서울시 마포구 월드컵로 1, 101동 1001호", "phone": "010-0000-0000"}),
        ("후기", "/reviews", {"text": "정말 좋아요! <3 <3 (배송도 빨라요)"}), ("영어 후기", "/reviews", {"text": "Didn't like the seat; swapped it -- works great now."}),
        ("개발자의 질문", "/questions", {"text": "SELECT * FROM bikes WHERE id = 1 을 실행하면 오류가 나요"})]
BAD = [("SQL을 끼운 검색", "/search?" + u.urlencode({"q": "1' OR '1'='1"}), None), ("스크립트를 끼운 검색", "/search?" + u.urlencode({"q": "<script>alert(1)</script>"}), None),
       ("위쪽 폴더", "/files?" + u.urlencode({"name": "../../etc/passwd"}), None), ("명령을 끼운 이름", "/files?" + u.urlencode({"name": "a.txt; cat /etc/passwd"}), None)]
LOGIC = [("남의 주문 보기", "/orders/8", None), ("가격을 0원으로", "/orders", {"bike": "123", "price": "0"})]


def send(path, form):
    c = http.client.HTTPConnection("api.example.com", 443, timeout=3); h = {"User-Agent": "Mozilla/5.0", "Accept": "text/html", "Cookie": "sid=jun-7f3a"}
    if form: h["Content-Type"] = "application/x-www-form-urlencoded"
    c.request("POST" if form else "GET", path, u.urlencode(form) if form else None, h); return c.getresponse().status


for title, group in (("보통 손님", GOOD), ("이상한 글자", BAD), ("규칙을 어기는 요청", LOGIC)):
    got = [(n, send(p, f)) for n, p, f in group]; stopped = [n for n, s in got if s == 403]; odd = [s for _, s in got if s not in (200, 403)]
    print(f"{title}: 막힘 {len(stopped)}/{len(got)}  {', '.join(stopped)}{'  다른 답 ' + str(odd) if odd else ''}")

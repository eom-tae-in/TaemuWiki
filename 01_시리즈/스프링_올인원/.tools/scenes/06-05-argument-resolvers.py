from anim import Scene

S = Scene(
    "컨트롤러의 파라미터마다 맡을 리졸버가 손드는 과정",
    "order(@LoginMember Member member, @RequestBody OrderRequest request)를 부르기 전에, 파라미터마다 리졸버 줄의 맨 앞부터 처리할 수 있는지 묻는다. "
    "member는 26번 LoginMember 리졸버가, request는 8번 RequestBody 리졸버가 맡는다. 반환값은 12번 핸들러가 JSON으로 쓴다.",
    [(2.6, "① 어댑터가 리졸버들과 반환값 핸들러들을 한 줄로 데려와요"),
     (3.6, "② member는 누가? 1번부터 물어요. 25번까지 아니요, 26번이 저요!"),
     (2.8, "③ 26번이 로그인한 회원을 꺼내 와요. 다음부턴 바로 26번에게 가요"),
     (3.6, "④ request는 8번이 @RequestBody를 보고 손들어요. 이제 메서드를 불러요"),
     (3.2, "⑤ 반환값은 12번 핸들러가 맡아 JSON으로 써요"),
     (2.8, "⑥ 진행표에 체크가 있으니 화면(View)은 찾지 않아요")],
    h=470, head="이 파라미터는 제가 맡을게요")

S.text(84, 104, "order(", 15, mono=True, bold=True)
P1, P2 = "@LoginMember Member member", "@RequestBody OrderRequest request"
S.box(122, 78, 280, 42, P1, None, "ink", size=13, mono=True)
S.box(122, 78, 280, 42, P1, None, "warn", on=(2, 3), size=13, mono=True)
S.box(414, 78, 330, 42, P2, None, "ink", size=13, mono=True)
S.box(414, 78, 330, 42, P2, None, "warn", on=(4, 4), size=13, mono=True)
S.text(758, 104, ")", 15, mono=True, bold=True)

S.panel(24, 144, 752, 104, "리졸버 줄 (supportsParameter?)")
R = [(44, "1", "@RequestParam"), (182, "8", "@RequestBody"), (320, "…", "그 밖"), (458, "25", "…"), (596, "26", "LoginMember")]
for x, n, name in R:
    S.box(x, 176, 126, 58, name, n + "번" if n != "…" else None, "aux", size=13)
S.box(596, 176, 160, 58, "✋ LoginMember", "26번", "ok", on=(2, 3), size=13)
S.box(182, 176, 126, 58, "✋ @RequestBody", "8번", "ok", on=(4, 4), size=13)
S.dot([(107, 170), (245, 170), (383, 170), (521, 170), (676, 170)], 2, "flow", "member 맡을 사람?", start=0.05, end=0.8)
S.dot([(107, 170), (245, 170)], 4, "flow", "request?", start=0.02, end=0.35)

S.panel(24, 262, 430, 138, "부르기 직전의 인자 배열")
S.box(44, 296, 188, 80, "비어 있음", None, "aux", on=(1, 2), size=14, dash=True)
S.box(44, 296, 188, 80, "Member(민지)", "26번이 넣음 · 기억해 둠", "ok", on=(3, 6), size=14)
S.box(246, 296, 188, 80, "비어 있음", None, "aux", on=(1, 3), size=14, dash=True)
S.box(246, 296, 188, 80, "OrderRequest", "8번이 JSON을 읽어 넣음", "ok", on=(4, 6), size=14)
S.dot([(676, 234), (138, 330)], 3, "ok", "민지", start=0.05, end=0.6)
S.dot([(245, 234), (340, 330)], 4, "ok", "라떼 2잔", start=0.4, end=0.7)

S.panel(472, 262, 304, 138, "반환값 핸들러")
S.box(490, 296, 126, 80, "@ResponseBody", "12번", "aux", size=13)
S.box(490, 296, 126, 80, "✋ @ResponseBody", "12번 · JSON 쓰기", "ok", on=(5, 6), size=12)
S.box(630, 296, 130, 80, "진행표", "requestHandled\n[   ]", "aux", on=(1, 4), size=13)
S.box(630, 296, 130, 80, "진행표", "requestHandled\n[ ✓ ]", "ok", on=(5, 6), size=13)
S.dot([(340, 376), (553, 376)], 5, "flow", "OrderView", start=0.02, end=0.4)
S.dot([(553, 376), (695, 376)], 5, "ok", "✓", start=0.5, end=0.8)

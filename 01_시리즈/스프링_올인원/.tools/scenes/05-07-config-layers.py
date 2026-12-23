from anim import Scene

L = [("jar 안 application.yml", "10"), ("jar 안 application-prod.yml", "15"), ("jar 밖 config/application.yml", "20"), ("jar 밖 config/application-prod.yml", "25"),
     ("환경 변수 CAFE_VIP_RATE", "30"), ("시스템 속성 -Dcafe.vip-rate", "35"), ("SPRING_APPLICATION_JSON", "40"), ("명령줄 --cafe.vip-rate", "45")]
S = Scene(
    "같은 설정 키에 층이 쌓이며 아래 값이 가려지는 과정",
    "cafe.vip-rate라는 키를 여덟 곳에 적었다. jar 안 기본 파일이 맨 아래이고 프로파일 파일, jar 밖 파일, 환경 변수, 시스템 속성, JSON, 명령줄 순서로 위에 쌓인다. "
    "조회할 때는 맨 위에서부터 내려오며 처음 찾은 값 45를 쓴다. 아래층은 지워지지 않고 가려져 있을 뿐이다.",
    [(2.4, "① 맨 아래: jar 안의 기본 파일. 지금 값은 10"),
     (2.2, "② prod 프로파일 파일이 올라와 10을 가려요"),
     (2.6, "③ jar 밖 파일은 프로파일이 없어도 jar 안 파일보다 위예요"),
     (2.2, "④ jar 밖 프로파일 파일. 설정 파일 중에서는 꼭대기예요"),
     (2.0, "⑤ 환경 변수는 어떤 파일보다 위예요"),
     (2.0, "⑥ 시스템 속성"),
     (2.0, "⑦ SPRING_APPLICATION_JSON"),
     (2.0, "⑧ 명령줄이 맨 위예요"),
     (3.6, "⑨ 조회: 위에서부터 내려오다 처음 만난 45를 써요")],
    h=500, head="나중에 쌓인 층이 이겨요")

S.panel(24, 66, 500, 366, "설정 층 (위가 이겨요)")
for i, (name, v) in enumerate(L):
    y = 390 - i * 41
    n = i + 1
    S.box(44, y, 370, 35, name, None, "flow", on=(n, n), size=13)
    S.box(424, y, 80, 35, v, None, "ok", on=(n, n), size=16)
    if n < 8:
        S.box(44, y, 370, 35, name, None, "aux", on=(n + 1, 9), size=13, bold=False)
        S.box(424, y, 80, 35, v, None, "aux", on=(n + 1, 9), size=16, bold=False)
    else:
        S.box(44, y, 370, 35, name, None, "ok", on=(9, 9), size=13)
        S.box(424, y, 80, 35, v, None, "ok", on=(9, 9), size=16)
S.panel(550, 66, 226, 366, "지금 물어보면?")
S.text(663, 130, "cafe.vip-rate", 16, mono=True, bold=True)
for i, (_, v) in enumerate(L):
    S.text(663, 220, v, 58, "flow" if i < 7 else "ok", bold=True, on=(i + 1, i + 1 if i < 7 else 9))
S.text(663, 290, "맨 위에서 찾았으니\n더 내려가지 않아요", 14, on=(9, 9))
S.text(663, 350, "아래 일곱 층은\n지워지지 않았어요", 13, "aux", on=(9, 9))
S.dot([(610, 260), (560, 121), (464, 121)], 9, "flow", "45?", start=0.05, end=0.45)

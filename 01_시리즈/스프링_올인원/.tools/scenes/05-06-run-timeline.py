from anim import Scene

S = Scene(
    "SpringApplication.run()이 문을 열기까지의 타임라인",
    "생성자가 웹 타입을 정하고, run()이 Starting 이벤트, 환경 준비, 배너, 컨텍스트 생성과 준비, refresh, Started, Runner, Ready 순서로 진행한다. "
    "포트는 refresh 끝에서 열리고, 손님을 받아도 된다는 신호는 Runner가 끝난 뒤 Ready에서 나온다.",
    [(2.6, "① 생성자: 웹 앱인지 추론하고 초기화자와 리스너를 모아요"),
     (2.4, "② 시계를 켜고 ApplicationStartingEvent를 보내요"),
     (3.0, "③ 환경 준비: 이 이벤트를 들은 리스너가 application.yml을 읽어요"),
     (1.8, "④ 배너를 찍어요"),
     (2.4, "⑤ 웹 타입에 맞는 컨텍스트를 만들어요. 아직 비어 있어요"),
     (2.6, "⑥ 컨텍스트 준비: 메인 클래스의 설계도를 등록해요"),
     (3.6, "⑦ refresh(): 빈을 모두 만들고, 맨 끝에 포트를 열어요"),
     (2.6, "⑧ Started 로그. 살아 있어요(Liveness)"),
     (2.6, "⑨ ApplicationRunner를 메인 스레드에서 차례로 실행해요"),
     (2.8, "⑩ Ready! 이제 손님을 받아도 돼요(Readiness)")],
    h=470, head="run() 한 줄이 하는 일")

X = [24 + i * 75.5 for i in range(10)]
N = ["생성자", "Starting", "환경", "배너", "생성", "준비", "refresh", "Started", "Runner", "Ready"]
S.line(40, 176, 762, 176, "aux", width=3)
for i, (x, n) in enumerate(zip(X, N)):
    S.box(x, 154, 70, 44, n, None, "aux", size=12)
    S.box(x, 154, 70, 44, n, None, "flow", on=(i + 1, i + 1), size=12)
    if i < 9:
        S.box(x, 154, 70, 44, n, None, "ok", on=(i + 2, 10), size=12)
S.text(28, 98, "이벤트", 13, "aux", "start", bold=True)
EV = {2: "Starting", 3: "EnvironmentPrepared", 6: "ContextInitialized · Prepared", 7: "WebServerInitialized · ContextRefreshed", 8: "Started", 10: "Ready"}
for i, e in EV.items():
    w = sum(7.6 for c in e) + 24
    x = min(max(X[i - 1] + 35 - w / 2, 24), 776 - w)
    S.box(round(x), 110, round(w), 28, e, None, "warn", on=(i, i), size=12, mono=True)

S.panel(24, 222, 490, 180, "그 순간 안에서는")
S.text(44, 278, "웹 타입: SERVLET\n초기화자와 리스너 명부 읽기", 15, on=(1, 1), anchor="start")
S.text(44, 278, "부트스트랩 컨텍스트 준비\n이벤트 발행자 준비", 15, on=(2, 2), anchor="start")
S.text(44, 278, "명령줄 인자 → application.yml → 로깅 초기화\nspring.main.* 묶기", 15, on=(3, 3), anchor="start")
S.text(44, 292, ":: Spring Boot ::", 20, "ok", on=(4, 4), anchor="start", mono=True, bold=True)
S.text(44, 278, "SERVLET이면 웹 서버를 품을 수 있는 컨텍스트\nNONE이면 보통 컨텍스트", 15, on=(5, 5), anchor="start")
S.text(44, 278, "초기화자 실행 → 부트스트랩 닫기\n→ 메인 클래스 등록", 15, on=(6, 6), anchor="start")
S.box(44, 256, 200, 54, "자동 구성 · 빈 만들기", "후보 평가, 의존성 주입", "flow", on=(7, 7), size=14)
S.box(264, 256, 230, 54, "싱글톤 모두 생성", None, "flow", on=(7, 7), size=14)
S.bar(44, 334, 450, 26, "flow", "refresh() 12단계", on=(7, 7), grow=7)
S.text(44, 286, "Started CafeApplication in 1.9 seconds", 15, on=(8, 8), anchor="start", mono=True)
S.text(44, 278, "@Order가 작은 것부터\n여기서 오래 걸리면 Ready도 늦어져요", 15, on=(9, 9), anchor="start")
S.text(44, 286, "컨텍스트를 돌려주고 run()이 끝나요", 15, on=(10, 10), anchor="start")

S.panel(534, 222, 242, 180, "바깥에서 보면")
S.box(554, 256, 202, 40, "포트 8080 닫힘", None, "aux", on=(1, 6), size=14)
S.box(554, 256, 202, 40, "포트 8080 여는 중", None, "warn", on=(7, 7), size=14)
S.box(554, 256, 202, 40, "포트 8080 열림", None, "ok", on=(8, 10), size=14)
S.box(554, 304, 202, 40, "살아 있음? 아직", None, "aux", on=(1, 7), size=14)
S.box(554, 304, 202, 40, "살아 있음", None, "ok", on=(8, 10), size=14)
S.box(554, 352, 202, 40, "손님 받기? 아직", None, "aux", on=(1, 9), size=14)
S.box(554, 352, 202, 40, "손님 받기 시작!", None, "ok", on=(10, 10), size=14)

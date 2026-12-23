from anim import Scene

S = Scene(
    "컨텍스트 캐시: 테스트 클래스들이 컨텍스트를 재사용하다가 설정이 다른 클래스에서 하나 더 뜨는 장면",
    "OrderTest가 컨텍스트 1번을 새로 띄우고 캐시에 넣는다. 설정이 같은 MenuTest는 1번을 바로 쓴다. "
    "@MockitoBean이 있는 PayTest는 열쇠가 달라 1번을 멈추고 2번을 새로 띄운다. "
    "다시 기본 설정인 StockTest는 멈춰 둔 1번을 깨워 쓰고, 모든 테스트가 끝나면 둘 다 닫힌다.",
    [(2.6, "① OrderTest: 캐시가 비어 있어요. 컨텍스트를 새로 띄워 넣어 둬요 (느림)"),
     (2.2, "② MenuTest: 설정이 똑같아요. 1번을 그대로 써요 (바로)"),
     (2.8, "③ PayTest: @MockitoBean이 있어 열쇠가 달라요. 1번은 멈추고 2번을 새로 띄워요"),
     (2.4, "④ StockTest: 다시 기본 설정. 잠자던 1번을 깨워서 써요"),
     (2.4, "⑤ 끝나면 모두 닫아요. 클래스는 4개, 띄운 횟수는 2번")],
    h=470, head="테스트 클래스 4개, 컨텍스트는 몇 번 뜰까?")

rows = [("OrderTest", "설정: 기본", "flow", 1), ("MenuTest", "설정: 기본", "flow", 2),
        ("PayTest", "설정: 기본 + 목 결제", "warn", 3), ("StockTest", "설정: 기본", "flow", 4)]
for i, (n, sub, c, step) in enumerate(rows):
    y = 84 + i * 78
    S.box(30, y, 200, 60, n, sub, "aux", dash=True)
    S.box(30, y, 200, 60, n, sub, c, on=(step, step))

S.panel(440, 74, 330, 318, "컨텍스트 캐시")
S.box(470, 116, 270, 100, "", color="ok", on=(1, 2))
S.box(470, 116, 270, 100, "", color="aux", on=(3, 3), dash=True)
S.box(470, 116, 270, 100, "", color="ok", on=(4, 4))
S.box(470, 116, 270, 100, "", color="aux", on=(5, 5), dash=True)
S.text(605, 142, "컨텍스트 #1", 16, "ink", bold=True, on=(1, 5))
S.text(605, 168, "열쇠: 기본", 13, "ink", on=(1, 5))
S.text(605, 194, "실행 중", 13, "ok", bold=True, on=(1, 2))
S.text(605, 194, "일시정지 (스케줄러·리스너 멈춤)", 13, "aux", on=(3, 3))
S.text(605, 194, "다시 실행 중", 13, "ok", bold=True, on=(4, 4))
S.text(605, 194, "닫힘", 13, "aux", on=(5, 5))
S.box(470, 256, 270, 100, "", color="warn", on=(3, 3))
S.box(470, 256, 270, 100, "", color="aux", on=(4, 5), dash=True)
S.text(605, 282, "컨텍스트 #2", 16, "ink", bold=True, on=(3, 5))
S.text(605, 308, "열쇠: 기본 + 목 결제", 13, "ink", on=(3, 5))
S.text(605, 334, "실행 중", 13, "warn", bold=True, on=(3, 3))
S.text(605, 334, "일시정지", 13, "aux", on=(4, 4))
S.text(605, 334, "닫힘", 13, "aux", on=(5, 5))

S.dot([(232, 114), (468, 160)], 1, "bad", "새로 띄움", start=0.1, end=0.8)
S.dot([(232, 192), (468, 170)], 2, "ok", "재사용", start=0.1, end=0.45)
S.dot([(232, 270), (468, 306)], 3, "bad", "새로 띄움", start=0.1, end=0.8)
S.dot([(232, 348), (468, 180)], 4, "ok", "재사용", start=0.1, end=0.45)
S.text(320, 398, "새로 띄운 횟수", 14, "aux", on=(1, 5))
S.text(395, 399, "1", 20, "bad", bold=True, on=(1, 2))
S.text(395, 399, "2", 20, "bad", bold=True, on=(3, 5))

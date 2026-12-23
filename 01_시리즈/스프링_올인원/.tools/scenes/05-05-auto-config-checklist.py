from anim import Scene

S = Scene(
    "자동 구성 후보가 체크리스트를 통과해 컨테이너에 들어가는 과정",
    "사용자가 만든 설계도가 먼저 등록된다. 그다음 모든 jar의 imports 파일에서 자동 구성 후보를 모으고, 제외 목록과 빠른 필터로 덜어 낸 뒤 순서를 정한다. "
    "마지막으로 후보마다 조건을 물어 모두 통과한 것만 설계도로 등록되고, 하나라도 실패하면 리포트의 Negative에 적힌다.",
    [(3.2, "① 내가 만든 설계도가 먼저 들어가요. 이번엔 DataSource를 직접 만들었어요"),
     (3.2, "② 모든 jar의 imports 파일에서 후보를 모아요. 이 앱은 25개예요"),
     (2.8, "③ exclude로 빼 달라고 한 후보를 지워요"),
     (3.2, "④ 필요한 클래스가 없는 후보는 읽어 보지도 않고 빼요"),
     (3.0, "⑤ 이름순, @AutoConfigureOrder, before/after로 줄을 세워요"),
     (4.6, "⑥ 하나씩 조건을 물어요. 모두 통과해야 들어가요")],
    h=470, head="자동 구성은 조건을 통과한 후보만 받아요")

S.panel(24, 70, 200, 330, "후보 (모든 jar의 imports)")
S.panel(262, 70, 270, 330, "조건 체크리스트")
S.panel(570, 70, 206, 210, "컨테이너의 설계도")
S.panel(570, 296, 206, 104, "조건 리포트", "aux")

S.box(588, 104, 170, 46, "내 DataSource", "@Bean", "ok", size=14)
CARDS = [("WebMvc", 104, 6), ("DataSource", 158, 6), ("Mongo", 212, 3), ("Jmx", 266, 2)]
for name, y, last in CARDS:
    S.box(42, y, 164, 44, name, "AutoConfiguration", "flow", on=(2, last), size=13)
S.box(42, 266, 164, 44, "Jmx", "exclude", "aux", on=(3, 6), size=13, dash=True)
S.box(42, 212, 164, 44, "Mongo", "클래스 없음", "aux", on=(4, 6), size=13, dash=True)
S.text(124, 340, "4개 파일 · 후보 25개", 12, "aux", on=(2, 6))
S.text(124, 362, "빠른 필터에서 4개 탈락", 12, "aux", on=(4, 6))
S.text(232, 131, "1", 15, "warn", bold=True, on=(5, 6))
S.text(232, 185, "2", 15, "warn", bold=True, on=(5, 6))

for i, (q, a) in enumerate([("필요한 클래스가 있나?", "@ConditionalOnClass"), ("같은 빈을 직접 만들었나?", "@ConditionalOnMissingBean"),
                            ("프로퍼티로 껐나?", "@ConditionalOnProperty")]):
    S.box(280, 112 + i * 92, 234, 62, q, a, "aux", size=14)
S.dot([(124, 126), (300, 126), (300, 330), (520, 330), (672, 192)], 6, "ok", "WebMvc", start=0.02, end=0.45)
S.dot([(124, 180), (300, 126), (300, 236)], 6, "flow", "DataSource", start=0.48, end=0.72)
S.dot([(300, 236), (520, 300), (672, 356)], 6, "bad", "이미 있네!", start=0.76, end=0.95)
S.box(588, 166, 170, 46, "WebMvc 빈들", "자동 구성", "ok", on=(6, 6), size=14)
S.text(672, 350, "Positive: WebMvc", 12, "ok", bold=True, on=(6, 6))
S.text(672, 374, "Negative: DataSource", 12, "bad", bold=True, on=(6, 6))

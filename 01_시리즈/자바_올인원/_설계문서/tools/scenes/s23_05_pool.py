"""23-05 커넥션 풀 — 연결 비용, 빌리기/반납, 고갈, 누수, 상태 오염, 죽은 연결, 풀 크기, 풀 교착, 설정 (PostgreSQL 16 + MiniPool 실측)"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "연결은 비싸요, 돌려 써요", "커넥션 풀",
         "PostgreSQL에 새 연결을 만들고 질의하고 닫으면 평균 약 4밀리초, 풀에서 빌리고 반납하면 0.05에서 0.15밀리초였어요. 연결 하나마다 서버 프로세스가 하나씩 생겨요. "
         "풀은 미리 만든 연결을 빌려주고, close는 닫지 않고 반납해요. 최대 2개짜리 풀에서 두 요청이 연결을 쥔 채 800밀리초 동안 외부 API를 기다리자 세 번째 요청은 300밀리초 뒤 연결을 얻지 못해 실패했어요. "
         "close를 잊은 코드는 연결을 영영 돌려주지 않아 누수 감지 경고가 났고 다음 요청이 실패했어요. 반납 때 상태를 되돌리지 않는 풀에선 앞 사용자의 커밋 안 된 트랜잭션이 다음 사용자에게 넘어갔어요. "
         "서버가 끊은 연결은 빌릴 때 검사하면 버리고 새로 만들어요. 대기형 질의는 풀이 클수록 빨라졌지만, 계산형 질의는 CPU 개수인 2개부터 더 빨라지지 않고 질의 시간만 늘었어요. "
         "연결을 쥔 채 하나 더 빌리는 스레드 둘은 풀 2개에서 서로를 기다리다 실패했고 풀 3개에선 성공했어요.",
         scenes=[(5.4, "① 연결 하나의 값"),
                 (4.8, "② 빌리기와 반납: close()는 닫지 않아요"),
                 (5.4, "③ 풀 고갈: 연결을 쥔 채 기다리면"),
                 (5.0, "④ 누수: close()를 잊으면"),
                 (6.0, "⑤ 상태 오염: 반납 때 되돌리지 않으면"),
                 (5.6, "⑥ 죽은 연결과 수명"),
                 (6.2, "⑦ 풀 크기와 처리량 (실측)"),
                 (5.4, "⑧ 풀 교착: 쥔 채로 하나 더"),
                 (6.4, "⑨ 주요 설정 (HikariCP 기본값)")])
TX, PX, SX = 44, 300, 520       # 스레드 칸, 풀 칸, 서버 칸


def strip(code, show, size=11.6, color="yellow"):
    line, fill = C[color]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.2, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=10.6, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def head(x, w, col, label, show):
    a.add(a.box(x, 110, w, 26, col, label, size=11.2, bold=True), show=show)


def cell(row, x, w, text, col, show, size=10.6):
    y = 146 + row * 40
    line, fill = C[col]
    a.add(a.rect(x, y, w, 32, fill, line, rx=6, sw=1.2) + mono(x + 10, y + 21, text, weight="700", size=size), show=show)


a.add(a.panel(24, 104, 752, 290), show=list(range(1, 10)))

# 장면 1: 연결 하나의 값
head(TX, 440, "blue", "새 연결 하나를 만들 때 오가는 일", [1])
for k, s in enumerate(["1. TCP 연결 (3-way 핸드셰이크)", "2. StartupMessage (사용자, 데이터베이스)", "3. 서버가 이 연결 전용 프로세스를 만듦",
                       "4. 인증 → 설정값(ParameterStatus) 여러 개", "5. ReadyForQuery → 이제야 첫 질의"]):
    cell(k, TX, 440, s, "purple" if k == 2 else "blue", [1])
head(SX, 236, "orange", "실측: SELECT 1 × 200번", [1])
a.add(mono(SX, 168, "새 연결 → 질의 → 닫기", weight="700")
      + a.rect(SX, 178, 236, 22, C["red"][1], C["red"][0], rx=4, sw=1.2) + mono(SX + 118, 193, "평균 3.9~4.2 ms", anchor="middle", weight="700", color=C["red"][0])
      + mono(SX, 232, "풀에서 빌리고 반납", weight="700")
      + a.rect(SX, 242, 8, 22, C["green"][1], C["green"][0], rx=2, sw=1.2) + mono(SX + 16, 257, "평균 0.05~0.15 ms", weight="700", color=C["green"][0])
      + mono(SX, 300, "→ 25~84배 차이", weight="700")
      + mono(SX, 324, "연결 20개 더 열면", color=SUB) + mono(SX, 344, "서버 프로세스 1 → 21개", color=SUB, weight="700"), show=[1])
note(["데이터베이스 연결 하나를 만드는 데는 왕복 여러 번과 서버 쪽 준비가 들어가요(PostgreSQL은 연결마다 프로세스 하나).",
      "질의 하나보다 연결 만들기가 훨씬 비싸서, 요청마다 연결을 새로 열면 시간 대부분을 연결 만들기에 써요.",
      "그래서 연결을 미리 만들어 두고 돌려 써요. 그게 커넥션 풀이에요(스프링 부트 기본은 HikariCP)."], [1], "blue")

# 장면 2: 빌리기와 반납
head(TX, 200, "blue", "애플리케이션 스레드", [2]); head(PX, 180, "green", "풀 (최대 3)", [2]); head(SX, 236, "gray", "PostgreSQL 프로세스", [2])
cell(0, TX, 200, "T1: SELECT …", "blue", [2]); cell(2, TX, 200, "T2: (아직 안 빌림)", "gray", [2])
for k, (s, col) in enumerate([("#1 사용 중 (T1)", "orange"), ("#2 쉬는 중", "green"), ("#3 쉬는 중", "green")]):
    cell(k, PX, 180, s, col, [2])
    cell(k, SX, 236, f"백엔드 프로세스 {k + 1}", "gray", [2])
    a.add(a.arrow(PX + 182, 162 + k * 40, SX - 4, 162 + k * 40, "gray", sw=1.4, dash="4 3"), show=[2])
a.add(a.arrow(PX - 2, 162, TX + 204, 162, "orange") + a.text(TX + 214, 154, "빌리기", size=10.5, color=C["orange"][0], weight="700"), show=[2])
a.add(mono(TX, 288, "getConnection() → 쉬는 연결을 빌려줌", weight="700")
      + mono(TX, 310, "close() → 닫지 않고 풀에 반납", weight="700", color=C["green"][0])
      + mono(TX, 332, "진짜 연결(TCP·서버 프로세스)은 계속 살아 있음", color=SUB), show=[2])
note(["풀이 건네는 Connection은 진짜 연결을 감싼 대리 객체(프록시)예요. close()를 부르면 풀에 돌아가요.",
      "그래서 코드는 늘 try-with-resources로 빌리고 닫으면 돼요. 연결을 오래 쥐고 있을 이유가 없어요.",
      "실측: 한 스레드가 233번 빌렸는데 풀이 실제로 만든 연결은 1개, 서버 프로세스 번호도 매번 같았어요."], [2], "green")

# 장면 3: 풀 고갈
head(TX, 236, "blue", "요청", [3]); head(PX, 180, "green", "풀 (최대 2)", [3]); head(SX, 236, "gray", "결과", [3])
cell(0, TX, 236, "요청1: 쥔 채 외부 API 800ms", "orange", [3]); cell(1, TX, 236, "요청2: 쥔 채 외부 API 800ms", "orange", [3])
cell(2, TX, 236, "요청3: 빌리려고 기다림…", "yellow", [3])
cell(0, PX, 180, "#1 사용 중 (요청1)", "orange", [3]); cell(1, PX, 180, "#2 사용 중 (요청2)", "orange", [3])
a.add(a.rect(SX, 226, 236, 94, C["red"][1], C["red"][0], rx=6, sw=1.2)
      + mono(SX + 10, 246, "300ms 뒤 요청3 실패", weight="700", color=C["red"][0])
      + mono(SX + 10, 268, "SQLTransientConnection-", size=10.2) + mono(SX + 10, 286, "  Exception (08001)", size=10.2)
      + mono(SX + 10, 308, "사용 중 2, 쉬는 중 0, 대기 1", size=10.2, color=SUB), show=[3])
cell(0, SX, 236, "요청1·2: 바로 얻음 (0ms)", "green", [3])
a.add(a.rect(SX, 334, 236, 32, C["green"][1], C["green"][0], rx=6, sw=1.2) + mono(SX + 10, 355, "반납 뒤 요청4: 0ms에 얻음", weight="700"), show=[3])
strip("maximumPoolSize = 2,  connectionTimeout = 300ms", [3])
note(["풀이 비면 다음 요청은 connectionTimeout만큼 기다리다 예외를 받아요. 서버는 한가해도 풀이 막혀 있어요.",
      "원인은 대개 '연결을 쥔 채 오래 걸리는 일'이에요: 트랜잭션 안의 외부 API 호출, 느린 질의, 큰 파일 처리.",
      "풀 고갈은 풀 크기를 늘리기 전에 '연결을 얼마나 오래 쥐는가'부터 봐야 해요(사용 시간 × 요청 수 = 필요한 연결 수)."], [3], "red")

# 장면 4: 누수
strip("Connection c = pool.getConnection();  one(c, \"SELECT 1\");   // close() 없음", [4])
head(TX, 236, "blue", "코드", [4]); head(PX, 180, "green", "풀 (최대 3)", [4]); head(SX, 236, "yellow", "풀 경고 (누수 감지 200ms)", [4])
for k in range(3):
    cell(k, TX, 236, f"forgetToClose() {k + 1}번째", "red", [4])
    cell(k, PX, 180, f"#{k + 1} 반납 안 됨", "red", [4])
cell(3, TX, 236, "정상 요청", "blue", [4]); cell(3, PX, 180, "빈 연결 없음", "gray", [4])
a.add(a.rect(SX, 146, 236, 112, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(SX + 10, 166, "누수 의심: 연결 #1이", size=10.2, weight="700") + mono(SX + 10, 184, "200ms 넘게 반납되지 않음", size=10.2, weight="700")
      + mono(SX + 10, 206, "빌려 간 곳", size=10.2, color=SUB) + mono(SX + 10, 224, "PoolChild.forgetToClose", size=10.2, color=SUB)
      + mono(SX + 10, 242, "  (PoolChild.java:114)", size=10.2, color=SUB), show=[4])
cell(3, SX, 236, "300ms 뒤 실패 (사용 중 3)", "red", [4])
note(["close()를 잊으면 연결은 풀로 돌아오지 않아요. 몇 번만 반복돼도 풀이 바닥나고 모든 요청이 멈춰요.",
      "누수 감지는 '빌려 간 지 오래된 연결'을 찾아 빌려 간 곳의 스택을 알려 줘요(HikariCP leakDetectionThreshold).",
      "해결은 언제나 try-with-resources. 감지는 진단 도구일 뿐, 연결을 되찾아 주지는 않아요."], [4], "yellow")

# 장면 5: 상태 오염
head(TX, 712, "gray", "연결 1개짜리 풀 — 사용자1이 autoCommit=false로 주문을 넣고 커밋을 잊은 채 반납, 사용자2는 평범하게 주문", [5])
a.add(a.text(TX, 162, "되돌리지 않는 풀", size=11.6, weight="700", color=C["red"][0]) + a.text(TX, 262, "반납 때 되돌리는 풀", size=11.6, weight="700", color=C["green"][0]), show=[5])
for base, rows in ((170, [(("사용자2가 받은", "autoCommit = false"), "red"), (("사용자2에게 보이는 주문", "[사용자1, 사용자2]"), "red"), (("커밋된 주문 [없음]", "둘 다 트랜잭션에 갇힘"), "red")]),
                   (270, [(("반납 때 rollback +", "autoCommit = true"), "green"), (("사용자2가 받은", "autoCommit = true"), "green"), (("커밋된 주문", "[사용자2]"), "green")])):
    for k, ((l1, l2), col) in enumerate(rows):
        line, fill = C[col]
        x = TX + k * 240
        a.add(a.rect(x, base, 232, 52, fill, line, rx=6, sw=1.2) + mono(x + 10, base + 22, l1, size=10.2, weight="700")
              + mono(x + 10, base + 40, l2, size=10.2, weight="700", color=line), show=[5])
note(["풀은 연결을 '재사용'해요. 앞 사용자가 바꾼 상태(autoCommit, 격리 수준, 열린 트랜잭션)도 그대로 넘어가요.",
      "실측: 되돌리지 않는 풀에선 사용자2의 주문까지 커밋되지 않은 트랜잭션에 갇혔어요. 잠금도 계속 쥐고 있어요.",
      "HikariCP는 반납 때 커밋 안 된 작업을 롤백하고 바뀐 설정을 원래대로 돌려요. 직접 만든 풀이 위험한 이유예요."], [5], "orange")

# 장면 6: 죽은 연결과 수명
head(TX, 236, "blue", "무슨 일", [6]); head(PX, 180, "green", "풀 (쉬는 연결 2)", [6]); head(SX, 236, "gray", "결과", [6])
cell(0, TX, 236, "서버가 연결을 끊음", "red", [6]); cell(0, PX, 180, "#1, #2 (이미 죽음)", "red", [6])
cell(0, SX, 236, "pg_terminate_backend", "gray", [6])
cell(1, TX, 236, "검사 없이 빌려줌", "orange", [6]); cell(1, PX, 180, "#1 → 질의", "orange", [6])
cell(1, SX, 236, "57P01 (관리자 명령으로 종료)", "red", [6], size=10.2)
cell(2, TX, 236, "다음 요청", "orange", [6]); cell(2, PX, 180, "#2 → 질의", "orange", [6])
cell(2, SX, 236, "08006 Broken pipe", "red", [6])
cell(3, TX, 236, "빌릴 때 isValid() 검사", "green", [6]); cell(3, PX, 180, "#1·#2 버림 → 새로", "green", [6])
cell(3, SX, 236, "성공 (서버 프로세스 바뀜)", "green", [6])
cell(4, TX, 236, "maxLifetime 500ms", "green", [6]); cell(4, PX, 180, "600ms 뒤 수명 만료", "green", [6])
cell(4, SX, 236, "새 연결로 교체", "green", [6])
note(["풀에서 쉬는 동안 연결이 끊길 수 있어요: 서버 재시작, 방화벽·로드밸런서의 유휴 연결 정리, 관리자 종료.",
      "풀은 빌려주기 전에 검사(isValid: PostgreSQL 드라이버는 빈 질의 한 번)하고, 죽었으면 버리고 새로 만들어요.",
      "maxLifetime으로 연결을 주기적으로 교체하면, 중간 장비가 끊기 전에 먼저 정리할 수 있어요(장비 한도보다 짧게)."], [6], "gray")

# 장면 7: 풀 크기와 처리량
IO = [(1, 48), (2, 94), (4, 172), (8, 339), (16, 761)]
CPU = [(1, 15), (2, 31), (4, 34), (8, 30), (16, 32)]
for ox, title, data, top, col in ((44, "대기형 pg_sleep(20ms): 초당 건수", IO, 800, "blue"), (420, "계산형 (CPU 2개): 초당 건수", CPU, 36, "orange")):
    a.add(a.text(ox, 132, title, size=11.6, weight="700") + f'<line x1="{ox}" y1="330" x2="{ox + 330}" y2="330" stroke="#D6D2C8" stroke-width="1.2"/>', show=[7])
    line, fill = C[col]
    for k, (size, v) in enumerate(data):
        bx, hgt = ox + 14 + k * 64, max(2, v / top * 170)
        a.add(a.rect(bx, 330 - hgt, 44, hgt, fill, line, rx=3, sw=1.2) + mono(bx + 22, 324 - hgt, str(v), anchor="middle", weight="700", size=10.2)
              + mono(bx + 22, 348, f"풀 {size}", anchor="middle", size=10.2, color=SUB), show=[7])
a.add(mono(420, 376, "질의 시간: 혼자 57~66ms → 풀 16개일 때 468~561ms", size=10.2, color=C["red"][0], weight="700"), show=[7])
a.add(mono(44, 376, "스레드 16개 × 10번, 세 번 실행의 가운데 값", size=10.2, color=SUB), show=[7])
note(["질의가 대부분 '기다림'이면(디스크·잠금·외부) 연결을 늘린 만큼 빨라져요(실측 48 → 761건/초).",
      "질의가 CPU를 쓰면 코어 수(2)를 넘는 연결은 서로 CPU를 나눠 쓸 뿐이라 처리량은 그대로고 질의만 느려져요.",
      "풀은 클수록 좋은 게 아니에요. 데이터베이스가 동시에 처리할 수 있는 만큼만, 나머지는 풀 앞에서 줄을 서게 해요."], [7], "blue")

# 장면 8: 풀 교착
head(TX, 236, "blue", "스레드 (각자 바깥 연결 쥠)", [8]); head(PX, 180, "green", "풀 (최대 2)", [8]); head(SX, 236, "yellow", "필요한 풀 크기", [8])
cell(0, TX, 236, "T1: 바깥 #1 쥠", "blue", [8]); cell(1, TX, 236, "T1: 안쪽 하나 더 → 대기", "orange", [8])
cell(2, TX, 236, "T2: 바깥 #2 쥠", "blue", [8]); cell(3, TX, 236, "T2: 안쪽 하나 더 → 대기", "orange", [8])
cell(0, PX, 180, "#1 사용 중 (T1)", "orange", [8]); cell(1, PX, 180, "#2 사용 중 (T2)", "orange", [8])
cell(2, PX, 180, "빈 연결 없음", "gray", [8])
cell(3, PX, 180, "500ms 뒤 실패", "red", [8])
a.add(a.rect(SX, 146, 236, 112, C["yellow"][1], C["yellow"][0], rx=6, sw=1.2)
      + mono(SX + 10, 168, "Tn × (Cm − 1) + 1", weight="700", size=11.4)
      + mono(SX + 10, 192, "Tn: 동시에 도는 스레드 수", size=10.2, color=SUB)
      + mono(SX + 10, 212, "Cm: 한 스레드가 동시에 쥐는", size=10.2, color=SUB) + mono(SX + 10, 230, "    최대 연결 수", size=10.2, color=SUB)
      + mono(SX + 10, 250, "= 2 × (2 − 1) + 1 = 3", size=10.2, weight="700"), show=[8])
cell(3, SX, 236, "풀 3개: 둘 다 성공", "green", [8])
note(["연결을 쥔 채 하나 더 빌리면(스프링 REQUIRES_NEW, 트랜잭션 안에서 다른 DataSource 호출) 서로를 기다릴 수 있어요.",
      "실측: 풀 2개에서 둘 다 실패하거나, 먼저 실패한 쪽이 반납한 덕에 남은 쪽만 겨우 성공했어요. 풀 3개에선 둘 다 성공.",
      "근본 해결은 한 스레드가 연결을 하나만 쥐게 설계하는 것. 어쩔 수 없다면 위 식만큼 풀을 잡아요."], [8], "orange")

# 장면 9: 설정 요약
ROWS = [("maximumPoolSize", "10", "DB가 동시에 처리할 수 있는 만큼, 서버 대수 × 크기 ≤ DB 한도"),
        ("connectionTimeout", "30초", "빌리기 기다림 한도, 사용자 응답 시간보다 짧게"),
        ("maxLifetime", "30분", "중간 장비·DB의 연결 끊는 시간보다 몇십 초 짧게"),
        ("keepaliveTime", "2분", "쉬는 연결을 주기적으로 검사해 끊김 방지"),
        ("idleTimeout", "10분", "minimumIdle < 최대일 때만 쉬는 연결 정리"),
        ("minimumIdle", "= 최대", "고정 크기 풀 권장(기본값 그대로)"),
        ("leakDetectionThreshold", "0 (끔)", "켜려면 2초 이상, 느린 질의보다 길게")]
a.add(a.text(44, 130, "설정", size=11.2, weight="700", color=MUTED) + a.text(250, 130, "HikariCP 기본", size=11.2, weight="700", color=MUTED)
      + a.text(360, 130, "정할 때", size=11.2, weight="700", color=MUTED), show=[9])
for r, (k, v, how) in enumerate(ROWS):
    y = 140 + r * 35
    a.add(a.rect(40, y, 720, 30, "#FFFFFF" if r % 2 else "#F8F9FA", "#E7E3DA", rx=5, sw=1)
          + mono(50, y + 20, k, weight="700", size=10.6) + mono(250, y + 20, v, weight="700", size=10.6, color=C["blue"][0])
          + a.text(360, y + 20, how, size=11, color=SUB), show=[9])
note(["기본값은 대부분 무난해요. 바꿀 땐 '왜'를 측정으로 정하세요(대기 시간·사용 중 연결 수 지표).",
      "가장 흔한 실수: 풀을 크게만 잡기(DB가 버거워짐), maxLifetime을 장비 한도보다 길게 두기(끊긴 연결 빌려줌).",
      "이 노트의 실험은 직접 만든 MiniPool로 했어요. HikariCP의 원리를 줄여 옮긴 것이고 HikariCP 자체는 실행하지 않았어요."], [9], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "23-05_pool.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)

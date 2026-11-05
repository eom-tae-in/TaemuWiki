"""27-01 버전 연대기와 버전 번호 읽는 법 — 1996 → 2026 연대기, 기능 기다리기 vs 6개월 기차, LTS, 버전 번호 읽기"""
import sys, pathlib
from datetime import date
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "자바 30년, 두 시대", "버전 연대기와 버전 번호",
         "1996년 JDK 1.0부터 2026년 JDK 27까지 정식 출시 28번을 날짜 축에 놓았어요. "
         "JDK 9까지는 큰 기능이 준비되면 출시해서 간격이 평균 28.9개월이었고, 6에서 7까지는 56개월을 기다렸어요. "
         "JDK 10(2018-03)부터는 6개월마다 3월과 9월에 출시해서 18번 모두 그 달에 나왔어요. "
         "장기 지원(LTS)은 8·11·17·21·25이고 간격은 4.5년, 3년, 2년, 2년으로 줄었어요. 다음 LTS는 2027년 9월의 29예요. "
         "버전 번호는 1.8.0_402처럼 1.x로 쓰던 시대에서 25.0.4.1+1처럼 기능.중간.업데이트.패치+빌드로 바뀌었고, 클래스 파일 버전은 자바 버전에 44를 더한 값이에요.",
         scenes=[(5.4, "① 1996~2006: 기능이 준비되면 출시"),
                 (5.4, "② 6 → 7 → 8 → 9: 기다림이 길어졌어요"),
                 (5.6, "③ 10부터: 3월·9월, 6개월마다 출시"),
                 (5.6, "④ LTS: 8·11·17·21·25, 다음은 29"),
                 (6.0, "⑤ 버전 번호 읽기: 1.8.0_402 vs 25.0.4.1"),
                 (6.4, "⑥ 2026년 10월, 지금 우리의 자리")])

RELEASES = [("1.0", "1996-01-23"), ("1.1", "1997-02-19"), ("1.2", "1998-12-08"), ("1.3", "2000-05-08"), ("1.4", "2002-02-06"),
            ("5", "2004-09-30"), ("6", "2006-12-11"), ("7", "2011-07-28"), ("8", "2014-03-18"), ("9", "2017-09-21"),
            ("10", "2018-03-20"), ("11", "2018-09-25"), ("12", "2019-03-19"), ("13", "2019-09-17"), ("14", "2020-03-17"),
            ("15", "2020-09-15"), ("16", "2021-03-16"), ("17", "2021-09-14"), ("18", "2022-03-22"), ("19", "2022-09-20"),
            ("20", "2023-03-21"), ("21", "2023-09-19"), ("22", "2024-03-19"), ("23", "2024-09-17"), ("24", "2025-03-18"),
            ("25", "2025-09-16"), ("26", "2026-03-17"), ("27", "2026-09-15")]
LTS = {"8", "11", "17", "21", "25"}
X0, X1 = 56, 744
Y_AXIS = 270
T0, T1 = date(1996, 1, 1), date(2028, 1, 1)


def x_of(d):
    if isinstance(d, str):
        d = date.fromisoformat(d)
    return X0 + (d - T0).days / (T1 - T0).days * (X1 - X0)


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def strip(code, show, size=12.4, color="yellow", is_mono=False):
    line, fill = C[color]
    body = mono(38, 81, code, size=size - 0.6, weight="700") if is_mono else a.text(38, 81, code, size=size, weight="700")
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + body, show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.2, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


ALL = list(range(1, 7))
a.add(a.panel(24, 104, 752, 290), show=ALL)
strip("1.0 → 1.1 → 1.2 → 1.3 → 1.4 → 5.0 → 6   (1996 ~ 2006, 정식 출시 7번)", [1])
strip("6 (2006-12) → 7 (2011-07) → 8 (2014-03) → 9 (2017-09)", [2])
strip("10 (2018-03) → 11 → 12 → … → 26 → 27 (2026-09)   6개월마다, 18번", [3])
strip("LTS: 8 (2014) · 11 (2018) · 17 (2021) · 21 (2023) · 25 (2025) → 29 (2027-09 예정)", [4])
strip('java -version  →  openjdk version "25.0.4.1" 2026-08-18', [5], is_mono=True)
strip("2026-10-30: 최신 출시 27 · 최신 LTS 25 · 다음 LTS 29", [6])

# 연도 축(장면 1~4, 6)
axis_scenes = [1, 2, 3, 4, 6]
axis = f'<line x1="{X0}" y1="{Y_AXIS}" x2="{X1}" y2="{Y_AXIS}" stroke="#ADB5BD" stroke-width="2"/>'
for yr in range(1996, 2028, 2):
    x = x_of(date(yr, 1, 1))
    axis += f'<line x1="{x:.1f}" y1="{Y_AXIS - 4}" x2="{x:.1f}" y2="{Y_AXIS + 4}" stroke="#ADB5BD" stroke-width="1.2"/>'
    if yr % 4 == 0:
        axis += a.text(x, Y_AXIS + 22, str(yr), size=11, color=MUTED, anchor="middle")
a.add(axis, show=axis_scenes)

# 각 출시 점: 장면마다 색이 달라져요
def dot(v, d, col, r=5):
    line, fill = C[col]
    return f'<circle cx="{x_of(d):.1f}" cy="{Y_AXIS}" r="{r}" fill="{fill}" stroke="{line}" stroke-width="2"/>'

early = RELEASES[:7]        # 1.0 ~ 6
middle = RELEASES[6:10]     # 6 ~ 9
train = RELEASES[10:]       # 10 ~ 27

# 장면 1: 1.0 ~ 6
gaps1 = ["13개월", "22개월", "17개월", "21개월", "32개월", "26개월"]
for k, (v, d) in enumerate(early):
    a.add(dot(v, d, "blue", 6), show=[1])
    a.add(dot(v, d, "gray", 4), show=[2, 3, 4, 6])
    label = {"1.2": "1.2 (Java 2)", "5": "5.0 (=1.5)"}.get(v, v)
    yy = Y_AXIS - 18 if k % 2 == 0 else Y_AXIS - 40
    a.add(a.text(x_of(d), yy, label, size=11.4, anchor="middle", weight="700"), show=[1])
for k in range(len(early) - 1):
    xa, xb = x_of(early[k][1]), x_of(early[k + 1][1])
    a.add(a.text((xa + xb) / 2, Y_AXIS + 44 + (k % 2) * 16, gaps1[k], size=10.6, anchor="middle", color=C["blue"][0]), show=[1])
a.add(a.text(220, 150, "큰 기능이 준비되면 출시 — 간격이 들쭉날쭉", size=13, anchor="middle", weight="700", color=C["blue"][0]), show=[1])
note(["1.0(1996)부터 6(2006)까지는 1~3년 간격으로 나왔어요. 1.2부터 'Java 2'라는 상표를 붙여 J2SE 1.2·1.3·1.4로 불렀어요.",
      "2004년의 5.0은 내부 번호가 1.5라서, 지금도 클래스 파일·옵션에 '1.5'가 남아 있어요(-source 1.5).",
      "2006년부터는 'Java SE 6'처럼 J2SE 대신 Java SE라고 불러요."], [1], "blue")

# 장면 2: 6 → 7 → 8 → 9
gaps2 = [("6→7", "56개월"), ("7→8", "32개월"), ("8→9", "42개월")]
for k, (v, d) in enumerate(middle):
    col = "red" if k > 0 else "gray"
    a.add(dot(v, d, col, 6), show=[2])
    a.add(a.text(x_of(d), Y_AXIS - 18, v, size=12, anchor="middle", weight="700"), show=[2])
for k in range(len(middle) - 1):
    xa, xb = x_of(middle[k][1]), x_of(middle[k + 1][1])
    a.add(f'<rect x="{xa + 6:.1f}" y="{Y_AXIS - 6}" width="{xb - xa - 12:.1f}" height="12" rx="6" fill="{C["red"][1]}" stroke="{C["red"][0]}" stroke-width="1"/>'
          + a.text((xa + xb) / 2, Y_AXIS + 44, gaps2[k][1], size=11.4, anchor="middle", weight="700", color=C["red"][0]), show=[2])
for v, d, txt, dy in (("7", "2011-07-28", "Oracle이 Sun 인수(2010) 뒤", 0), ("8", "2014-03-18", "람다·스트림", 18), ("9", "2017-09-21", "모듈, 여러 번 연기", 0)):
    a.add(a.text(x_of(d), 160 + dy, txt, size=11, anchor="middle", color=SUB), show=[2])
a.add(a.text(250, 200, "기능 하나가 늦으면 출시 전체가 늦어요", size=13, anchor="middle", weight="700", color=C["red"][0]), show=[2])
note(["'기능이 준비되면 출시'의 약점: 큰 기능(람다·모듈)이 늦어지면 작은 개선까지 몇 년씩 묶여 있었어요.",
      "9까지 평균 간격은 28.9개월(실측 계산), 가장 긴 6→7은 56개월이었어요.",
      "개발자는 새 API를 쓰려면 수년을 기다려야 했고, 한 번 올리는 일도 컸어요."], [2], "red")

# 장면 3: 6개월 기차
for k, (v, d) in enumerate(train):
    a.add(dot(v, d, "green", 4.5), show=[3])
    a.add(dot(v, d, "gray", 3.5), show=[4])
months_y = 205
a.add(a.text(x_of("2022-03-22"), 150, "10부터 27까지 18번, 모두 3월 또는 9월", size=12.4, anchor="middle", weight="700", color=C["green"][0])
      + a.text(x_of("2022-03-22"), 172, "평균 간격 6.0개월 (실측 계산)", size=11.4, anchor="middle", color=SUB), show=[3])
for v, d in (("10", "2018-03-20"), ("27", "2026-09-15")):
    a.add(a.text(x_of(d), Y_AXIS - 16, v, size=12, anchor="middle", weight="700"), show=[3])
train_box = ""
for k in range(6):
    x = 60 + k * 56
    train_box += a.rect(x, 132, 48, 26, C["green"][1], C["green"][0], rx=5, sw=1.2) + a.text(x + 24, 150, "3월" if k % 2 == 0 else "9월", size=11.4, anchor="middle")
a.add(train_box + a.text(60, 184, "정시 출발하는 기차: 준비된 기능만 타고,", size=11.6, color=SUB)
      + a.text(60, 204, "못 탄 기능은 6개월 뒤 다음 기차로", size=11.6, color=SUB), show=[3])
note(["JDK 10(2018-03)부터는 6개월마다 출시해요(JEP 322의 시간 기반 버전). 날짜가 먼저 정해지고 기능이 맞춰 타요.",
      "덜 익은 기능은 '미리보기(Preview)'·'인큐베이터'로 먼저 내보내 의견을 받고, 몇 번의 기차를 거쳐 정식이 돼요.",
      "그래서 큰 기능도 한 번에 오지 않고 여러 버전에 걸쳐 조금씩 와요(27-16의 매트릭스)."], [3], "green")

# 장면 4: LTS
lts_gap = {"11": "4.5년", "17": "3.0년", "21": "2.0년", "25": "2.0년"}
prev = None
for v, d in RELEASES:
    if v in LTS:
        a.add(dot(v, d, "yellow", 8) + a.text(x_of(d), Y_AXIS - 20, v, size=13, anchor="middle", weight="700"), show=[4, 6])
        if prev:
            xa, xb = x_of(prev[1]), x_of(d)
            a.add(f'<path d="M{xa:.1f},{Y_AXIS - 34} Q{(xa + xb) / 2:.1f},{Y_AXIS - 78} {xb:.1f},{Y_AXIS - 34}" fill="none" stroke="{C["yellow"][0]}" stroke-width="1.6"/>'
                  + a.text((xa + xb) / 2, Y_AXIS - 64, lts_gap[v], size=11.4, anchor="middle", weight="700", color="#B35C00"), show=[4])
        prev = (v, d)
x29 = x_of("2027-09-14")
a.add(f'<circle cx="{x29:.1f}" cy="{Y_AXIS}" r="8" fill="#FFFFFF" stroke="{C["yellow"][0]}" stroke-width="2" stroke-dasharray="3 2"/>'
      + a.text(x29, Y_AXIS - 20, "29?", size=12, anchor="middle", weight="700", color=MUTED), show=[4, 6])
a.add(a.text(250, 150, "LTS = 오래 고쳐 주는 버전 (업체가 수년간 보안 업데이트)", size=12.6, anchor="middle", weight="700", color="#B35C00"), show=[4])
note(["모든 버전이 오래 지원되는 건 아니에요. 업체들이 수년간 업데이트를 내주는 장기 지원(LTS)은 8·11·17·21·25예요.",
      "LTS 간격은 3년이었다가 17 이후 2년으로 줄었어요(실측 계산 4.5 → 3.0 → 2.0 → 2.0년). 다음 LTS는 2027년 9월의 29예요.",
      "운영 서비스는 보통 LTS에서 LTS로 건너뛰고, 사이 버전(26·27)은 새 기능을 미리 써 보는 데 써요."], [4], "yellow")

# 장면 5: 버전 번호 읽기
def field_row(y, parts, show):
    x = 60
    out = ""
    for txt, label, col in parts:
        w = max(34, len(txt) * 9.4 + 14, len(label) * 10.2 + 8)
        line, fill = C[col]
        out += a.rect(x, y, w, 34, fill, line, rx=5, sw=1.2) + mono(x + w / 2, y + 23, txt, size=13, anchor="middle", weight="700")
        out += a.text(x + w / 2, y + 52, label, size=10.6, anchor="middle", color=SUB)
        x += w + 4
    a.add(out, show=show)

a.add(a.text(60, 140, "옛 형식 (JDK 8까지)", size=12.4, weight="700", color=C["gray"][0]), show=[5])
field_row(150, [("1.", "옛 접두사", "gray"), ("8", "기능 버전", "blue"), (".0", "", "gray"), ("_402", "업데이트", "orange"), ("-b06", "빌드", "gray")], [5])
a.add(a.text(60, 236, "새 형식 (JDK 9부터, JEP 223·322)", size=12.4, weight="700", color=C["green"][0]), show=[5])
field_row(246, [("25", "기능(FEATURE)", "blue"), (".0", "중간(INTERIM)", "gray"), (".4", "업데이트(UPDATE)", "orange"), (".1", "패치(PATCH)", "red"), ("+1", "빌드", "gray")], [5])
a.add(a.text(60, 334, "java.class.version = 69.0", size=12.4, weight="700", color=C["purple"][0]) + a.text(260, 334, "클래스 파일 버전 = 자바 버전 + 44", size=11.6, color=SUB)
      + a.text(60, 360, "8→52 · 11→55 · 17→61 · 21→65 · 25→69 (실측: javac --release로 만든 클래스 파일)", size=11.4, color=SUB), show=[5])
a.add(a.text(470, 168, "Runtime.Version.parse(\"1.8.0_402\")", size=11, color=SUB) + a.text(470, 188, "→ IllegalArgumentException (실측)", size=11.4, color=C["red"][0], weight="700"), show=[5])
note(["옛 번호 1.8.0_402는 '자바 8의 402번째 업데이트'예요. 9부터 맨 앞의 '1.'을 버리고 기능 버전을 앞에 썼어요.",
      "25.0.4.1 = 기능 25, 중간 0, 4번째 분기 업데이트, 긴급 패치 1 — 이 환경의 JDK예요(실측, 날짜 2026-08-18).",
      "버전을 문자열로 비교하면 \"11\" < \"8\"이 돼요. Runtime.Version으로 비교하세요(실측)."], [5], "purple")

# 장면 6: 지금 우리의 자리
for v, d in RELEASES:
    if v not in LTS:
        a.add(dot(v, d, "gray", 3.5), show=[6])
x_now = x_of("2026-10-30")
a.add(f'<line x1="{x_now:.1f}" y1="{Y_AXIS - 110}" x2="{x_now:.1f}" y2="{Y_AXIS + 30}" stroke="{C["yellow"][0]}" stroke-width="2" stroke-dasharray="4 3"/>'
      + a.badge(x_now - 120, Y_AXIS - 140, "지금: 2026-10-30", "yellow", 11.6), show=[6])
a.add(a.text(x_of("2026-09-15") - 6, Y_AXIS + 46, "최신 27", size=11.6, anchor="end", weight="700", color=C["green"][0]), show=[6])
a.add(a.text(300, 150, "9까지: 평균 28.9개월 간격", size=12.4, anchor="middle", weight="700", color=C["blue"][0])
      + a.text(300, 172, "10부터: 6개월마다(3월·9월)", size=12.4, anchor="middle", weight="700", color=C["green"][0]), show=[6])
x10 = x_of("2018-03-20")
a.add(f'<line x1="{x10:.1f}" y1="{Y_AXIS - 60}" x2="{x10:.1f}" y2="{Y_AXIS + 30}" stroke="{C["green"][0]}" stroke-width="1.4" stroke-dasharray="3 3"/>'
      + a.text(x10 - 6, Y_AXIS + 46, "10: 기차 시작", size=11, anchor="end", color=C["green"][0]), show=[6])
note(["30년, 정식 출시 28번. 9까지는 '기능을 기다리는' 시대, 10부터는 '날짜를 지키는' 시대예요.",
      "지금(2026-10) 최신 출시는 27, 최신 LTS는 25(2025-09), 다음 LTS는 29(2027-09 예정)예요.",
      "이 장의 나머지 노트는 이 축을 따라 버전마다 무엇이 왜 바뀌었는지 걸어가요."], [6], "yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "27-01_version-timeline.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)

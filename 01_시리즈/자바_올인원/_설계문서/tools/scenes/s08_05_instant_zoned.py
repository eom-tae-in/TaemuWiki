"""08-05 Instant·ZonedDateTime·OffsetDateTime — 같은 순간의 세 표현, 필드 구성, 서머타임 위의 plusDays, 저장 전략"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "같은 순간, 세 가지 포장", "Instant · OffsetDateTime · ZonedDateTime",
         "Instant 2026-10-23T07:30:00Z는 타임라인 위의 한 점으로, 에포크부터 1792740600초이고 시간대가 없어요. "
         "atZone(Asia/Seoul)로 읽으면 서울 벽시계 16:30+09:00, UTC로는 07:30, 뉴욕으로는 서머타임 중이라 03:30-04:00이에요. "
         "세 ZonedDateTime은 같은 순간이라 isEqual은 true지만 시간대가 달라 equals는 false예요. "
         "필드로 보면 Instant는 초와 나노초, OffsetDateTime은 LocalDateTime과 ZoneOffset, ZonedDateTime은 여기에 ZoneId(tzdb 규칙)까지 들고 있어요. "
         "뉴욕 서머타임 시작 전날 2026-03-07 12:00-05:00에 plusDays(1)을 하면 OffsetDateTime은 규칙을 몰라 12:00-05:00, 즉 뉴욕 벽시계 13:00이 되고, "
         "ZonedDateTime은 규칙을 보고 12:00-04:00으로 정오를 지켜요. "
         "저장은 지나간 순간이면 Instant(UTC), 시스템끼리 주고받으면 OffsetDateTime, 사람의 미래 일정이면 LocalDateTime과 시간대 ID로 해요.",
         scenes=[(3.0, "① Instant = 타임라인 위의 한 점, 시간대가 없어요"),
                 (3.2, "② atZone(Asia/Seoul) → 서울 벽시계로 읽으면 16:30"),
                 (3.6, "③ 같은 순간, 세 벽시계 — equals는 false, isEqual은 true"),
                 (3.6, "④ Offset은 숫자 하나, Zoned는 숫자 + 시간대 규칙"),
                 (4.0, "⑤ 서머타임 전날 +1일: 규칙 없는 Offset만 13:00로 어긋나요"),
                 (4.0, "⑥ 지난 순간은 Instant, 교환은 Offset, 미래 일정은 시간대 ID")])

S13, S4, S5, S6 = [1, 2, 3], [4], [5], [6]

# ── 장면 ①~③: 타임라인 ────────────────────────────────────────────────
TL_Y = 132
def tx(hour):  # 03:00Z → 60, 11:00Z → 740
    return 60 + (hour - 3) * 85
tl = a.rect(24, 60, 752, 122, "#FFFFFF", "#D6D2C8", rx=10)
tl += a.text(38, 80, "타임라인 — 전 세계가 함께 쓰는 한 줄 (UTC 눈금)", size=12, weight="700", color=SUB)
tl += f'<line x1="56" y1="{TL_Y}" x2="744" y2="{TL_Y}" stroke="{C["gray"][0]}" stroke-width="2"/>'
for h in range(3, 12):
    x = tx(h)
    tl += f'<line x1="{x}" y1="{TL_Y - 5}" x2="{x}" y2="{TL_Y + 5}" stroke="{C["gray"][0]}" stroke-width="1.5"/>'
    tl += a.text(x, TL_Y + 20, f"{h:02d}:00Z", size=10.5, color=MUTED, anchor="middle", mono=True)
DOT_X = tx(7.5)
tl += f'<circle cx="{DOT_X}" cy="{TL_Y}" r="7.5" fill="{C["yellow"][0]}" stroke="#FFFFFF" stroke-width="2"/>'
tl += a.text(DOT_X, TL_Y - 16, "Instant 2026-10-23T07:30:00Z", size=12.5, mono=True, weight="700", anchor="middle")
tl += a.text(DOT_X, TL_Y + 40, "에포크(1970-01-01T00:00Z)부터 1,792,740,600초 · 시간대 없음", size=11, color=SUB, anchor="middle")
a.add(tl, show=S13)

# ① Instant 설명
p1 = a.rect(24, 198, 752, 272, "#FFFFFF", "#D6D2C8", rx=10)
p1 += a.text(40, 224, "코드", size=12, weight="700", color=SUB)
code1 = ['Instant i = Instant.parse("2026-10-23T07:30:00Z");',
         'i.getEpochSecond()            // 1792740600',
         'i.plus(Duration.ofDays(1))    // 2026-10-24T07:30:00Z  ✓ 초 단위',
         'i.plus(Period.ofMonths(1))    // ✗ Unsupported unit: Months',
         'i.get(ChronoField.YEAR)       // ✗ Unsupported field: Year']
p1 += a.rect(40, 392, 720, 62, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)
p1 += a.text(56, 418, "Instant 안에는 long seconds + int nanos 뿐이에요.", size=12.5, weight="700")
p1 += a.text(56, 440, "연·월·일·시간대가 없으니 \"1개월\", \"몇 년\"은 물어볼 수 없어요 — 사람의 단위는 벽시계 쪽에 있어요.", size=11.5, color=SUB)
a.add(p1, show=[1])
for k, line in enumerate(code1):
    col = C["red"][0] if "✗" in line else TEXT
    a.add(a.text(44, 254 + k * 26, line.replace(" ", NB), size=12, mono=True, weight="700", color=col), show=[1])

# ②③ 세 벽시계
CL_Y, CL_W, CL_H = 206, 216, 122
CLOCKS = [  # x, zone, time, date, offset, note, scene list
    (40, "UTC", "07:30", "2026-10-23", "Z (+00:00)", "기준 눈금 그대로", [3]),
    (292, "Asia/Seoul", "16:30", "2026-10-23", "+09:00", "서머타임 없음", [2, 3]),
    (544, "America/New_York", "03:30", "2026-10-23", "-04:00", "서머타임 중(EDT)", [3]),
]
for x, zone, t, d, off, note, sc in CLOCKS:
    g = a.rect(x, CL_Y, CL_W, CL_H, "#FFFFFF", "#D6D2C8", rx=10)
    g += a.text(x + 14, CL_Y + 22, zone, size=12.5, weight="700", mono=True)
    g += a.text(x + 14, CL_Y + 64, t, size=30, weight="700", mono=True)
    g += a.text(x + 112, CL_Y + 56, d, size=11.5, mono=True, color=SUB)
    g += a.badge(x + 112, CL_Y + 64, off, color="gray", size=11)
    g += a.text(x + 14, CL_Y + 104, note, size=11, color=SUB)
    g += a.arrow(DOT_X, TL_Y + 50, x + CL_W / 2, CL_Y - 4, color="yellow", sw=1.6)
    a.add(g, show=sc)

p2 = a.rect(24, 346, 752, 124, "#FFFFFF", "#D6D2C8", rx=10)
p2 += a.text(40, 372, 'ZonedDateTime seoul = i.atZone(ZoneId.of("Asia/Seoul"));'.replace(" ", NB), size=12, mono=True, weight="700")
p2 += a.text(40, 398, "→ 2026-10-23T16:30+09:00[Asia/Seoul]", size=12, mono=True, weight="700", color=C["green"][0])
p2 += a.text(40, 430, "순간은 그대로, 서울의 규칙(+09:00)으로 벽시계 글자만 만들어요.", size=11.5, color=SUB)
p2 += a.text(40, 452, "반대로 seoul.toInstant()는 다시 07:30:00Z 한 점이에요.", size=11.5, color=SUB)
a.add(p2, show=[2])

p3 = a.rect(24, 346, 752, 124, "#FFFFFF", "#D6D2C8", rx=10)
rows3 = [('seoul.equals(utc)', "false", "red", "시간대까지 같아야 equals"),
         ('seoul.isEqual(utc)', "true", "green", "같은 순간인가만 비교"),
         ('seoul.toInstant().equals(utc.toInstant())', "true", "green", "순간끼리 비교")]
for k, (expr, val, col, why) in enumerate(rows3):
    y = 374 + k * 30
    p3 += a.text(40, y, expr, size=12, mono=True, weight="700")
    p3 += a.text(470, y, val, size=12.5, mono=True, weight="700", color=C[col][0])
    p3 += a.text(530, y, why, size=11.5, color=SUB)
a.add(p3, show=[3])

# ── 장면 ④: 필드 구성 ────────────────────────────────────────────────
p4 = a.text(28, 84, "세 타입의 속 — javap -p로 본 필드 (JDK 25)", size=13.5, weight="700")
def cell(x, y, w, label, value, color=None):
    line, fill = (C[color] if color else ("#D6D2C8", "#FFFFFF"))
    out = a.rect(x, y, w, 46, fill, line, rx=6, sw=1.3)
    out += a.text(x + 10, y + 18, label, size=10.5, color=SUB, mono=True)
    out += a.text(x + 10, y + 37, value, size=12.5, mono=True, weight="700")
    return out
ROWS = [(104, "Instant", [("long seconds", "1792740600", 190, None), ("int nanos", "0", 110, None)],
         "타임라인 위 한 점 · 사람의 단위 없음"),
        (204, "OffsetDateTime", [("LocalDateTime dateTime", "2026-10-23T16:30", 236, None), ("ZoneOffset offset", "+09:00", 150, None)],
         "벽시계 + 고정 숫자 → 순간이 하나로 정해져요 · 규칙은 없어요"),
        (304, "ZonedDateTime", [("LocalDateTime dateTime", "2026-10-23T16:30", 236, None), ("ZoneOffset offset", "+09:00", 150, None),
                                ("ZoneId zone", "Asia/Seoul", 150, "purple")],
         "벽시계 + 숫자 + 규칙집 · 계산할 때마다 규칙에 물어 오프셋을 정해요")]
for y, name, cells, note in ROWS:
    p4 += a.text(30, y + 30, name, size=13, mono=True, weight="700", color=C["orange"][0])
    total = sum(c[2] for c in cells) + 10 * (len(cells) + 1)
    p4 += a.rect(168, y - 6, total, 58, C["orange"][1], C["orange"][0], rx=8, sw=1.4)
    cx = 178
    for label, value, w, col in cells:
        p4 += cell(cx, y, w, label, value, col)
        cx += w + 10
    p4 += a.text(178, y + 72, note, size=11.5, color=SUB)
p4 += a.badge(612, 252, "📖 tzdb 규칙", color="purple", size=11)
p4 += a.path_arrow("M 700 300 C 704 288 700 278 690 276", color="purple", sw=1.4)
p4 += a.rect(24, 402, 752, 66, C["yellow"][1], C["yellow"][0], rx=8, sw=1.2)
p4 += a.text(40, 428, "ZonedDateTime이 오프셋까지 들고 있는 이유: 두 번 오는 01:30(overlap) 중", size=12, weight="700")
p4 += a.text(40, 450, "어느 쪽인지 기억하려고요. 시간대만으로는 그 순간을 하나로 정할 수 없어요.", size=12, weight="700")
a.add(p4, show=S4)

# ── 장면 ⑤: 서머타임 위의 plusDays(1) ─────────────────────────────────
p5 = a.text(28, 84, "뉴욕, 서머타임 시작(3/8 02:00 → 03:00) 전날 정오에 \"하루 뒤\"를 계산하면", size=13.5, weight="700")
p5 += a.rect(24, 98, 752, 50, "#FFFFFF", "#D6D2C8", rx=10)
p5 += a.text(40, 129, "시작: 2026-03-07T12:00-05:00[America/New_York]   .plusDays(1)".replace(" ", NB), size=12.5, mono=True, weight="700")
# ❌
p5 += a.rect(24, 164, 752, 112, C["red"][1], C["red"][0], rx=10, sw=1.5)
p5 += a.text(40, 190, "❌ OffsetDateTime.plusDays(1)", size=13, mono=True, weight="700", color=C["red"][0])
p5 += a.text(40, 218, "→ 2026-03-08T12:00-05:00", size=13, mono=True, weight="700")
p5 += a.text(40, 244, "규칙을 몰라 −05:00을 그대로 둬요. 그날 뉴욕은 이미 −04:00이라", size=12, color=SUB)
p5 += a.text(40, 264, "뉴욕 벽시계로는 13:00 — 정오 약속이 한 시간 밀려요.", size=12, color=C["red"][0], weight="700")
# ✅
p5 += a.rect(24, 290, 752, 112, C["green"][1], C["green"][0], rx=10, sw=1.5)
p5 += a.text(40, 316, "✅ ZonedDateTime.plusDays(1)", size=13, mono=True, weight="700", color=C["green"][0])
p5 += a.text(40, 344, "→ 2026-03-08T12:00-04:00[America/New_York]", size=13, mono=True, weight="700")
p5 += a.text(40, 370, "벽시계에 하루를 더한 뒤 규칙(3/8부터 −04:00)에 물어 오프셋을 다시 정해요.", size=12, color=SUB)
p5 += a.text(40, 390, "정오가 그대로 정오예요.", size=12, color=C["green"][0], weight="700")
p5 += a.text(28, 432, "참고: plusHours(24)는 타임라인으로 24시간 → 3/8 13:00-04:00 (그날 하루는 23시간, 08-06)", size=11.5, color=SUB)
p5 += a.text(28, 456, "Instant·OffsetDateTime의 \"하루\"는 언제나 24시간이에요.", size=11.5, color=SUB)
a.add(p5, show=S5)

# ── 장면 ⑥: 저장은 무엇으로? ─────────────────────────────────────────
p6 = a.text(28, 84, "저장은 무엇으로? — 무엇을 기록하는지가 정해요", size=13.5, weight="700")
SUMMARY = [("지나간 순간", "주문·결제·로그·이벤트", "Instant (UTC)", "2026-10-23T07:30:00Z", "green"),
           ("시스템끼리 주고받기", "API JSON·DB 컬럼·메시지", "OffsetDateTime", "2026-10-23T16:30:00+09:00", "green"),
           ("사람의 미래 일정", "회의·예약·매일 9시 알람", "LocalDateTime + ZoneId", "2027-03-15T09:00 + America/New_York", "green")]
for k, (what, ex, typ, sample, col) in enumerate(SUMMARY):
    y = 102 + k * 98
    p6 += a.rect(24, y, 752, 84, "#FFFFFF", C[col][0], rx=10, sw=1.5)
    p6 += a.rect(24, y, 10, 84, C[col][0], None, rx=4, sw=0)
    p6 += a.text(48, y + 28, what, size=14, weight="700")
    p6 += a.text(48, y + 52, ex, size=11.5, color=SUB)
    p6 += a.text(300, y + 30, typ, size=13.5, mono=True, weight="700", color=C[col][0])
    p6 += a.text(300, y + 56, sample, size=12, mono=True)
p6 += a.text(300, 102 + 2 * 98 + 76, "규칙이 바뀌어도 \"9시\"가 지켜져요", size=11, color=C["purple"][0], weight="700")
p6 += a.text(28, 412 + 30, "보여 줄 때만 사용자의 시간대로 바꿔요: instant.atZone(userZone)", size=12.5, weight="700")
p6 += a.text(28, 412 + 52, "계산(하루 더하기, 다음 달 같은 날)은 ZonedDateTime 위에서 — 규칙을 아는 타입이니까요.", size=11.5, color=SUB)
a.add(p6, show=S6)

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("08-05_instant-zoned.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")

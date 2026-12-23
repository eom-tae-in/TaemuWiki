"""23-03 PreparedStatement와 SQL Injection — 이어 붙인 SQL은 입력이 문장 구조를 바꾸고, PreparedStatement는 구조를 먼저 정한 뒤 값을 데이터로만 끼워요"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "값은 데이터로만, 문장은 먼저", "이어 붙이기 vs PreparedStatement",
         "로그인 확인을 SQL 문자열 이어 붙이기로 만들면 입력이 문장의 일부가 돼요. kim/pass1은 정상이지만, 이름에 admin' -- 를 넣으면 작은따옴표가 문자열을 닫고 --가 뒤의 암호 조건을 주석으로 지워 "
         "암호 없이 1행이 일치했어요(실측). 이름에 작은따옴표가 있는 정상 회원 O'Brien은 문법 오류(42000)가 났어요. PreparedStatement는 ? 자리를 가진 문장을 먼저 해석해 구조를 정하고, "
         "값은 나중에 그 자리에 데이터로만 들어가서 admin' --는 그냥 이상한 이름일 뿐이라 0행이었어요. 진짜 PostgreSQL에서 보면 Statement는 값이 섞인 SQL 글자 하나(Query 81바이트)로, "
         "PreparedStatement는 문장(Parse 63바이트)과 값(Bind 42바이트)이 다른 메시지로 갔어요. 표·열 이름이나 정렬 방향 같은 문장 구조는 매개변수가 될 수 없어 허용 목록으로 고르고, "
         "LIKE의 %와 _는 값 안에서도 와일드카드라 이스케이프해요. 같은 모양의 질의 2만 번은 Statement 444~561ms, PreparedStatement 116~207ms였어요.",
         scenes=[(4.8, "① 이어 붙이기: 정상 입력은 정상으로 보여요"),
                 (6.0, "② admin' -- : 입력이 문장 구조를 바꿔요"),
                 (4.6, "③ O'Brien: 정상 회원이 문법 오류"),
                 (5.0, "④ PreparedStatement: 구조를 먼저 정해요"),
                 (5.4, "⑤ 값은 자리에 데이터로만 들어가요"),
                 (5.6, "⑥ 선 위에서: 글자 하나 vs Parse + Bind"),
                 (5.4, "⑦ 매개변수가 될 수 없는 것"),
                 (5.6, "⑧ 요약: 안전하고, 다시 쓰면 빨라요")])
ALL = list(range(1, 9))


def strip(code, show, size=11.6, color="yellow"):
    line, fill = C[color]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.2, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


def inputs(name, pw, show, col="blue"):
    line, fill = C[col]
    a.add(a.text(44, 132, "입력", size=11, weight="700", color=MUTED)
          + a.rect(90, 116, 200, 26, fill, line, rx=6, sw=1.2) + mono(100, 133, "name = " + name, size=11, weight="700")
          + a.rect(300, 116, 200, 26, fill, line, rx=6, sw=1.2) + mono(310, 133, "pw   = " + pw, size=11, weight="700"), show=show)


def sql_line(parts, show, y=190, label="만들어진 SQL"):
    """parts: [(글자, 색 또는 None, 취소선 여부)]"""
    out = a.text(44, y - 22, label, size=11, weight="700", color=MUTED)
    out += a.rect(40, y - 14, 720, 30, "#FFFFFF", "#D6D2C8", rx=6, sw=1.2)
    x = 50
    for s, col, strike in parts:
        lead = len(s) - len(s.lstrip(" "))
        x += lead * 7.22                                   # 글자 요소 맨 앞의 공백은 그려지지 않아서 자리만 옮겨요
        s = s.lstrip(" ")
        w = sum(12.0 if ord(ch) >= 0x1100 else 7.22 for ch in s)
        if col:
            out += a.rect(x - 1, y - 9, w + 2, 20, C[col][1], None, rx=3)
        out += mono(x, y + 5, s, size=12, color=C[col][0] if col else TEXT, weight="700" if col else None)
        if strike:
            out += f'<line x1="{x}" y1="{y + 1}" x2="{x + w}" y2="{y + 1}" stroke="{C["gray"][0]}" stroke-width="1.4"/>'
        x += w
    a.add(out, show=show)


def result(x, y, text, col, show, w=200):
    line, fill = C[col]
    a.add(a.rect(x, y, w, 34, fill, line, rx=8, sw=1.4) + a.text(x + w / 2, y + 22, text, size=12.5, anchor="middle", weight="700", color=line), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

CODE1 = "String sql = \"… WHERE name = '\" + name + \"' AND pw = '\" + pw + \"'\";"
# 장면 1
strip(CODE1, [1, 2, 3])
inputs("kim", "pass1", [1])
sql_line([("SELECT count(*) FROM users WHERE name = '", None, False), ("kim", "blue", False), ("' AND pw = '", None, False), ("pass1", "blue", False), ("'", None, False)], [1])
a.add(a.text(44, 248, "데이터베이스는 이 글자 전체를 SQL로 해석해요 — 어디까지가 값인지는 따옴표가 정해요", size=11.2, color=SUB), show=[1])
result(44, 270, "일치 1행 (정상 로그인)", "green", [1], 240)
note(["값을 SQL 글자 안에 이어 붙였어요. 정상 입력에선 아무 문제가 없어 보여요.",
      "그런데 '값의 끝'을 정하는 건 입력에 들어 있는 작은따옴표예요. 입력이 따옴표를 가지면?",
      "실측: kim/pass1 → 1행, kim/wrong → 0행 (여기까진 두 방식이 같아요)"], [1])

# 장면 2
inputs("admin' --", "아무거나", [2], "red")
sql_line([("SELECT count(*) FROM users WHERE name = '", None, False), ("admin", "red", False), ("'", "red", False), (" ", None, False), ("--", "red", False),
          ("' AND pw = '아무거나'", "gray", True)], [2])
a.add(a.text(44, 248, "입력 속 ' 가 문자열을 닫고, -- 가 그 뒤를 '주석'으로 만들어 암호 조건이 사라져요", size=11.2, color=C["red"][0], weight="700"), show=[2])
# 해석 나무
a.add(a.rect(44, 266, 160, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + mono(124, 285, "WHERE", size=11, anchor="middle", weight="700")
      + a.arrow(204, 281, 240, 281, "purple", sw=1.4)
      + a.rect(244, 266, 190, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + mono(339, 285, "name = 'admin'", size=11, anchor="middle", weight="700")
      + a.rect(450, 266, 150, 30, "#FFFFFF", C["gray"][0], rx=6, sw=1.2, dash="4 3") + mono(525, 285, "pw 조건 없음", size=10.6, anchor="middle", color=MUTED), show=[2])
result(44, 312, "일치 1행 → 암호 없이 로그인 성공!", "red", [2], 330)
note(["입력이 값에 머물지 않고 문장의 구조(조건, 주석)를 바꿨어요 — 이게 SQL 주입이에요.",
      "같은 방법으로 조건을 늘리거나(OR), 다른 표를 붙여 읽는(UNION) 등 데이터베이스가 허락한 모든 일이 가능해져요.",
      "실측(연습용 메모리 DB): 이어 붙이기 1행, 같은 입력의 PreparedStatement 0행"], [2], "red")

# 장면 3
inputs("O'Brien", "irish", [3], "yellow")
sql_line([("SELECT count(*) FROM users WHERE name = '", None, False), ("O", "yellow", False), ("'", "red", False), ("Brien' AND pw = 'irish'", "yellow", False)], [3])
a.add(a.text(44, 248, "O 뒤의 ' 가 문자열을 닫아 버려 Brien' … 이 해석할 수 없는 글자가 돼요", size=11.2, color=SUB), show=[3])
result(44, 270, "JdbcSQLSyntaxErrorException 42000", "orange", [3], 330)
note(["SQL 주입은 보안 문제이기 전에 '정확성' 문제예요. 따옴표가 든 정상 입력도 깨져요.",
      "따옴표를 두 번 쓰는 식으로 직접 이스케이프하는 건 데이터베이스·설정·문자 인코딩마다 규칙이 달라 위험해요.",
      "해결은 '값을 SQL 글자에 넣지 않는 것' — 그게 PreparedStatement예요."], [3], "orange")

# 장면 4
strip("PreparedStatement ps = c.prepareStatement(\"… WHERE name = ? AND pw = ?\");", [4, 5], color="green")
sql_line([("SELECT count(*) FROM users WHERE name = ", None, False), ("?", "green", False), (" AND pw = ", None, False), ("?", "green", False)], [4, 5], y=150, label="① 먼저 문장만 보내 해석(Parse)")
a.add(a.rect(44, 196, 160, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + mono(124, 215, "WHERE (AND)", size=11, anchor="middle", weight="700")
      + a.arrow(204, 211, 240, 199, "purple", sw=1.4) + a.arrow(204, 211, 240, 239, "purple", sw=1.4)
      + a.rect(244, 184, 160, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + mono(324, 203, "name = [자리 1]", size=11, anchor="middle", weight="700")
      + a.rect(244, 226, 160, 30, C["purple"][1], C["purple"][0], rx=6, sw=1.2) + mono(324, 245, "pw = [자리 2]", size=11, anchor="middle", weight="700"), show=[4, 5])
a.add(a.text(430, 205, "구조는 여기서 확정 — 조건 두 개, 둘 다 AND", size=11.2, color=C["green"][0], weight="700")
      + a.text(430, 228, "이 뒤로 무엇이 와도 문장 모양은 안 바뀌어요", size=11, color=SUB), show=[4])
note(["PreparedStatement는 ? 자리를 가진 문장을 먼저 해석해서 구조(나무)를 정해요.",
      "값은 아직 없어요. 자리 1, 자리 2라는 '빈칸'만 있어요.",
      "같은 문장을 값만 바꿔 여러 번 실행하면 이 해석을 다시 하지 않아도 돼요(⑧의 속도)."], [4], "green")

# 장면 5
strip("ps.setString(1, name);  ps.setString(2, pw);  ps.executeQuery();", [5], color="green")
a.add(a.rect(430, 184, 330, 30, C["red"][1], C["red"][0], rx=6, sw=1.2) + mono(440, 203, "자리 1 ← \"admin' --\" (그냥 9글자)", size=11, weight="700")
      + a.rect(430, 226, 330, 30, C["blue"][1], C["blue"][0], rx=6, sw=1.2) + mono(440, 245, "자리 2 ← \"아무거나\"", size=11, weight="700")
      + a.arrow(428, 199, 406, 199, "red", sw=1.4) + a.arrow(428, 241, 406, 241, "blue", sw=1.4), show=[5])
a.add(a.text(44, 290, "이름이 정확히 admin' -- 인 회원이 있나? → 없음", size=11.6, color=TEXT, weight="700"), show=[5])
result(44, 304, "일치 0행 (실측)", "green", [5], 200)
result(264, 304, "O'Brien / irish → 일치 1행", "green", [5], 260)
note(["값은 해석이 끝난 문장의 빈칸에 '데이터'로만 들어가요. 따옴표도 --도 그냥 글자예요.",
      "그래서 공격 입력은 이상한 이름일 뿐(0행), 따옴표가 든 정상 이름은 그대로 동작해요(1행).",
      "이스케이프를 '잘'하는 게 아니라, 값과 문장을 섞지 않는 거예요."], [5], "green")

# 장면 6
strip("진짜 PostgreSQL 16 + 23-01의 미니 드라이버로 본 메시지", [6], size=11.6)
a.add(a.rect(40, 116, 720, 104, C["red"][1], C["red"][0], rx=8, sw=1.3)
      + a.text(54, 138, "Statement — SQL 글자 하나에 값이 섞여서", size=11.6, weight="700", color=C["red"][0])
      + mono(54, 164, "→ Query(Q) \"SELECT count(*) … WHERE name = 'admin' --' AND pw = '아무거나'\"   81바이트", size=10.6)
      + mono(54, 186, "← RowDescription · DataRow [1] · CommandComplete · ReadyForQuery", size=10.6, color=SUB)
      + a.text(54, 208, "서버는 받은 글자 전체를 해석 — 값이 어디서 끝나는지 알 길이 없어요", size=10.6, color=SUB), show=[6])
a.add(a.rect(40, 230, 720, 156, C["green"][1], C["green"][0], rx=8, sw=1.3)
      + a.text(54, 252, "PreparedStatement — 문장과 값이 다른 메시지로", size=11.6, weight="700", color=C["green"][0])
      + mono(54, 278, "→ Parse(P) \"SELECT count(*) FROM users WHERE name = $1 AND pw = $2\"   63바이트", size=10.6)
      + mono(54, 300, "→ Bind(B) 값 ['admin' --'(9바이트), '아무거나'(12바이트)]               42바이트", size=10.6)
      + mono(54, 322, "→ Describe · Execute · Sync", size=10.6, color=SUB)
      + mono(54, 344, "← ParseComplete · BindComplete · RowDescription · DataRow [0] · …", size=10.6, color=SUB)
      + a.text(54, 370, "값은 길이가 앞에 붙은 바이트로 따로 가요 — 문장 해석에 끼어들 수 없어요", size=10.6, color=SUB), show=[6])
note(["드라이버가 ? 를 $1·$2로 바꿔 문장만 Parse로 보내고, 값은 Bind로 따로 보냈어요(실측).",
      "그래서 '서버 쪽 준비된 문장'을 쓰는 드라이버에선 주입이 원리적으로 불가능해요.",
      "값을 드라이버가 글자로 안전하게 끼워 보내는 드라이버도 있지만, 그 이스케이프는 드라이버의 책임이에요."], [6], "blue")

# 장면 7
strip("매개변수는 '값' 자리에만 — 이름·키워드는 허용 목록으로", [7], size=11.6, color="purple")
ROWS7 = [("표·열 이름", "FROM ?  → 문법 오류(42001)", "정해진 이름 중에서 고르기", "red"),
         ("정렬 열", "ORDER BY ? → H2 오류 · PostgreSQL은 상수 정렬(효과 없음)", "Map.of(\"가격\",\"price\") 허용 목록", "orange"),
         ("정렬 방향", "ASC / DESC 는 키워드", "두 값 중 하나만 이어 붙이기", "orange"),
         ("IN 목록", "IN (?) 하나에 목록을 못 넣음", "개수만큼 ?,?,? 만들기", "blue"),
         ("LIKE 검색어", "\"50%\" 의 % 는 값 안에서도 와일드카드", "\\% \\_ 로 바꾸고 ESCAPE '\\'", "purple")]
for k, (t, prob, fix, col) in enumerate(ROWS7):
    y = 116 + k * 54
    line, fill = C[col]
    a.add(a.rect(40, y, 720, 46, fill, line, rx=7, sw=1.2) + a.text(54, y + 20, t, size=11.4, weight="700", color=line)
          + a.text(54, y + 38, prob, size=10.4, color=SUB) + a.text(746, y + 29, fix, size=10.6, anchor="end", weight="700"), show=[7])
note(["문장 구조를 바꾸는 부분(이름, 키워드)은 매개변수가 될 수 없어요. 이어 붙여야 한다면 사용자 입력이 아니라",
      "코드가 정한 목록에서 고른 값만 붙여요. LIKE는 값 안의 %·_를 이스케이프해야 '50%로 시작'이 정확해져요.",
      "실측: \"50%\" 그대로 → 3개, 이스케이프 → [50% 할인 쿠폰] 1개"], [7], "purple")

# 장면 8
ROWS8 = [("안전", "입력은 언제나 데이터 — 주입이 원리적으로 막힘 (실측 1행 → 0행)", "green"),
         ("정확", "따옴표·역슬래시·한글이 든 값도 그대로 (O'Brien 1행)", "green"),
         ("빠름", "같은 모양 2만 번: Statement 444~561 ms vs Prepared 116~207 ms (H2)", "blue"),
         ("자료형", "setInt·setBigDecimal·setObject(LocalDate) — 날짜·숫자를 글자로 바꾸지 않음", "blue"),
         ("한계", "이름·키워드는 허용 목록, LIKE는 이스케이프, IN은 ?를 개수만큼", "orange")]
for k, (t, d, col) in enumerate(ROWS8):
    y = 116 + k * 54
    line, fill = C[col]
    a.add(a.rect(40, y, 720, 46, fill, line, rx=7, sw=1.2) + a.text(56, y + 28, t, size=12, weight="700", color=line)
          + a.text(130, y + 28, d, size=11, color=TEXT), show=[8])
strip("규칙 하나: SQL 글자에 사용자 입력을 이어 붙이지 않는다", [8], size=12, color="green")
note(["요약: Statement + 문자열 이어 붙이기는 입력이 문장 구조를 바꿀 수 있어요(SQL 주입).",
      "PreparedStatement는 구조를 먼저 정하고 값을 데이터로만 넣어요 — 안전·정확·재사용 시 빠름.",
      "ORM·JdbcTemplate·MyBatis의 #{}도 결국 이 PreparedStatement 위에 있어요(23-07)."], [8], "green")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "23-03_prepared.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)

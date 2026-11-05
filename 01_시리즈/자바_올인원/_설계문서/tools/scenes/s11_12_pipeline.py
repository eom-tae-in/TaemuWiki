"""11-12 지연 평가와 파이프라인 내부 — 중간 연산은 단계 객체를 잇기만, 최종 연산이 Sink 사슬을 만들고 원소를 하나씩 끝까지 밀어 넣는다"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "스트림 파이프라인의 속", "단계 객체 · Sink 사슬 · 하나씩 끝까지",
         "words.stream().filter(w -> w.length() >= 4).map(String::toUpperCase).limit(2).toList()가 실행되는 모습이에요. "
         "중간 연산을 부르면 단계 객체(Head, filter, map, limit)가 앞 단계를 가리키며 이어질 뿐 원소는 움직이지 않아요. "
         "최종 연산 toList()가 불리면 뒤에서 앞으로 Sink를 감싸 filter → map → limit → toList 사슬을 만들고, 소스가 원소를 하나씩 이 사슬에 밀어 넣어요. "
         "apple은 끝까지 가서 APPLE이 되고, fig는 filter에서 떨어지고, kiwi가 들어가 limit이 2개를 채우면 취소를 요청해 banana와 plum은 꺼내지도 않아요. "
         "sorted가 끼면 sorted의 Sink가 원소를 전부 쌓았다가 end()에서 정렬해 쏟아내요. 단계마다 SIZED·SORTED 같은 플래그가 바뀌고, 이 플래그로 count나 sorted가 일을 건너뛰어요.",
         scenes=[(3.2, "① 중간 연산은 단계 객체를 이어 붙이기만 — 원소는 아직 0개 이동"),
                 (3.2, "② toList() 호출: 뒤에서 앞으로 Sink를 감싸 사슬을 만들어요"),
                 (3.0, "③ 소스가 apple을 밀어 넣음 → 통과 → APPLE → limit 1/2 → 결과"),
                 (2.8, "④ fig는 filter에서 탈락 — map·limit은 불리지도 않아요"),
                 (3.0, "⑤ kiwi → KIWI → limit 2/2 → \"이제 그만\" 취소 요청"),
                 (3.2, "⑥ 소스는 매번 취소를 확인 — banana·plum은 꺼내지도 않아요"),
                 (3.4, "⑦ sorted는 둑: 전부 쌓았다가 end()에서 정렬해 쏟아내요"),
                 (3.4, "⑧ 단계마다 바뀌는 플래그 — 이걸 보고 일을 건너뛰기도 해요"),
                 (3.6, "⑨ 게으름 · 수직 처리 · 단락은 모두 이 구조에서 나와요")])

WORDS = ["apple", "fig", "kiwi", "banana", "plum"]
SX, SY, SW, SH = 24, 120, 120, 196          # 소스 상자
ROW0 = 160                                  # 첫 단어 줄 y
BX = [170, 322, 474, 626]                   # 단계 상자 x
BW, BY, BH = 132, 150, 96


def strip(code, color="yellow", size=12.5):
    line, fill = C[color]
    return a.rect(24, 60, 752, 40, fill, line, rx=8, sw=1.4) + a.text(38, 85, code.replace(" ", NB), size=size, mono=True, weight="700")


def note(lines, color="gray", y=430):
    line, fill = C[color]
    out = a.rect(24, y, 752, 66, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


def box(i, title, sub, color="blue", dim=False):
    line, fill = C[color]
    x = BX[i]
    out = a.rect(x, BY, BW, BH, C["gray"][1] if dim else fill, MUTED if dim else line, rx=10, sw=1.5, dash="5 4" if dim else None)
    out += a.text(x + BW / 2, BY + 24, title, size=13, weight="700", anchor="middle", color=MUTED if dim else line, mono=True)
    out += a.text(x + BW / 2, BY + 44, sub, size=11, anchor="middle", color=MUTED if dim else SUB)
    return out


def badge_in(i, s, color="green", dy=0):
    x = BX[i]
    line, fill = C[color]
    return (a.rect(x + 12, BY + 56 + dy, BW - 24, 26, "#FFFFFF", line, rx=13, sw=1.5)
            + a.text(x + BW / 2, BY + 74 + dy, s.replace(" ", NB), size=12.5, anchor="middle", weight="700", mono=True, color=line))


def arrow_r(i, color="gray"):
    y = BY + BH / 2
    return a.arrow(BX[i] + BW, y, BX[i + 1], y, color=color, sw=1.8)


def arrow_l(i, color="gray", dash="4 3"):
    y = BY + BH / 2
    return a.arrow(BX[i + 1], y, BX[i] + BW, y, color=color, sw=1.6, dash=dash)


# ── 정적: 소스 상자와 단어들 ──────────────────────────────────────────
SRC_SCENES = [1, 2, 3, 4, 5, 6, 7]
a.add(a.rect(SX, SY, SW, SH, "#FFFFFF", "#D6D2C8", rx=10, sw=1.3)
      + a.text(SX + SW / 2, SY + 22, "소스", size=12.5, weight="700", anchor="middle", color=SUB), show=SRC_SCENES)

# 현재 원소 표시(장면마다 아래로 이동)
cur = a.rect(SX + 8, ROW0 + 4, SW - 16, 26, C["yellow"][1], C["yellow"][0], rx=6, sw=1.4)
a.add(cur, show=[3, 4, 5], pos={3: (0, 0), 4: (0, 30), 5: (0, 60)})
a.add(a.text(SX + SW - 16, ROW0 + 22, "◀", size=12, color=C["yellow"][0], anchor="end"), show=[3, 4, 5], pos={3: (0, 0), 4: (0, 30), 5: (0, 60)})
words_svg = "".join(a.text(SX + 22, ROW0 + 22 + k * 30, w, size=13, mono=True) for k, w in enumerate(WORDS))
a.add(words_svg, show=SRC_SCENES)
# 꺼내지 않은 원소 흐리게(반투명 덮개)
a.add(f'<rect x="{SX + 8}" y="{ROW0 + 94}" width="{SW - 16}" height="56" rx="6" fill="#F3F1EC" fill-opacity="0.72" stroke="#D6D2C8" stroke-dasharray="4 3"/>'
      + a.text(SX + SW / 2, ROW0 + 166, "안 꺼냄", size=11.5, anchor="middle", color=C["red"][0], weight="700"), show=[6])

# ── ① 조립: 단계 객체 ────────────────────────────────────────────────
a.add(strip("words.stream()  .filter(w -> w.length() >= 4)  .map(String::toUpperCase)  .limit(2)", size=12), show=[1])
STAGES = [("filter", "StatelessOp · depth 1"), ("map", "StatelessOp · depth 2"), ("limit(2)", "StatefulOp · depth 3"), ("(최종 연산 없음)", "")]
st = ""
for i, (t, s) in enumerate(STAGES[:3]):
    st += box(i, t, s, "blue")
st += box(3, "…", "toList()를 아직 안 부름", "gray", dim=True)
for i in range(2):
    st += arrow_l(i, "blue")
st += a.text(BX[0] + 4, BY + BH + 22, "← previousStage: 뒤 단계가 앞 단계를 가리켜요 (Head ← filter ← map ← limit)".replace(" ", NB), size=11.5, color=SUB)
st += a.path_arrow(f"M {BX[0]} {BY + BH / 2} L {SX + SW + 2} {BY + BH / 2}", color="blue", sw=1.6, dash="4 3")
a.add(st, show=[1])
CH = ["실습 ①이 읽은 실제 단계 객체(뒤에서 앞으로):", "depth 3  SliceOps$1            (StatefulOp)", "depth 2  ReferencePipeline$3  (StatelessOp, map)",
      "depth 1  ReferencePipeline$2  (StatelessOp, filter)", "depth 0  ReferencePipeline$Head (소스)"]
a.add("".join(a.text(BX[0], 300 + k * 22, s.replace(" ", NB), size=11.5 if k else 12, mono=k > 0, color=SUB if k else TEXT, weight=None if k else "700") for k, s in enumerate(CH)), show=[1])
a.add(note(["중간 연산 = 단계 객체 하나 만들어 앞에 잇기", "실행되는 건 없어요. 소스에서 꺼낸 원소 0개, filter 호출 0번 (실습 ①·⑧: 100만 개 조립해도 filter는 한 번도 안 불림)"]), show=[1])

# ── ②~⑥ Sink 사슬 ───────────────────────────────────────────────────
SINKS = [("filter", "Sink: 조건이면 넘김"), ("map", "Sink: 바꿔서 넘김"), ("limit(2)", "Sink: 2개 세기"), ("toList", "Sink: 모으기")]
chain = ""
for i, (t, s) in enumerate(SINKS):
    chain += box(i, t, s, "green" if i < 3 else "purple")
for i in range(3):
    chain += arrow_r(i, "green")
chain += a.path_arrow(f"M {SX + SW + 2} {BY + BH / 2} L {BX[0]} {BY + BH / 2}", color="orange", sw=1.8)
chain += a.text(BX[0] + 4, BY + BH + 22, "→ downstream.accept(원소): 원소 하나를 다음 Sink로 바로 넘겨요".replace(" ", NB), size=11.5, color=SUB)
a.add(chain, show=[2, 3, 4, 5, 6])

a.add(strip(".toList()  →  wrapSink: toList ← limit ← map ← filter 순서로 감싸기"), show=[2])
wrap = ""
for i, n in enumerate(["4", "3", "2", "1"]):
    x = BX[i] + BW - 18
    wrap += f'<circle cx="{x}" cy="{BY + 16}" r="10" fill="#FFFFFF" stroke="{C["orange"][0]}" stroke-width="1.5"/>'
    wrap += a.text(x, BY + 20.5, n, size=11.5, weight="700", anchor="middle", color=C["orange"][0])
a.add(wrap, show=[2])
CI = ["copyInto(감싼 Sink, 소스 Spliterator)", "단락 연산 없음 → begin → forEachRemaining 한 번 → end", "단락 연산 있음 → begin → (취소 확인 → tryAdvance) 반복 → end"]
a.add("".join(a.text(BX[0], 312 + k * 24, s.replace(" ", NB), size=12 if k else 12.5, mono=True, color=TEXT if k else C["orange"][0], weight="700" if k == 0 else None) for k, s in enumerate(CI)), show=[2])
a.add(note(["최종 연산이 Sink를 만들고, 뒤 단계부터 차례로 감싸 앞으로 와요(번호 순서)", "limit이 있으니 '단락 모드': 소스는 tryAdvance로 하나씩 넘기고, 넘기기 전마다 cancellationRequested()를 물어요."], "yellow"), show=[2])

# ③ apple
a.add(strip("begin() → tryAdvance: apple"), show=[3])
a.add(badge_in(0, "apple ✓") + badge_in(1, "→ APPLE") + badge_in(2, "1 / 2"), show=[3])
# 결과 상자(③~⑥)
RX, RY, RW, RH = BX[3], 280, BW, 130
res = a.rect(RX, RY, RW, RH, C["purple"][1], C["purple"][0], rx=10, sw=1.4) + a.text(RX + RW / 2, RY + 22, "결과 리스트", size=12, weight="700", anchor="middle", color=C["purple"][0])
a.add(res, show=[3, 4, 5, 6])
a.add(a.text(RX + 20, RY + 52, "APPLE", size=13.5, mono=True, weight="700"), show=[3, 4, 5, 6])
a.add(a.text(RX + 20, RY + 78, "KIWI", size=13.5, mono=True, weight="700"), show=[5, 6])
a.add(a.path_arrow(f"M {BX[3] + BW / 2} {BY + BH} L {BX[3] + BW / 2} {RY}", color="purple", sw=1.6), show=[3, 4, 5, 6])
LOG_X, LOG_Y = BX[0], 300
a.add(a.text(LOG_X, LOG_Y, "기록(실습 ③)", size=12, weight="700", color=SUB), show=[3, 4, 5, 6])
a.add(a.text(LOG_X, LOG_Y + 24, "src:apple map:apple out:APPLE".replace(" ", NB), size=12, mono=True), show=[3, 4, 5, 6])
a.add(a.text(LOG_X, LOG_Y + 46, "src:fig ✗fig".replace(" ", NB), size=12, mono=True), show=[4, 5, 6])
a.add(a.text(LOG_X, LOG_Y + 68, "src:kiwi map:kiwi out:KIWI".replace(" ", NB), size=12, mono=True), show=[5, 6])
a.add(note(["원소 하나가 filter → map → limit → toList를 끝까지 지나요", "단계마다 리스트를 만들지 않아요. apple이 결과에 들어간 뒤에야 다음 원소를 꺼내요(수직 처리)."]), show=[3])

# ④ fig
a.add(strip("tryAdvance: fig  →  filter: 길이 3 < 4  →  여기서 끝"), show=[4])
a.add(badge_in(0, "fig ✗", "red") + box(1, "map", "안 불림", "gray", dim=True) + box(2, "limit(2)", "안 불림 (1 / 2)", "gray", dim=True), show=[4])
a.add(note(["filter Sink가 downstream.accept를 부르지 않으면 그 원소는 거기서 끝", "map과 limit은 fig를 보지도 않아요. 그래서 filter를 앞에 두면 뒤 단계의 일이 줄어요(11-10 ⑩)."]), show=[4])

# ⑤ kiwi
a.add(strip("tryAdvance: kiwi  →  KIWI  →  limit 2/2  →  cancellationRequested() = true"), show=[5])
a.add(badge_in(0, "kiwi ✓") + badge_in(1, "→ KIWI") + badge_in(2, "2 / 2 그만!", "red"), show=[5])
a.add(note(["limit Sink가 2개를 채우면 \"취소 요청\" 상태가 돼요", "이 질문은 사슬을 따라 앞으로 전해져요. limit 앞의 filter·map Sink도 \"그만\"이라고 답해요."], "yellow"), show=[5])

# ⑥ 취소
a.add(strip("다음 tryAdvance 전에 cancellationRequested() → true  →  멈추고 end()"), show=[6])
a.add(badge_in(2, "취소됨", "red"), show=[6])
a.add(note(["소스는 3개만 꺼냈어요: tryAdvance 3번 (실습 ②)", "단락 연산이 없었다면 forEachRemaining 한 번으로 8개를 다 쏟았을 거예요. 단락은 \"매번 묻기\"의 대가로 얻는 일찍 멈추기예요."], "green"), show=[6])

# ── ⑦ sorted 둑 ──────────────────────────────────────────────────────
a.add(strip("words.stream().sorted().limit(2).toList()      →  [apple, banana]"), show=[7])
DX0 = 170
dam = a.rect(DX0, 130, 300, 230, C["orange"][1], C["orange"][0], rx=12, sw=1.6)
dam += a.text(DX0 + 150, 154, "sorted Sink", size=13.5, weight="700", anchor="middle", color=C["orange"][0], mono=True)
dam += a.text(DX0 + 16, 182, "accept(원소): 배열에 쌓기만", size=12, color=TEXT)
for k, w in enumerate(WORDS):
    dam += a.rect(DX0 + 16 + k * 56, 196, 50, 26, "#FFFFFF", C["orange"][0], rx=6, sw=1.2)
    dam += a.text(DX0 + 41 + k * 56, 214, w, size=11.5, anchor="middle", mono=True)
dam += a.text(DX0 + 16, 252, "end(): 정렬한 뒤 begin → accept… → end", size=12, color=TEXT)
for k, w in enumerate(sorted(WORDS)):
    hl = k < 2
    dam += a.rect(DX0 + 16 + k * 56, 266, 50, 26, C["green"][1] if hl else "#F3F1EC", C["green"][0] if hl else "#D6D2C8", rx=6, sw=1.2)
    dam += a.text(DX0 + 41 + k * 56, 284, w, size=11.5, anchor="middle", mono=True, color=TEXT if hl else MUTED)
dam += a.text(DX0 + 16, 322, "limit이 차면 쏟기를 멈춰요(fig·kiwi·plum은", size=11.5, color=SUB)
dam += a.text(DX0 + 16, 340, "뒤로 안 감). 그래도 앞에선 전부 받아야 했어요", size=11.5, color=SUB)
dam += a.arrow(SX + SW + 2, 209, DX0, 209, color="orange", sw=1.8)
dam += a.text(SX + SW + 3, 196, "전부", size=10.5, color=C["orange"][0], weight="700")
dam += a.rect(616, 236, 160, 86, C["purple"][1], C["purple"][0], rx=10, sw=1.5)
dam += a.text(696, 262, "limit(2) → toList", size=12.5, weight="700", anchor="middle", color=C["purple"][0], mono=True)
dam += a.text(696, 290, "[apple, banana]", size=12.5, anchor="middle", mono=True)
dam += a.arrow(DX0 + 300, 279, 616, 279, color="green", sw=1.8)
a.add(dam, show=[7])
a.add(note(["상태 있는 연산은 흐름을 한 번 모아요 — 그 앞뒤로 \"하나씩 끝까지\"가 끊겨요", "실습 ④: 앞:apple … 앞:melon 8개가 모두 지난 뒤에야 뒤:apple 뒤:banana. 소스도 8개를 모두 꺼냈어요."], "yellow"), show=[7])

# ── ⑧ 플래그 ─────────────────────────────────────────────────────────
a.add(strip("단계마다 스트림 플래그가 바뀌어요 (실습 ⑤: spliterator().characteristics())", size=12.5), show=[8])
FL = [("list.stream()", "ORDERED SIZED", "blue"), ("+ map", "ORDERED SIZED", "blue"), ("+ filter", "ORDERED", "orange"),
      ("+ sorted()", "ORDERED SORTED", "green"), ("+ distinct()", "ORDERED SORTED DISTINCT", "green")]
fl = ""
for k, (stg, f, col) in enumerate(FL):
    y = 122 + k * 46
    fl += a.rect(24, y, 230, 36, "#FFFFFF", "#D6D2C8", rx=8, sw=1.2) + a.text(40, y + 23, stg, size=12.5, mono=True, weight="700")
    fl += a.rect(266, y, 300, 36, C[col][1], C[col][0], rx=8, sw=1.2) + a.text(282, y + 23, f.replace(" ", NB + NB), size=12, mono=True, color=C[col][0], weight="700")
fl += a.text(584, 141, "map: 개수 그대로 → SIZED 유지", size=11.5, color=SUB)
fl += a.text(584, 187, "", size=11.5, color=SUB)
fl += a.text(584, 233, "filter: 몇 개 남을지 모름", size=11.5, color=SUB)
fl += a.text(584, 251, "→ SIZED 지움", size=11.5, color=SUB)
fl += a.text(584, 279, "sorted(): SORTED 더함", size=11.5, color=SUB)
fl += a.text(584, 325, "distinct(): DISTINCT 더함", size=11.5, color=SUB)
fl += a.text(24, 372, "쓰임: count()는 끝까지 SIZED면 원소를 안 흘림(11-08) · sorted()는 SORTED면 건너뜀 · distinct()는 DISTINCT면 통과(11-10 ⑬)".replace(" ", NB), size=11.5, color=TEXT)
a.add(fl, show=[8])
a.add(note(["플래그 = 단계가 \"지금 흐르는 원소들\"에 대해 아는 사실", "소스의 Spliterator 특성에서 시작해 단계마다 더하거나 지워요. 최종 연산은 합쳐진 플래그를 보고 실행 방식을 골라요."]), show=[8])

# ── ⑨ 요약 ───────────────────────────────────────────────────────────
SX9, SY9, SW9, SH9 = 24, 60, 752, 436
sm = a.rect(SX9, SY9, SW9, SH9, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX9 + SW9 / 2, SY9 + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("게으름: 중간 연산은 단계 객체를 잇기만", "실행은 최종 연산이 Sink 사슬을 만들고 copyInto를 부를 때"),
         ("수직 처리: Sink는 받은 원소를 바로 다음 Sink로", "단계마다 중간 컬렉션이 없고, 소스는 한 번만 훑어요"),
         ("단락: 단락 연산이 있으면 tryAdvance + 매번 취소 확인", "없으면 forEachRemaining 한 번에 다 쏟아요"),
         ("둑: sorted 같은 상태 있는 연산은 end()에서 쏟아냄", "그 앞에서는 원소를 전부 받아 메모리에 담아요"),
         ("플래그: SIZED·ORDERED·SORTED·DISTINCT…", "단계마다 바뀌고, 최종 연산과 일부 연산이 이걸 보고 건너뛰어요")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY9 + 90 + k * 70
    sm += a.rect(SX9 + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX9 + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX9 + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX9 + 84, yy + 22, h2, size=12, color=SUB)
a.add(sm, show=[9])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("11-12_pipeline.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")

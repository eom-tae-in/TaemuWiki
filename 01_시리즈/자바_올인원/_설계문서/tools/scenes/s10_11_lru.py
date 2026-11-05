"""10-11 LinkedHashMap — 해시 칸(찾기) + 이중 연결 사슬(순서), 접근 순서 모드와 removeEldestEntry로 LRU"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = " "
a = Anim(W, H, "LinkedHashMap과 LRU", "찾기는 해시 칸으로, 순서는 사슬로",
         "LinkedHashMap은 HashMap의 해시 칸에 엔트리를 넣으면서, 같은 엔트리들을 before·after 링크로 이은 이중 연결 사슬을 따로 유지해요. "
         "찾기는 해시 칸으로 O(1), 반복은 사슬을 따라 넣은 순서대로 해요. 이미 있는 키를 다시 넣어도 순서는 바뀌지 않아요. "
         "접근 순서 모드에서는 get한 엔트리를 사슬의 맨 뒤로 옮기고, removeEldestEntry가 true를 돌려주면 put 직후 사슬의 맨 앞(가장 오래 안 쓴 것)을 지워요. "
         "이 둘을 합치면 몇 줄짜리 LRU 캐시가 돼요.",
         scenes=[(2.8, "① put A·B·C — 해시 칸에도 넣고, 순서 사슬에도 이어요"),
                 (3.0, "② 반복은 사슬을 따라 — 넣은 순서 A, B, C"),
                 (2.8, "③ 있는 키를 다시 put — 값만 바뀌고 순서는 그대로"),
                 (3.2, "④ 접근 순서 모드: get(A) → A를 사슬 맨 뒤로"),
                 (3.4, "⑤ put(D) + removeEldestEntry(size > 3) → 맨 앞 B를 지워요"),
                 (3.4, "⑥ 최대 3개 LRU: A B C A D B E 를 차례로 쓰면"),
                 (3.4, "⑦ LinkedHashMap = HashMap + 순서 사슬")])

# ── 위: 해시 칸 8개 ─────────────────────────────────────────────────
BX, BY, BW = 40, 120, 88


def buckets(contents, hl=None, gone=None, title="해시 테이블 (그림은 칸 8개, 칸 번호는 설명용) — 찾기용"):
    out = a.rect(24, 64, 752, 150, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(40, 88, title, size=12.5, weight="700", color=SUB)
    for i in range(8):
        x = BX + i * (BW + 2)
        out += a.rect(x, BY - 14, BW, 82, C["gray"][1], "#D6D2C8", rx=4, sw=1)
        out += a.text(x + BW / 2, BY + 82, f"[{i}]", size=10, mono=True, anchor="middle", color=MUTED)
        if i in contents:
            k, v = contents[i]
            col = "yellow" if hl == k else ("red" if gone == k else "orange")
            out += a.rect(x + 8, BY + 4, BW - 16, 44, C[col][1], C[col][0], rx=6, sw=1.4, dash="4 3" if gone == k else None)
            out += a.text(x + BW / 2, BY + 24, k, size=14, mono=True, weight="700", anchor="middle", color=MUTED if gone == k else TEXT)
            out += a.text(x + BW / 2, BY + 41, v, size=10.5, mono=True, anchor="middle", color=SUB)
    return out


SLOT = {"A": 5, "B": 1, "C": 6, "D": 3, "E": 0}

# ── 아래: 순서 사슬 ───────────────────────────────────────────────────
CY = 268


def chain(keys, hl=None, gone=None, label="순서 사슬 (before ⇄ after) — 반복용", tail_note=""):
    out = a.rect(24, 228, 752, 120, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(40, 252, label, size=12.5, weight="700", color=SUB)
    x = 110
    out += a.text(48, CY + 30, "head", size=12, mono=True, weight="700", color=C["blue"][0])
    out += a.arrow(88, CY + 25, x - 4, CY + 25, color="blue", sw=1.4)
    for i, k in enumerate(keys):
        col = "yellow" if hl == k else ("red" if gone == k else "orange")
        out += a.rect(x, CY + 4, 70, 42, C[col][1], C[col][0], rx=6, sw=1.4, dash="4 3" if gone == k else None)
        out += a.text(x + 35, CY + 31, k, size=14, mono=True, weight="700", anchor="middle", color=MUTED if gone == k else TEXT)
        if i < len(keys) - 1:
            out += a.arrow(x + 72, CY + 18, x + 108, CY + 18, color="orange", sw=1.4)
            out += a.arrow(x + 108, CY + 34, x + 72, CY + 34, color="gray", sw=1.1, dash="3 3")
        x += 110
    out += a.arrow(x + 26, CY + 25, x - 36, CY + 25, color="blue", sw=1.4)
    out += a.text(x + 30, CY + 30, "tail", size=12, mono=True, weight="700", color=C["blue"][0])
    if tail_note:
        out += a.text(x + 70, CY + 30, tail_note, size=11.5, color=SUB)
    return out


def note(lines, color="gray"):
    line, fill = C[color]
    out = a.rect(24, 362, 752, 108, fill if color != "gray" else "#FFFFFF", line if color != "gray" else "#D6D2C8", rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(42, 392 + k * 26, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    return out


ABC = {SLOT["A"]: ("A", "1"), SLOT["B"]: ("B", "2"), SLOT["C"]: ("C", "3")}
# ①
a.add(buckets(ABC), show=[1])
a.add(chain(["A", "B", "C"]), show=[1])
a.add(note(["엔트리 하나가 두 구조에 동시에 들어가요", "해시 칸: hash(키)로 칸 번호 → get이 O(1)  /  순서 사슬: before·after 링크 → 넣은 순서 기억",
            "엔트리 = HashMap 노드(32B) + before·after 참조 = 40B"]), show=[1])

# ②
a.add(buckets(ABC, title="HashMap이라면 칸 번호 순서로 돌아요 — 이 그림이면 [1] B → [5] A → [6] C"), show=[2])
a.add(chain(["A", "B", "C"], label="LinkedHashMap은: 사슬 순서 A → B → C"), show=[2])
a.add(note(["반복(keySet·values·entrySet·forEach)은 사슬을 따라가요", "칸 배열 전체를 훑지 않으니 빈 칸이 많아도 원소 수만큼만 걸어요(O(n)).",
            "HashMap의 반복은 칸 순서라 넣은 순서와 무관하고, 리사이즈 때 바뀔 수 있어요."], "yellow"), show=[2])

# ③
ABC2 = dict(ABC); ABC2[SLOT["A"]] = ("A", "99")
a.add(buckets(ABC2, hl="A"), show=[3])
a.add(chain(["A", "B", "C"], hl="A"), show=[3])
a.add(note(["map.put(\"A\", 99) — 이미 있는 키: 값만 바꾸고 사슬은 그대로", "넣은 순서 모드에서는 '처음 넣은 때'가 순서를 정해요.",
            "맨 뒤로 보내고 싶으면 remove 후 put, 또는 21의 putLast(\"A\", 99)."]), show=[3])

# ④ access order
a.add(buckets(ABC, hl="A", title="new LinkedHashMap<>(16, 0.75f, true) — 접근 순서 모드"), show=[4])
a.add(chain(["B", "C", "A"], hl="A", tail_note="← 가장 최근"), show=[4])
a.add(note(["get(\"A\") → afterNodeAccess: A를 사슬 맨 뒤로 옮기고 modCount++", "해시 칸은 그대로, 사슬만 바뀌어요. 맨 앞(head)이 '가장 오래 안 쓴 것'이 돼요.",
            "그래서 이 모드에서는 get도 구조 변경 — 반복 중에 get하면 CME(10-04)."], "yellow"), show=[4])

# ⑤ eviction
BCAD = {SLOT["B"]: ("B", "2"), SLOT["C"]: ("C", "3"), SLOT["A"]: ("A", "1"), SLOT["D"]: ("D", "4")}
a.add(buckets(BCAD, hl="D", gone="B"), show=[5])
a.add(chain(["B", "C", "A", "D"], hl="D", gone="B"), show=[5])
a.add(note(["put(\"D\") 직후 afterNodeInsertion → removeEldestEntry(head = B)가 true", "size() > 3이라 B를 해시 칸과 사슬 양쪽에서 지워요 → 남은 순서 C, A, D",
            "protected boolean removeEldestEntry(Map.Entry e) { return size() > max; }  ← 이 한 줄이 LRU의 핵심"], "red"), show=[5])

# ⑥ LRU sequence
steps = [("A", "[A]"), ("B", "[A, B]"), ("C", "[A, B, C]"), ("A", "[B, C, A]"), ("D", "[C, A, D]"), ("B", "[A, D, B]"), ("E", "[D, B, E]")]
tb = a.rect(24, 64, 752, 284, "#FFFFFF", "#D6D2C8", rx=10)
tb += a.text(40, 92, "요청 → 캐시 상태 (왼쪽이 가장 오래 안 쓴 것)", size=12.5, weight="700", color=SUB)
for i, (req, st) in enumerate(steps):
    yy = 126 + i * 31
    hit = req == "A" and i == 3
    col = "green" if hit else ("red" if i in (4, 5, 6) else "orange")
    tb += a.rect(60, yy - 18, 44, 26, C[col][1], C[col][0], rx=6, sw=1.2) + a.text(82, yy, req, size=13, mono=True, weight="700", anchor="middle")
    tb += a.text(124, yy, st.replace(" ", NB), size=13, mono=True, weight="700")
    lab = "적중 → 맨 뒤로" if hit else ("없음 → 넣고, 맨 앞을 내보냄" if i in (4, 5, 6) else "없음 → 넣기")
    tb += a.text(330, yy, lab, size=12, color=C[col][0], weight="700")
a.add(tb, show=[6])
a.add(note(["실습 Lhm ④와 같은 결과예요", "D가 들어오며 B(가장 오래 안 씀)가, 다시 B가 들어오며 C가, E가 들어오며 A가 나가요.",
            "A는 4번째 요청에서 한 번 쓰였기 때문에 D보다 오래 살아남았어요."], "green"), show=[6])

# ⑦ summary
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("엔트리 = HashMap 노드 + before·after", "찾기는 해시 칸 O(1), 반복은 사슬 O(n)"),
         ("기본은 넣은 순서, 있는 키 다시 put은 순서 유지", "21의 putFirst·putLast로 위치를 정할 수도"),
         ("(cap, lf, true)면 접근 순서 — get이 맨 뒤로 옮김", "get도 구조 변경(modCount++) → 반복 중 get은 CME"),
         ("removeEldestEntry(eldest) 재정의 = 자동 제거", "return size() > max; 한 줄로 LRU"),
         ("스레드 안전하지 않음, 정책도 단순", "실무 캐시는 Caffeine 같은 전문 라이브러리")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-11_lru.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")

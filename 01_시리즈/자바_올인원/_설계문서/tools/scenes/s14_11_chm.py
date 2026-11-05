"""14-11 동시성 컬렉션 — HashMap의 붕괴부터 ConcurrentHashMap 8의 칸 단위 잠금, 크기 조정, CopyOnWrite까지"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "여럿이 함께 쓰는 해시 표", "ConcurrentHashMap · CopyOnWriteArrayList",
         "HashMap을 여러 스레드가 함께 쓰면 같은 칸에 동시에 넣은 값이 사라져요. Hashtable과 synchronizedMap은 표 전체를 자물쇠 하나로 잠가서 안전하지만 모두가 줄을 서요. "
         "자바 7의 ConcurrentHashMap은 표를 16개 구역(Segment)으로 나눠 구역마다 잠갔고, 자바 8부터는 빈 칸에는 CAS로 넣고 차 있는 칸은 그 칸의 첫 노드만 잠가요. 읽기는 잠그지 않아요. "
         "한 칸에 8개 넘게 몰리면 표가 64칸 이상일 때 레드블랙 트리로 바꾸고, 표를 키울 때는 여러 스레드가 구간을 나눠 함께 옮기며, 옮긴 칸에는 표지판(ForwardingNode)을 세워요. "
         "개수는 LongAdder처럼 칸에 나눠 세요. CopyOnWriteArrayList는 쓸 때마다 배열을 통째로 복사하고, 읽는 쪽은 잠금 없이 옛 배열을 봐요.",
         scenes=[(4.2, "① HashMap을 함께 쓰면: 같은 빈 칸에 동시에 넣은 값 하나가 사라져요"),
                 (3.8, "② Hashtable · synchronizedMap: 표 전체에 자물쇠 하나 — 모두 줄을 서요"),
                 (4.0, "③ 자바 7 ConcurrentHashMap: 16개 구역(Segment)마다 자물쇠"),
                 (4.8, "④ 자바 8+: 빈 칸은 CAS, 차 있는 칸은 그 칸만 잠금, 읽기는 잠금 없음"),
                 (4.4, "⑤ 한 칸에 너무 몰리면 트리로 — 단, 표가 작으면 먼저 표를 키워요"),
                 (4.6, "⑥ 표 키우기: 여러 스레드가 구간을 나눠 옮기고, 옮긴 칸엔 표지판"),
                 (4.0, "⑦ 개수 세기도 LongAdder처럼 — size()는 추정치"),
                 (4.8, "⑧ CopyOnWriteArrayList: 쓸 때 통째로 복사, 읽기는 옛 배열 그대로")])

ALL = list(range(1, 9))


def strip(code, show, size=12.4):
    line, fill = C["yellow"]
    a.add(a.rect(24, 56, 752, 38, fill, line, rx=8, sw=1.4) + a.text(38, 81, code.replace(" ", NB), size=size, mono=True, weight="700"), show=show)


def note(lines, show, color="gray", y=404):
    line, fill = C[color]
    out = a.rect(24, y, 752, 96, "#FFFFFF" if color == "gray" else fill, "#D6D2C8" if color == "gray" else line, rx=10, sw=1.3)
    for k, s in enumerate(lines):
        out += a.text(40, y + 26 + k * 24, s, size=12.5, color=TEXT if k == 0 else SUB, weight="700" if k == 0 else None)
    a.add(out, show=show)


def thread(cx, cy, name, show, color="blue", r=15):
    line, fill = C[color]
    a.add(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" stroke="{line}" stroke-width="2"/>'
          + a.text(cx, cy + 4, name, size=10.5, anchor="middle", weight="700", color=line), show=show)


def bins(x0, y, n, w, show, fills=None, labels=None, color="orange", h=34):
    out = ""
    for i in range(n):
        x = x0 + i * w
        col = (fills or {}).get(i, None)
        line, fill = C[col] if col else C["gray"]
        out += a.rect(x, y, w - 4, h, fill if col else "#FFFFFF", line, rx=5, sw=1.3)
        lab = (labels or {}).get(i, "")
        if lab:
            out += a.text(x + (w - 4) / 2, y + h / 2 + 4.5, lab, size=11, anchor="middle", weight="700", mono=True, color=line)
    a.add(out, show=show)


def node(x, y, s, color, show, w=60):
    line, fill = C[color]
    a.add(a.rect(x, y, w, 26, fill, line, rx=5, sw=1.3) + a.text(x + w / 2, y + 17.5, s, size=11, anchor="middle", mono=True, weight="700", color=line), show=show)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ── ① HashMap 붕괴 ──────────────────────────────────────────────────
a.add(a.text(48, 132, "HashMap의 표 (칸 16개 중 일부)", size=11.5, weight="700", color=MUTED), show=[1])
bins(48, 142, 10, 70, [1], fills={3: "red"}, labels={3: "[3]"})
thread(250, 230, "T1", [1]); thread(390, 230, "T2", [1], "purple")
a.add(a.arrow(250, 214, 268, 180, "blue") + a.arrow(390, 214, 300, 180, "purple"), show=[1])
a.add(a.text(48, 278, "T1: 칸[3]이 비었네 → 새 노드 K1을 놓자", size=12, color=C["blue"][0])
      + a.text(48, 300, "T2: 칸[3]이 비었네 → 새 노드 K2를 놓자  (둘 다 '비었다'를 봤어요)", size=12, color=C["purple"][0])
      + a.text(48, 322, "→ 나중에 쓴 쪽만 남고 K1은 사라짐. 표를 키우는 중이면 더 많이 꼬여요", size=12, weight="700", color=C["red"][0]), show=[1])
a.add(a.text(48, 356, "실측: 서로 다른 키 100만 개를 두 스레드가 나눠 put → 5번 중 찾을 수 없는 키 4만~42만 개", size=11.5, color=SUB)
      + a.text(48, 376, "size()가 1,000,000인데 4만 개를 못 찾은 회차도 — 숫자도 내용도 믿을 수 없어요", size=11.5, color=SUB), show=[1])

# ── ② 자물쇠 하나 ──────────────────────────────────────────────────
a.add(a.rect(44, 134, 712, 74, C["red"][1], C["red"][0], rx=10, sw=1.6), show=[2])
bins(60, 154, 10, 66, [2], fills={i: "gray" for i in range(10)})
a.add(a.text(400, 228, "🔒 표 전체에 자물쇠 하나 (모든 메서드가 synchronized)", size=12.5, anchor="middle", weight="700", color=C["red"][0]), show=[2])
for k in range(4):
    thread(330 + k * 46, 266, f"T{k + 1}", [2], "blue" if k == 0 else "gray")
a.add(a.text(400, 302, "T1이 칸[2]을 읽는 동안 T2~T4는 전혀 다른 칸이어도 기다려요", size=12, anchor="middle", color=SUB)
      + a.text(400, 330, "실측(스레드 4개, 읽기 90%): Hashtable 609만 · synchronizedMap 602만 연산/초", size=12, anchor="middle", weight="700")
      + a.text(400, 354, "그리고 '확인 후 넣기'처럼 메서드 두 번은 여전히 원자적이지 않아요", size=11.5, anchor="middle", color=SUB), show=[2])

# ── ③ 자바 7 Segment ───────────────────────────────────────────────
a.add(a.text(48, 132, "Segment[16] — 각 구역이 ReentrantLock을 상속한 작은 해시 표", size=11.5, weight="700", color=MUTED), show=[3])
for k in range(8):
    x = 48 + k * 88
    col = "blue" if k == 1 else "purple" if k == 5 else "gray"
    line, fill = C[col]
    a.add(a.rect(x, 144, 82, 70, fill if col != "gray" else "#FFFFFF", line, rx=8, sw=1.4)
          + a.text(x + 41, 166, f"Segment {k}", size=10.5, anchor="middle", weight="700", color=line)
          + a.text(x + 41, 186, "🔒 + 칸들", size=10.5, anchor="middle", color=SUB), show=[3])
thread(48 + 88 + 41, 246, "T1", [3]); thread(48 + 5 * 88 + 41, 246, "T2", [3], "purple")
a.add(a.text(400, 290, "다른 구역이면 동시에 쓸 수 있어요 — 최대 16명(concurrencyLevel)", size=12.5, anchor="middle", weight="700")
      + a.text(400, 314, "구역 수는 만들 때 정하면 끝: 키가 한 구역에 몰리면 다시 줄을 서요", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 336, "size()는 모든 구역을 몇 번 훑어 보고, 안 맞으면 16개를 다 잠그고 셌어요", size=11.5, anchor="middle", color=SUB)
      + a.text(400, 360, "JDK 25에도 Segment 클래스가 남아 있어요 — 직렬화 호환용, 쓰이지는 않아요", size=11.5, anchor="middle", color=MUTED), show=[3])

# ── ④ 자바 8+ ───────────────────────────────────────────────────────
a.add(a.text(48, 132, "Node[] table — 칸마다 따로", size=11.5, weight="700", color=MUTED), show=[4])
bins(48, 142, 10, 70, [4], fills={1: "green", 4: "blue", 7: "gray"}, labels={1: "CAS", 4: "🔒", 7: "읽기"})
node(48 + 4 * 70 + 3, 186, "K4", "blue", [4]); node(48 + 4 * 70 + 3, 218, "K9", "blue", [4])
a.add(a.arrow(48 + 4 * 70 + 33, 212, 48 + 4 * 70 + 33, 217, "gray", sw=1.2), show=[4])
thread(48 + 1 * 70 + 33, 270, "T1", [4], "green"); thread(48 + 4 * 70 + 33, 270, "T2", [4]); thread(48 + 7 * 70 + 33, 270, "T3", [4], "gray")
a.add(a.text(48, 312, "T1: 빈 칸 → casTabAt(null → 새 노드), 잠금 없음", size=11.8, color=C["green"][0], weight="700")
      + a.text(48, 334, "T2: 차 있는 칸 → synchronized (첫 노드) — 이 칸만 잠그고 목록 끝에 붙이기", size=11.8, color=C["blue"][0], weight="700")
      + a.text(48, 356, "T3: get은 잠그지 않음 — 칸을 acquire로 읽고, 노드의 val·next는 volatile", size=11.8, color=SUB, weight="700")
      + a.text(48, 380, "실측(스레드 4개, 읽기 90%): ConcurrentHashMap 2,717만 연산/초 — synchronizedMap의 4.5배", size=11.5, color=TEXT), show=[4])

# ── ⑤ 트리화 ───────────────────────────────────────────────────────
a.add(a.text(48, 132, "해시가 모두 같은 키를 하나씩 넣으면 (실측)", size=11.5, weight="700", color=MUTED), show=[5])
rows5 = [("7개", "표 16칸", "Node 목록", "gray"), ("8개", "표 16칸", "Node 목록 — 아직", "gray"),
         ("9개", "표 128칸", "목록이 8개를 넘었지만 표가 64칸 미만 → 표부터 키움", "orange"),
         ("10개", "표 128칸", "TreeBin — 레드블랙 트리로 바뀜 (찾기 O(n) → O(log n))", "green")]
for k, (n, t, d, col) in enumerate(rows5):
    y = 146 + k * 44
    line, fill = C[col]
    a.add(a.rect(48, y, 704, 36, fill, line, rx=7, sw=1.2)
          + a.text(64, y + 23, n, size=12.5, weight="700", color=line) + a.text(124, y + 23, t, size=12, mono=True, color=TEXT)
          + a.text(230, y + 23, d, size=12, color=TEXT), show=[5])
a.add(a.text(48, 340, "TREEIFY_THRESHOLD = 8 · MIN_TREEIFY_CAPACITY = 64 · UNTREEIFY_THRESHOLD = 6 (줄면 다시 목록으로)", size=11.5, mono=True, color=SUB)
      + a.text(48, 364, "트리는 키가 Comparable이면 비교로, 아니면 클래스 이름·주소 해시로 순서를 정해요", size=11.5, color=SUB), show=[5])

# ── ⑥ 크기 조정 ───────────────────────────────────────────────────
a.add(a.text(48, 132, "옛 표 (16칸 중 일부) — 뒤에서부터 구간(최소 16칸)씩 맡아 옮김", size=11.5, weight="700", color=MUTED), show=[6])
bins(48, 142, 10, 70, [6], fills={7: "purple", 8: "purple", 9: "purple", 4: "yellow"}, labels={7: "FWD", 8: "FWD", 9: "FWD", 4: "옮기는 중"})
a.add(a.text(48, 214, "새 표 (32칸 중 일부)", size=11.5, weight="700", color=MUTED), show=[6])
bins(48, 222, 20, 35, [6], fills={7: "green", 8: "green", 9: "green", 17: "green", 18: "green", 19: "green"}, h=26)
a.add(a.path_arrow("M 573 178 C 573 200, 330 200, 310 222", "purple", sw=1.6)
      + a.path_arrow("M 643 178 C 650 200, 660 205, 666 222", "purple", sw=1.6), show=[6])
a.add(a.text(48, 278, "한 칸의 노드는 새 표의 i 또는 i+16 두 곳으로 나뉘어 가요 (해시의 한 비트로 결정)", size=11.8, color=TEXT)
      + a.text(48, 302, "옮긴 칸에는 ForwardingNode(해시 MOVED = -1)를 세워요", size=11.8, weight="700", color=C["purple"][0])
      + a.text(48, 326, "· put이 표지판을 만나면 → helpTransfer: 기다리지 않고 옮기기를 거들어요", size=11.5, color=SUB)
      + a.text(48, 348, "· get이 표지판을 만나면 → 새 표에서 찾아요 (읽기는 크기 조정 중에도 안 멈춰요)", size=11.5, color=SUB)
      + a.text(48, 372, "실측: 빈 맵에 차례로 put → 1개에서 16칸 생성, 12·24·48·96·192개에서 두 배 (부하율 0.75)", size=11.5, color=SUB), show=[6])

# ── ⑦ 개수 세기 ───────────────────────────────────────────────────
t7 = a.rect(48, 144, 140, 56, "#FFFFFF", C["orange"][0], rx=9, sw=1.6) + a.text(118, 164, "baseCount", size=11.5, anchor="middle", color=MUTED, mono=True) + a.text(118, 189, "1,443", size=16, anchor="middle", weight="700", mono=True, color=C["orange"][0])
for k, v in enumerate(["399,6xx", "399,9xx"]):
    x = 220 + k * 160
    t7 += a.rect(x, 144, 140, 56, C["orange"][1], C["orange"][0], rx=9, sw=1.6) + a.text(x + 70, 164, f"counterCells[{k}]", size=11.5, anchor="middle", color=MUTED, mono=True) + a.text(x + 70, 189, v, size=15, anchor="middle", weight="700", mono=True, color=C["orange"][0])
t7 += a.text(560, 168, "size() = base + Σ cells", size=12.5, weight="700", mono=True) + a.text(560, 190, "= 801,000", size=12.5, mono=True, color=SUB)
a.add(t7, show=[7])
a.add(a.text(48, 240, "실측: 한 스레드로 1,000개 → baseCount 1000, counterCells 없음", size=12, color=TEXT)
      + a.text(48, 262, "스레드 8개가 80만 개 더 → baseCount 1,443 · counterCells 2칸 · size() 801,000", size=12, color=TEXT)
      + a.text(48, 296, "다른 스레드가 넣고 빼는 동안 size()를 10만 번 → 801000 또는 801001", size=12, weight="700")
      + a.text(48, 320, "size()는 '지금 이 순간'이 아니라 그 무렵의 추정치 — 21억을 넘으면 mappingCount()", size=11.5, color=SUB)
      + a.text(48, 344, "(셀 값은 예시 — 실측은 baseCount와 칸 수, 합계)", size=11, color=MUTED), show=[7])

# ── ⑧ CopyOnWrite ─────────────────────────────────────────────────
a.add(a.text(48, 132, "volatile Object[] array", size=11.5, weight="700", mono=True, color=MUTED), show=[8])
for k, v in enumerate(["L1", "L2", "L3"]):
    node(48 + k * 64, 144, v, "gray", [8])
a.add(a.text(48, 192, "읽는 스레드들: 이 배열을 잠금 없이 끝까지 돎", size=11.5, color=SUB), show=[8])
for k, v in enumerate(["L1", "L2", "L3", "L4"]):
    node(360 + k * 64, 144, v, "green" if k == 3 else "orange", [8])
a.add(a.text(360, 192, "add(L4): 잠금 → 길이+1로 복사 → 끝에 넣고 → 참조 교체", size=11.5, color=C["green"][0], weight="700"), show=[8])
a.add(a.arrow(250, 157, 352, 157, "green", sw=1.6), show=[8])
a.add(a.text(48, 236, "반복자는 만들 때의 배열을 들고 있어요 → 그 뒤 4 추가·1 삭제해도 반복자는 [1, 2, 3] (실측)", size=11.8, color=TEXT)
      + a.text(48, 258, "그래서 ConcurrentModificationException이 없고, iterator().remove()는 지원 안 함", size=11.5, color=SUB)
      + a.text(48, 292, "실측 쓰기: add 5만 번 — CopyOnWriteArrayList 884 ms · synchronizedList 1.9 ms (465배)", size=12, weight="700", color=C["red"][0])
      + a.text(48, 316, "실측 읽기: 리스너 100개 목록 전체 돌기 — COW 134만 번/초 · synchronizedList(반복 잠금) 67만 번/초", size=12, weight="700", color=C["green"][0])
      + a.text(48, 344, "→ 읽기가 압도적이고 쓰기가 드문 작은 목록(리스너, 설정, 라우팅 표)에만", size=11.8, color=SUB), show=[8])

strip("map.put(k, v)  // HashMap — 동기화 없음", [1])
strip("Collections.synchronizedMap(new HashMap<>())   ≈   new Hashtable<>()", [2])
strip("final Segment<K,V>[] segments;   // static final class Segment extends ReentrantLock (자바 7)", [3], size=11.6)
strip("if (빈 칸) casTabAt(tab, i, null, node);  else synchronized (f) { … }", [4])
strip("if (binCount >= TREEIFY_THRESHOLD) treeifyBin(tab, i);   // 표 < 64면 tryPresize", [5], size=11.8)
strip("transfer(tab, nextTab) · new ForwardingNode<>(nextTab) · helpTransfer", [6])
strip("addCount(1L, binCount)  →  baseCount CAS, 실패하면 CounterCell[]", [7])
strip("synchronized (lock) { es = Arrays.copyOf(es, len + 1); es[len] = e; setArray(es); }", [8], size=11.6)

note(["HashMap은 '한 스레드만 쓴다'는 가정으로 만든 자료구조예요",
      "두 스레드가 같은 빈 칸을 동시에 보면 하나가 덮어써요 — 예외도 없이 조용히",
      "자바 7까지는 크기 조정 중 연결 리스트가 고리가 되어 get이 무한 루프에 빠지기도 했어요"], [1], color="red")
note(["메서드마다 synchronized — 맞지만 느리고, 읽기끼리도 서로 막아요",
      "get → put 두 번 부르는 사이는 여전히 열려 있어서 직접 감싸 잠가야 해요",
      "반복할 때도 synchronized (map) { … }으로 직접 감싸야 해요(문서에 명시)"], [2], color="red")
note(["표를 미리 여러 구역으로 나눠 '자물쇠 줄무늬'(lock striping)를 쳤어요",
      "읽기는 대부분 잠금 없이 volatile로, 쓰기는 그 구역만 잠갔어요",
      "구역 수가 고정이고 구역마다 표가 따로라 메모리도 더 들었어요"], [3])
note(["자물쇠의 단위가 '구역'에서 '칸'으로 작아졌어요 — 칸 수만큼 동시에 쓸 수 있어요",
      "빈 칸은 CAS 한 번, 다툼이 있는 칸만 그 칸의 첫 노드로 synchronized",
      "get은 잠금이 전혀 없어요 — 읽기가 많은 곳에서 특히 빨라요"], [4], color="green")
note(["나쁜 hashCode나 해시 충돌 공격으로 한 칸에 몰려도 찾기가 O(log n)에 머물러요",
      "표가 작을 땐 몰림이 우연일 가능성이 커서, 트리로 바꾸기 전에 표부터 키워요",
      "HashMap(자바 8+)도 같은 규칙이에요"], [5], color="green")
note(["크기 조정은 한 스레드의 일이 아니라 모두의 일이에요 — 도착한 스레드가 구간을 나눠 맡아요",
      "옮기는 칸은 그 칸의 첫 노드를 잠그고 옮기니, 다른 칸의 쓰기는 계속돼요",
      "sizeCtl 하나로 '초기화 중 / 몇 명이 옮기는 중 / 다음 확장 기준'을 다 표현해요"], [6], color="purple")
note(["개수 필드 하나를 모두가 고치면 그게 병목이 돼요 — 그래서 LongAdder와 같은 칸 나누기",
      "CounterCell에도 @Contended가 붙어 있어요(거짓 공유 방지)",
      "size()로 '비었으면 넣기' 같은 판단을 하지 마세요 — 그 사이 바뀌어요"], [7], color="orange")
note(["쓸 때마다 O(n) 복사 + 쓰레기 — 쓰기가 잦거나 목록이 크면 재앙이에요",
      "읽기는 잠금도 복사도 없고, 반복 중 변경 걱정이 없어요",
      "CopyOnWriteArraySet도 같은 원리(내부가 CopyOnWriteArrayList)"], [8], color="yellow")

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "14-11_chm.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print(out, len(a.render().encode()), "bytes")

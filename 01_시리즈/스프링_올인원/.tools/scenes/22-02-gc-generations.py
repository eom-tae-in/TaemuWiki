from anim import Scene

S = Scene(
    "세대별 GC: Eden에서 태어나 살아남은 것만 Old로",
    "새 객체는 모두 Eden에서 태어난다. Eden이 차면 GC가 잠깐 멈추고 아직 쓰이는 객체만 Survivor로 옮긴 뒤 Eden을 통째로 비운다. "
    "여러 번 살아남아 나이 15가 된 객체는 Old로 승격된다. Old의 쓰레기는 따로 모아 치우고, 누군가 계속 붙잡고 있어 치울 게 없으면 OutOfMemoryError가 난다.",
    [(3.0, "① 새 객체는 모두 Eden에서 태어나요"),
     (3.4, "② Eden이 차면 잠깐 멈추고, 아직 쓰이는 것을 찾아요 (초록)"),
     (3.6, "③ 쓰이는 것만 Survivor로 옮기고, Eden은 통째로 비워요"),
     (3.6, "④ 다음 GC에도 살아남으면 옆 Survivor로. 나이를 한 살 먹어요"),
     (3.4, "⑤ 나이 15가 되면 Old로 이사해요. 이걸 승격이라고 해요"),
     (3.4, "⑥ Old도 차면 그 안의 쓰레기를 찾아 치워요"),
     (3.8, "⑦ 모두가 붙잡혀 있으면 치울 게 없어요. OutOfMemoryError!")],
    h=470, head="대부분은 금방 버려지고, 몇 개만 오래 살아요")

S.panel(20, 78, 480, 250, "Young (젊은 구역)")
S.panel(530, 78, 250, 250, "Old (오래된 구역)")
S.box(38, 112, 220, 198, "", None, "flow")
S.text(148, 134, "Eden", 15, "flow", bold=True)
S.box(290, 112, 192, 92, "", None, "aux")
S.text(386, 134, "Survivor 0", 14, "aux", bold=True)
S.box(290, 218, 192, 92, "", None, "aux")
S.text(386, 240, "Survivor 1", 14, "aux", bold=True)

SLOT = [(52, 150), (102, 150), (152, 150), (202, 150), (52, 204), (102, 204), (152, 204), (202, 204)]
LIVE = {2: "풀", 5: "주문"}
for i, (x, y) in enumerate(SLOT):
    name = LIVE.get(i, "임시")
    S.box(x, y, 42, 42, name, None, "flow", on=(1, 1), size=12)
    S.box(x, y, 42, 42, name, None, "ok" if i in LIVE else "bad", on=(2, 2), size=12, dash=i not in LIVE)
S.text(148, 284, "멈춤! (stop-the-world)", 13, "bad", bold=True, on=(2, 2))

# ③ 살아남은 둘만 Survivor 0으로
S.dot([(173, 171), (326, 170)], 3, "ok", "풀 1살", start=0.05, end=0.5)
S.dot([(123, 225), (436, 170)], 3, "ok", "주문 1살", start=0.2, end=0.65)
S.text(148, 220, "텅 비었어요", 14, "flow", bold=True, on=(3, 3))
S.box(304, 146, 76, 46, "풀", "1살", "ok", on=(4, 4), size=13)
S.box(394, 146, 76, 46, "주문", "다 끝남", "bad", on=(4, 4), size=13, dash=True)

# ④ 다음 GC
for i, (x, y) in enumerate(SLOT):
    S.box(x, y, 42, 42, "임시", None, "bad", on=(4, 4), size=12, dash=True)
S.dot([(342, 169), (342, 274)], 4, "ok", "풀 2살", start=0.35, end=0.8)

# ⑤ 승격
S.box(304, 252, 76, 46, "풀", "15살", "ok", on=(5, 5), size=13)
S.dot([(382, 275), (508, 275), (508, 171), (580, 171)], 5, "ok", "풀 승격", start=0.3, end=0.85)
S.text(148, 220, "GC를 열다섯 번\n지나는 동안", 14, "flow", bold=True, on=(5, 5))

# ⑥ Old 청소
OLD = [(548, 124), (624, 124), (700, 124), (548, 186), (624, 186), (700, 186), (548, 248), (624, 248), (700, 248)]
KEEP = {0: "풀", 4: "메뉴", 8: "설정"}
for i, (x, y) in enumerate(OLD):
    S.box(x, y, 64, 50, KEEP.get(i, "옛 세션"), None, "ok" if i in KEEP else "bad", on=(6, 6), size=13, dash=i not in KEEP)
S.text(260, 366, "빨간 것만 치우면 자리가 생겨요", 15, "ok", bold=True, on=(6, 6))

# ⑦ 누수
for i, (x, y) in enumerate(OLD):
    S.box(x, y, 64, 50, KEEP.get(i, "기록"), None, "warn" if i not in KEEP else "ok", on=(7, 7), size=13)
S.box(300, 344, 200, 56, "static List", "아무도 안 비워요", "warn", on=(7, 7), mono=True, size=15)
S.arrow(502, 372, 640, 332, "warn", "아직 쓰는 중!", on=(7, 7), ly=374, lx=618)
S.box(38, 344, 230, 56, "OutOfMemoryError", "Java heap space", "bad", on=(7, 7), mono=True, size=15)
S.arrow(298, 372, 272, 372, "bad", on=(7, 7))

"""16-09 ZGC — 옮기기까지 동시에: 컬러 포인터, 읽기 장벽, 자가 치유, 주기, 실측, 대가, 세대"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "포인터에 색을 칠해 옮기기까지 동시에", "ZGC · Colored Pointers · Load Barrier",
         "G1은 표시는 동시에 하지만 객체를 옮기는 일은 멈춘 채 해요. ZGC는 참조 64비트 중 아래 16비트에 색(메타데이터)을 칠해 두고, 참조를 읽을 때마다 JIT이 끼워 넣은 읽기 장벽이 색을 확인해요. "
         "색이 지금의 좋은 색이 아니면 느린 길로 가서 객체가 옮겨졌는지 전달 표를 보고 새 주소로 고친 뒤 필드에 다시 써 둬요. 이것이 자가 치유예요. 그래서 GC가 객체를 옮기는 동안에도 프로그램이 계속 돌 수 있어요. "
         "실측으로 살아 있는 노드를 400만에서 4,000만 개로 늘려도 ZGC의 가장 긴 멈춤은 0.02 ms 안팎이었어요. 대가로 압축 참조를 못 써서 객체가 커지고(24 → 32바이트), 읽기마다 장벽 비용이 들고, 힙이 빠듯하면 할당 지연이 생겨요.",
         scenes=[(4.6, "① G1의 남은 숙제: 옮기기는 멈춘 채"),
                 (4.8, "② 컬러 포인터: 참조 64비트에 색 칠하기"),
                 (4.8, "③ 읽기 장벽: 읽을 때마다 색 확인"),
                 (5.2, "④ 동시 재배치와 자가 치유"),
                 (4.8, "⑤ ZGC 한 주기: 멈춤은 경계에서만"),
                 (4.8, "⑥ 실측: 살아 있는 양과 멈춤"),
                 (5.0, "⑦ 대가: 큰 참조 · 장벽 · 할당 지연"),
                 (4.6, "⑧ 세대별 ZGC로")])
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


def mono(x, y, s, size=11, color=TEXT, weight=None, anchor="start"):
    return a.text(x, y, s.replace(" ", NB), size=size, mono=True, color=color, weight=weight, anchor=anchor)


a.add(a.panel(24, 104, 752, 290), show=ALL)

# ① G1의 숙제
B1 = [("G1 젊은·혼합 GC", "표시는 동시 · 옮기기(대피)는 STW", "옮길 살아 있는 양만큼 멈춤", "orange"),
      ("ZGC", "표시도 동시 · 옮기기도 동시", "멈춤은 루트 몇 개만 — 힙 크기와 무관", "green")]
for k, (nm, d1, d2, col) in enumerate(B1):
    y = 132 + k * 96
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 82, fill, line, rx=8, sw=1.4) + a.text(70, y + 30, nm, size=14, weight="700", color=line)
          + a.text(260, y + 30, d1, size=12, weight="700", color=TEXT) + a.text(260, y + 56, d2, size=11.5, color=SUB), show=[1])
a.add(a.text(52, 344, "문제: 프로그램이 도는 중에 객체를 옮기면, 누군가 쥐고 있던 '옛 주소'로 읽거나 쓰게 돼요", size=11.5, weight="700", color=C["red"][0])
      + a.text(52, 368, "→ 모든 참조를 고칠 때까지 기다리면 STW. ZGC는 '읽는 순간' 고쳐요", size=11.3, color=SUB), show=[1])
strip("멈춤의 마지막 큰 덩어리 = 객체 옮기기(압축) — 이것까지 동시에", [1])
note(["16-05의 동시 표시로 '찾기'는 프로그램과 함께 할 수 있었어요. 남은 건 '옮기기'예요.",
      "G1은 혼합 GC에서 늙은 리전을 조금씩 옮기지만, 그 순간에는 멈춰요. 살아 있는 게 많으면 멈춤도 길어요.",
      "ZGC(JDK 15 정식)는 이 옮기기를 프로그램과 동시에 해요. 비결이 컬러 포인터와 읽기 장벽이에요."], [1])

# ② 컬러 포인터
BITS = [("주소(힙 시작 비트 + 오프셋)", 52, 456, "blue"), ("RRRR", 508, 64, "red"), ("MM", 572, 32, "purple"), ("mm", 604, 32, "purple"), ("FF", 636, 32, "gray"), ("rr", 668, 32, "orange"), ("0000", 700, 48, "gray")]
for nm, x, w, col in BITS:
    line, fill = C[col]
    a.add(a.rect(x, 150, w, 44, fill, line, rx=4, sw=1.4) + mono(x + w / 2, 177, nm, size=11.5 if len(nm) < 6 else 11, anchor="middle", weight="700", color=line), show=[2])
a.add(a.text(52, 140, "힙 안에 저장된 참조 하나(64비트, JDK 25 세대별 ZGC) — 아래 16비트가 '색'", size=11.3, weight="700", color=TEXT)
      + a.text(540, 214, "↑ 읽기 장벽이 보는 비트", size=10.5, anchor="middle", color=C["red"][0]), show=[2])
R2 = [("RRRR 다시 매핑됨(Remapped)", "이 참조가 '옮긴 뒤 주소'로 고쳐졌나 — 읽기 장벽"), ("MM · mm 표시됨(Marked)", "늙은·젊은 표시 주기에서 이 참조를 표시했나 — 표시 장벽"),
      ("FF 종료 대상(Finalizable)", "finalize 대상으로만 닿는 객체 표시(16-12)"), ("rr 기억됨(Remembered)", "늙은 → 젊은 참조로 기록했나 — 쓰기 장벽(16-05)")]
for k, (nm, d) in enumerate(R2):
    y = 236 + k * 26
    a.add(a.text(52, y + 14, nm, size=11.2, weight="700", color=TEXT) + a.text(290, y + 14, d, size=11, color=SUB), show=[2])
a.add(a.text(52, 362, "레지스터로 읽어 올 때는 색을 떼어 낸 '맨 주소'로 바꿔 써요 — 색은 힙 속 필드에만 있어요", size=11, color=MUTED)
      + a.text(52, 384, "옛 ZGC(21까지 기본)는 위쪽 비트에 색을 칠하고 힙을 가상 주소 3곳에 겹쳐 매핑했어요", size=11, color=MUTED), show=[2])
strip("컬러 포인터: 참조 자체에 GC 상태를 적어 둠 — 객체를 들여다보지 않고도 판단", [2])
note(["64비트 주소 공간은 넓어서, 힙 주소를 쓰고도 비트가 남아요. ZGC는 그 자리에 '이 참조는 어느 GC 단계까지 처리됐나'를 적어요.",
      "GC가 단계를 넘어갈 때 '지금 좋은 색'만 바꾸면, 힙 전체의 참조가 한꺼번에 '확인 필요' 상태가 돼요. 하나하나 고칠 필요가 없어요.",
      "대가: 참조가 8바이트여야 해서 압축 참조(4바이트, 15-14)를 못 써요."], [2], "purple")

# ③ 읽기 장벽
a.add(a.rect(52, 128, 696, 64, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + mono(66, 152, "Order o = cart.order;          // 자바 코드", size=11.5)
      + mono(66, 176, "→ 읽은 값의 색이 '좋은 색'인가?   좋으면 색만 떼고 그대로 사용 (빠른 길)", size=11.2, color=C["green"][0], weight="700"), show=[3])
a.add(a.rect(52, 204, 330, 120, C["green"][1], C["green"][0], rx=8, sw=1.3) + a.text(68, 230, "빠른 길 (거의 항상)", size=12.5, weight="700", color=C["green"][0])
      + a.text(68, 256, "x86: 시프트 한 번 + 조건 분기", size=11.3, color=SUB) + a.text(68, 280, "색 확인과 색 떼기를 한 명령어로", size=11.3, color=SUB)
      + a.text(68, 304, "실측 읽기 1번: ZGC 0.61 ns vs G1 0.49 ns", size=11.3, weight="700", color=TEXT), show=[3])
a.add(a.rect(400, 204, 348, 120, C["red"][1], C["red"][0], rx=8, sw=1.3) + a.text(416, 230, "느린 길 (색이 나쁠 때)", size=12.5, weight="700", color=C["red"][0])
      + a.text(416, 256, "표시 중이면: 이 객체를 표시 작업에 넘김", size=11.3, color=SUB) + a.text(416, 280, "옮기는 중이면: 새 주소를 찾고(없으면 직접 복사)", size=11.3, color=SUB)
      + a.text(416, 304, "→ 좋은 색의 새 참조를 필드에 다시 씀", size=11.3, weight="700", color=TEXT), show=[3])
a.add(a.text(52, 350, "장벽은 '힙에서 참조를 읽을 때'만 — 지역 변수끼리 주고받기, int 읽기에는 없음", size=11.2, color=SUB)
      + a.text(52, 374, "쓰기 장벽(store barrier)도 있어요: 세대별 ZGC는 참조를 쓸 때 색을 칠하고 늙은→젊은 참조를 기록해요", size=11, color=MUTED), show=[3])
strip("읽기 장벽(load barrier): 힙에서 참조를 읽을 때마다 색을 확인", [3])
note(["16-05의 장벽은 '쓸 때' 붙었어요. ZGC의 핵심은 '읽을 때' 붙는 장벽이에요. 읽기가 쓰기보다 훨씬 많아서 비용이 커요.",
      "그래서 빠른 길을 극단적으로 짧게 만들었어요. 대부분의 읽기는 색이 이미 좋아서 시프트 한 번으로 끝나요.",
      "느린 길에서 고친 참조를 필드에 다시 써 두니, 같은 필드를 다음에 읽을 땐 빠른 길이에요(자가 치유)."], [3], "green")

# ④ 동시 재배치와 자가 치유
PG = [("페이지 A (비우는 중)", 52, "orange"), ("페이지 B (새 자리)", 430, "green")]
for nm, x, col in PG:
    line, fill = C[col]
    a.add(a.rect(x, 136, 318, 108, fill, line, rx=8, sw=1.3) + a.text(x + 12, 156, nm, size=11.5, weight="700", color=line), show=[4])
for k in range(4):
    x = 70 + k * 72
    lab = ["x", "y", "", "z"][k]
    if lab:
        a.add(a.rect(x, 170, 56, 34, "#FFFFFF" if k != 0 else C["gray"][1], C["orange"][0], rx=5, sw=1.2, dash="4 3" if k == 0 else None)
              + a.text(x + 28, 192, lab + ("(옛)" if k == 0 else ""), size=11.5, anchor="middle", weight="700", color=C["orange"][0]), show=[4])
a.add(a.rect(448, 170, 56, 34, "#FFFFFF", C["green"][0], rx=5, sw=1.6) + a.text(476, 192, "x", size=11.5, anchor="middle", weight="700", color=C["green"][0]), show=[4])
a.add(a.path_arrow("M 126 186 Q 290 120 446 186", "green", sw=1.6, dash="5 3") + a.text(290, 128, "GC 스레드가 x를 복사", size=10.5, anchor="middle", color=C["green"][0]), show=[4])
a.add(a.rect(560, 170, 170, 64, "#FFFFFF", C["gray"][0], rx=5, sw=1.1) + a.text(570, 188, "전달 표 (페이지 밖에 둠)", size=10.5, weight="700", color=TEXT)
      + mono(570, 208, "A+0 → B+0  (x)", size=10.5) + mono(570, 226, "A+72 → (아직)", size=10.5, color=MUTED), show=[4])
a.add(a.rect(52, 256, 318, 40, "#FFFFFF", C["blue"][0], rx=6, sw=1.3) + mono(64, 281, "cart.order = A+0 [나쁜 색]", size=11.2, weight="700", color=C["blue"][0]), show=[4])
a.add(a.arrow(370, 276, 428, 276, "red", sw=1.6) + a.rect(430, 256, 318, 40, C["green"][1], C["green"][0], rx=6, sw=1.3) + mono(442, 281, "cart.order = B+0 [좋은 색]", size=11.2, weight="700", color=C["green"][0]), show=[4])
a.add(a.text(399, 316, "읽기 장벽이 고쳐 씀", size=10.5, anchor="middle", color=C["red"][0], weight="700")
      + a.text(52, 344, "프로그램이 cart.order를 읽는 순간 → 색이 나쁨 → 전달 표에서 B+0 확인 → 필드를 B+0[좋은 색]으로 고침", size=11.2, weight="700", color=TEXT)
      + a.text(52, 366, "아직 안 옮긴 y를 프로그램이 먼저 만나면? → 프로그램 스레드가 직접 복사하고 전달 표에 등록(경쟁은 CAS로 한 쪽만)", size=11, color=SUB)
      + a.text(52, 386, "페이지 A의 살아 있는 것이 다 옮겨지면 페이지 A를 통째로 반납 — 전달 표는 모든 참조가 고쳐질 때까지 유지", size=11, color=MUTED), show=[4])
strip("동시 재배치: GC와 프로그램이 함께 옮기고, 옛 참조는 읽힐 때 고쳐짐", [4])
note(["'모든 참조를 지금 당장 고친다' 대신 '읽힐 때 고친다'예요. 안 읽히는 참조는 다음 표시 주기에 GC가 지나가며 고쳐요.",
      "그래서 옮기기를 위한 멈춤은 '루트(스레드 스택 등)를 고치는 짧은 순간'뿐이에요. 그마저 JDK 16부터 스택도 동시에 처리해요.",
      "전달 표를 페이지 밖에 두니, 페이지 A는 살아 있는 것을 다 옮기는 즉시 재사용할 수 있어요."], [4], "green")

# ⑤ 주기
SEGS = [(60, 8, "red", None), (76, 300, "green", "동시 표시(늙은 세대) 507 ms"), (384, 8, "red", None), (400, 130, "green", "재배치 집합 고르기"), (538, 8, "red", None), (554, 190, "green", "동시 재배치")]
for x, w, col, lab in SEGS:
    line, fill = C[col]
    a.add(a.rect(x, 150, w, 40, fill, line, rx=3, sw=1.4) + (a.text(x + w / 2, 175, lab, size=11, anchor="middle", weight="700", color=line) if lab else ""), show=[5])
rl = C["red"][0]
a.add(a.text(60, 208, "▲ Pause Mark Start 0.005 ms", size=10.5, weight="700", color=rl) + a.text(388, 226, "▲ Pause Mark End 0.015 ms", size=10.5, anchor="middle", weight="700", color=rl)
      + a.text(542, 244, "▲ Pause Relocate Start 0.011 ms", size=10.5, weight="700", color=rl), show=[5])
a.add(a.text(60, 140, "노드 1,600만 개 · 힙 3 GiB · Major 주기 한 번의 gc+phases 로그 (실측)", size=11.2, weight="700", color=TEXT)
      + a.text(60, 272, "빨간 칸(멈춤) 3번: 0.005 · 0.015 · 0.011 ms — 모두 수 µs", size=11.5, weight="700", color=C["red"][0])
      + a.text(60, 292, "초록 칸(동시): 표시 507 ms, 재배치 집합 고르기, 재배치 — 그동안 프로그램은 계속 돎", size=11.2, color=SUB)
      + a.text(60, 316, "각 멈춤이 하는 일: 표시 시작(루트 몇 개) · 표시 끝 확인 · 재배치 시작(루트 몇 개 고치기)", size=11.2, color=SUB)
      + a.text(60, 340, "세대별 ZGC는 Y:(젊은)과 O:(늙은) 주기가 따로, 또는 Major에서 함께 돌아요", size=11, color=MUTED), show=[5])
strip("ZGC 주기 = 멈춤 3번(각 µs) + 나머지 전부 동시", [5])
note(["멈춤의 길이가 힙 크기나 살아 있는 양에 비례하지 않아요. 멈춤 동안 하는 일이 '루트 몇 개'뿐이기 때문이에요.",
      "대신 동시 단계가 끝나기 전에 메모리가 바닥나면 프로그램 스레드가 할당하다 멈춰 기다려요(할당 지연, ⑦).",
      "ZGC는 힙을 2 MiB(작은 페이지)·중간·큰 페이지로 나눠 써요. G1의 리전과 비슷한 단위예요."], [5], "green")

# ⑥ 실측 멈춤
M6 = [("노드 400만", 2.688, 0.022), ("노드 1,600만", 3.494, 0.021), ("노드 4,000만", 2.822, 0.019)]
a.add(a.text(52, 130, "노드를 만들어 쥔 뒤 쓰레기를 4초 만드는 동안의 가장 긴 멈춤 · 힙 3 GiB (실측)", size=11.3, weight="700", color=TEXT), show=[6])
for k, (nm, g1, z) in enumerate(M6):
    y = 148 + k * 62
    a.add(a.text(140, y + 22, nm, size=11.5, anchor="end", weight="700", color=TEXT)
          + a.rect(152, y + 6, g1 / 3.6 * 420, 20, C["orange"][1], C["orange"][0], rx=3, sw=1.2) + a.text(158 + g1 / 3.6 * 420, y + 21, f"G1 {g1:.2f} ms", size=11, weight="700", color=C["orange"][0])
          + a.rect(152, y + 30, 3, 20, C["green"][1], C["green"][0], rx=1, sw=1.2) + a.text(162, y + 45, f"ZGC {z:.3f} ms", size=11, weight="700", color=C["green"][0]), show=[6])
a.add(a.text(52, 350, "ZGC의 멈춤은 약 0.02 ms로 G1의 1/100 이하 — 살아 있는 객체가 10배가 돼도 그대로", size=11.5, weight="700", color=TEXT)
      + a.text(52, 374, "(이 구간의 G1은 젊은 GC만 돌아서 짧았어요. 혼합·전체 GC는 살아 있는 양에 따라 길어져요 — 16-07, 16-08)", size=10.8, color=SUB), show=[6])
strip("멈춤이 '살아 있는 양'에서 분리됨 — ZGC의 목표: 1 ms 아래, 힙 크기와 무관", [6])
note(["지연 시간이 중요한 서비스(주문, 결제, 게임, 거래)에서 ZGC를 고르는 이유예요. 테라바이트 힙에서도 멈춤이 같아요.",
      "다만 '멈춤'만 짧을 뿐, GC가 쓰는 CPU는 없어지지 않아요. 동시 GC 스레드가 프로그램과 CPU를 나눠 써요.",
      "그래서 처리량(전체 작업 시간)은 Parallel·G1이 앞설 때가 많아요(16-10의 선택 가이드)."], [6], "green")

# ⑦ 대가
C7 = [("압축 참조 없음", "Object[1,000만] G1 39.1 → ZGC 76.0 MiB · 참조 1개+long 객체 24 → 32.5 바이트", "orange"),
      ("읽기 장벽", "참조 읽기 1번: Epsilon 0.50 · G1 0.49 · ZGC 0.61 · Shenandoah 0.64 ns", "orange"),
      ("할당 지연(Allocation Stall)", "살아 있는 약 380 MiB · 힙 600 MiB → 4초에 30번, 최대 5.4 ms / 힙 1 GiB → 0번", "red"),
      ("가상 주소 공간", "힙 4 GiB에 VmSize 66 GiB(16배 예약) · 옛 ZGC(21, 세대 없음)는 202 GiB", "gray")]
for k, (nm, d, col) in enumerate(C7):
    y = 128 + k * 64
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 54, fill, line, rx=7, sw=1.3) + a.text(66, y + 22, nm, size=12, weight="700", color=line) + a.text(66, y + 43, d, size=11, color=SUB), show=[7])
strip("공짜는 없다 — 메모리 · 읽기 비용 · 여유 힙", [7])
note(["할당 지연은 ZGC의 '실패 모드'예요. 동시 GC가 할당을 못 따라가면 할당하는 스레드를 잠깐 세워요. 로그의 Allocation Stall을 보세요.",
      "해결은 여유예요: 힙을 늘리거나(-Xmx), SoftMaxHeapSize로 평소 목표를 낮게 두거나, GC 스레드를 늘리기.",
      "가상 주소 예약은 실제 메모리가 아니에요(RSS와 별개). 다만 ulimit -v가 걸린 환경에서는 시작이 실패할 수 있어요."], [7], "red")

# ⑧ 세대
T8 = [("11", "실험 기능으로 등장(리눅스 x64)", "JEP 333"), ("15", "정식 기능", "JEP 377"), ("16", "스레드 스택 동시 처리 → 멈춤 µs대", "JEP 376"),
      ("21", "세대별 ZGC(-XX:+ZGenerational)", "JEP 439"), ("23", "세대별이 기본", "JEP 474"), ("24", "세대 없는 모드 제거 · ZGenerational 옵션 무시", "JEP 490")]
for k, (v, d, j) in enumerate(T8):
    y = 128 + k * 34
    a.add(a.rect(52, y, 696, 28, "#FFFFFF" if k < 3 else C["green"][1], C["gray"][0] if k < 3 else C["green"][0], rx=5, sw=1.1)
          + a.text(66, y + 19, "JDK " + v, size=11.5, weight="700", color=TEXT) + a.text(150, y + 19, d, size=11.3, color=SUB) + a.text(736, y + 19, j, size=11, anchor="end", color=MUTED), show=[8])
a.add(a.text(52, 350, "세대별 효과(16-04 실측, JDK 21 같은 일): 세대 없음 1.58 s · CPU 2.14 s → 세대 0.88 s · CPU 1.53 s", size=11.3, weight="700", color=TEXT)
      + a.text(52, 374, "JDK 25에서 -XX:+ZGenerational: 'Ignoring option ZGenerational; support was removed in 24.0'", size=10.8, color=SUB), show=[8])
strip("JDK 21 세대 모드 → 23 기본 → 24 유일한 모드", [8])
note(["초기 ZGC는 세대가 없어서 매 주기 살아 있는 객체 전부를 표시했어요. 할당이 많은 서비스에선 CPU를 많이 쓰고 할당 지연이 잦았어요.",
      "세대별 ZGC는 젊은 세대를 자주, 늙은 세대를 드물게 처리해요. 그러려고 쓰기 장벽과 기억 집합(rr 비트)을 더했어요.",
      "그 과정에서 힙 3중 매핑을 버리고 색을 아래 16비트로 옮겼어요(실측 VmSize 202 → 66 GiB)."], [8])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-09_zgc-colored-pointers.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)

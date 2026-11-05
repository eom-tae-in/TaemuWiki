"""16-11 참조의 4가지 강도 — 강·소프트·약·팬텀, 메모리 부족, 소프트 정책, 큐, 팬텀, 비용, 쓰임새"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 560
NB = " "
a = Anim(W, H, "GC와 협상하는 네 가지 참조", "Strong · Soft · Weak · Phantom · ReferenceQueue",
         "보통의 참조는 강한 참조라서, 닿기만 하면 GC가 절대 치우지 않아요. java.lang.ref의 참조 객체를 거치면 GC와 협상할 수 있어요. "
         "소프트 참조로만 닿는 객체는 메모리가 부족하거나 오래 안 쓰였을 때 치워지고, 약한 참조로만 닿는 객체는 다음 GC에 바로 치워져요. 팬텀 참조는 get()이 늘 null이고, 객체가 완전히 사라진 뒤 큐로 알림만 받아요. "
         "실측으로 64 MiB 힙에 1 MiB짜리 배열 300개를 소프트 참조로만 쥐었더니 OOM 없이 오래된 것부터 비워졌고, 강한 참조로 쥐자 32개째에 OOM이 났어요. 약한 참조 100만 개는 전체 GC에 참조 처리 7.6 ms를 더했어요.",
         scenes=[(4.8, "① 네 가지 강도"),
                 (4.8, "② GC 한 번 (메모리 여유 있음)"),
                 (4.8, "③ 메모리가 부족하면: 소프트도 비움"),
                 (4.8, "④ 소프트 참조의 시계"),
                 (4.8, "⑤ ReferenceQueue: 비워졌다는 알림"),
                 (4.8, "⑥ 팬텀 참조: 사라진 뒤의 정리"),
                 (4.4, "⑦ 참조 처리의 비용"),
                 (5.0, "⑧ 어디에 쓰나")])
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

ROWS = [("강한 참조", "Object o = …", "blue", None), ("소프트 참조", "new SoftReference<>(o)", "green", "6 4"), ("약한 참조", "new WeakReference<>(o)", "orange", "3 3"), ("팬텀 참조", "new PhantomReference<>(o, q)", "purple", "1 4")]
RY0, RDY = 130, 60


def ladder(show, states=None, notes=None):
    out = ""
    out += a.rect(44, RY0 - 6, 70, 4 * RDY - 8, C["gray"][1], C["gray"][0], rx=8, sw=1.2) + a.text(79, RY0 + 2 * RDY - 14, "GC 루트", size=11, anchor="middle", weight="700", color=MUTED)
    for k, (nm, code, col, dash) in enumerate(ROWS):
        y = RY0 + k * RDY
        line, fill = C[col]
        st = (states or ["live"] * 4)[k]
        if k == 0:
            out += a.arrow(116, y + 18, 486, y + 18, col, sw=2.2)
        else:
            out += a.arrow(116, y + 18, 264, y + 18, "gray", sw=1.6)
            out += a.rect(266, y + 2, 150, 32, "#FFFFFF", line, rx=6, sw=1.4) + mono(341, y + 22, code.split("(")[0].replace("new ", ""), size=10.6, anchor="middle", weight="700", color=line)
            out += a.path_arrow(f"M 418 {y + 18} L 484 {y + 18}", col, sw=2, dash=dash)
        if st == "live":
            out += a.rect(488, y + 2, 92, 32, fill, line, rx=6, sw=1.6) + a.text(534, y + 23, "객체 ✓", size=11.5, anchor="middle", weight="700", color=line)
        elif st == "gone":
            out += a.rect(488, y + 2, 92, 32, "#FFFFFF", C["red"][0], rx=6, sw=1.4, dash="5 3") + a.text(534, y + 23, "치워짐 ✕", size=11.5, anchor="middle", weight="700", color=C["red"][0])
        out += a.text(130, y - 2, nm, size=11.3, weight="700", color=line)
        if notes:
            out += a.text(596, y + 23, notes[k], size=10.8, color=SUB)
    a.add(out, show=show)


ladder([1], notes=["get() 필요 없음", "get() → 객체", "get() → 객체", "get() → 늘 null"])
a.add(a.text(130, 380, "참조 객체 자체(SoftReference 등)는 보통 객체예요 — 그 안의 '가리키는 칸'만 GC가 약하게 취급해요", size=11, color=MUTED), show=[1])
strip("강 > 소프트 > 약 > 팬텀 > 닿을 수 없음 — java.lang.ref 패키지의 도달 가능성 단계", [1])
note(["객체의 '강도'는 루트에서 그 객체까지 가는 길 중 가장 강한 길로 정해져요. 강한 길이 하나라도 있으면 강하게 닿는 객체예요.",
      "16-02의 '닿을 수 있음'은 사실 '강하게 닿음'이었어요. 그 아래 단계들이 GC와 협상하는 도구예요.",
      "참조 객체는 '가리키는 대상'(referent)을 하나 쥐고, GC가 그 칸을 비울(clear) 수 있어요."], [1])

ladder([2], states=["live", "live", "gone", "gone"], notes=["그대로", "그대로(최근 사용·여유 있음)", "get() → null, 큐에 들어감", "큐에 들어감"])
a.add(a.text(130, 380, "실측: GC 후 strong=true · soft.get()=true · weak.get()=false · phantom.get()=false · 큐에 [weak, phantom]", size=11, weight="700", color=TEXT), show=[2])
strip("System.gc() 한 번: 약한 참조만으로 닿던 객체는 즉시 치워짐", [2])
note(["약한 참조는 'GC가 이 객체를 살려 둘 이유로 치지 않는' 참조예요. 다른 강한 길이 없으면 다음 GC에서 끝이에요.",
      "소프트 참조는 메모리 여유가 있고 최근에 쓰였다면 남겨 둬요(④의 규칙).",
      "비워진 참조 객체는 등록한 ReferenceQueue에 들어가요. 그걸로 '비워졌다'를 알 수 있어요(⑤)."], [2])

# ③ 메모리 부족
a.add(a.rect(52, 126, 696, 92, "#FFFFFF", C["gray"][0], rx=8, sw=1.2)
      + a.text(66, 150, "-Xmx64m에서 1 MiB 배열 300개(300 MiB)를 소프트 참조로만 쥐며 계속 만들기 (실측)", size=11.5, weight="700", color=TEXT)
      + mono(66, 176, "GC(6) Pause Full (G1 Compaction Pause) 61M->61M(64M) 1.974ms   ← 그냥 전체 GC: 안 비워짐", size=10.8)
      + mono(66, 198, "GC(7) Pause Full (G1 Compaction Pause) 61M->1M(14M)  3.461ms   ← 소프트 참조까지 비우는 전체 GC", size=10.8, color=C["green"][0], weight="700"), show=[3])
B3 = [("소프트 참조로 쥠", "300개 다 만듦 · OOM 없음 · 끝에 살아 있는 것은 최근 것 몇 개", "green"), ("강한 참조로 쥠", "32개째에 OutOfMemoryError: Java heap space", "red")]
for k, (nm, d, col) in enumerate(B3):
    y = 234 + k * 52
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 42, fill, line, rx=7, sw=1.3) + a.text(66, y + 27, nm, size=12, weight="700", color=line) + a.text(220, y + 27, d, size=11.5, color=SUB), show=[3])
a.add(a.text(52, 362, "JVM은 OOM을 던지기 전에 '소프트 참조를 모두 비우는' 전체 GC를 한 번 더 해요 — 그래도 모자라야 OOM", size=11.3, weight="700", color=TEXT)
      + a.text(52, 384, "소프트 참조로만 닿는 객체는 OOM 전에 반드시 비워진다는 것이 명세의 약속이에요", size=11, color=MUTED), show=[3])
strip("OutOfMemoryError 직전 = 소프트 참조를 전부 비우는 마지막 시도", [3])
note(["그래서 소프트 참조는 '메모리가 남으면 갖고 있고, 모자라면 버려도 되는' 캐시에 어울려 보여요.",
      "다만 '모자랄 때' 한꺼번에 비워져요. 캐시가 통째로 식고, 그 순간 전체 GC가 연달아 일어나요(실측 전체 GC 25번).",
      "06-14에서 본 OOM 직전의 '더 강한 GC'가 바로 이 단계예요."], [3], "green")

# ④ 소프트 시계
a.add(a.rect(52, 128, 696, 64, C["green"][1], C["green"][0], rx=8, sw=1.3)
      + mono(66, 154, "비우는 조건:  (GC 시계 - 마지막 get() 시각)  >  여유 힙(MB) × SoftRefLRUPolicyMSPerMB", size=11.5, weight="700", color=C["green"][0])
      + a.text(66, 178, "기본 1000 ms/MB → 여유 1 GiB면 약 17분 동안 안 써야 비움 · 여유가 줄면 금방 비움", size=11.2, color=SUB), show=[4])
R4 = [("기본 1000 ms/MB · 여유 약 1 GiB", "3초 안 쓰고 GC → 남음", "green"), ("1 ms/MB · 여유 약 1 GiB(→ 약 1초)", "3초 안 쓰고 GC → 비워짐", "orange"), ("0 ms/MB", "3초 안 쓰고 GC → 비워짐", "red")]
for k, (nm, d, col) in enumerate(R4):
    y = 206 + k * 44
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 36, fill, line, rx=6, sw=1.2) + a.text(66, y + 23, nm, size=11.5, weight="700", color=line) + a.text(736, y + 23, d, size=11.5, anchor="end", weight="700", color=line), show=[4])
a.add(a.text(52, 360, "함정: '시계'는 GC 때만 움직여요. 마지막 get() 뒤에 GC가 한 번 지나가야 경과 시간이 쌓여요", size=11.2, weight="700", color=TEXT)
      + a.text(52, 382, "(실습은 get() → 3초 → GC(시계 이동) → GC(판정) 순서로 확인)", size=10.8, color=MUTED), show=[4])
strip("소프트 참조 = 메모리 여유와 '얼마나 오래 안 썼나'에 따라 비워짐 (HotSpot 정책)", [4])
note(["명세는 '메모리가 부족하면 비운다'까지만 약속하고, 언제 비울지는 JVM 구현이 정해요. HotSpot은 위 규칙(LRU 근사)을 써요.",
      "get()을 부를 때마다 '마지막 사용 시각'이 갱신돼요. 자주 쓰는 항목은 오래 살아남는 셈이에요.",
      "JDK 안에서도 소프트 참조를 써요(예: Class의 리플렉션 정보 캐시). 힙이 크면 이런 것들이 오래 남는 이유예요."], [4], "green")

# ⑤ 큐
a.add(a.rect(52, 128, 300, 150, "#FFFFFF", C["gray"][0], rx=8, sw=1.2) + a.text(66, 150, "프로그램의 맵", size=11.5, weight="700", color=TEXT)
      + mono(66, 176, "WeakRef(객체1) → \"정보1\"", size=10.8) + mono(66, 198, "WeakRef(객체2) → \"정보2\"", size=10.8, color=C["red"][0])
      + mono(66, 220, "WeakRef(객체3) → \"정보3\"", size=10.8) + mono(66, 242, "  … 10만 개", size=10.8, color=MUTED), show=[5])
a.add(a.rect(420, 150, 160, 100, C["purple"][1], C["purple"][0], rx=8, sw=1.3) + a.text(500, 172, "ReferenceQueue", size=11.5, anchor="middle", weight="700", color=C["purple"][0])
      + mono(500, 200, "WeakRef(객체2)", size=10.5, anchor="middle", color=C["red"][0]) + mono(500, 222, "…", size=10.5, anchor="middle", color=MUTED), show=[5])
a.add(a.path_arrow("M 352 200 Q 386 160 418 180", "red", sw=1.6, dash="5 3") + a.text(386, 150, "GC가 넣음", size=10.5, anchor="middle", color=C["red"][0], weight="700"), show=[5])
a.add(a.path_arrow("M 500 252 Q 420 300 300 280", "green", sw=1.6) + a.text(470, 300, "q.poll() → meta.remove(ref)", size=10.8, anchor="middle", color=C["green"][0], weight="700"), show=[5])
a.add(a.text(52, 340, "실측: 주인 객체 10만 개 중 7만 개를 버리고 GC → 큐에서 7만 개를 꺼내 맵 100,000 → 30,000", size=11.2, weight="700", color=TEXT)
      + a.text(52, 362, "WeakHashMap이 바로 이 방식이에요(10-16): 연산할 때마다 큐를 비우며 죽은 키의 칸을 떼어 내요", size=11, color=SUB)
      + a.text(52, 384, "큐에 들어오는 건 '참조 객체'예요. 가리키던 객체는 이미 없으니 get()은 null", size=11, color=MUTED), show=[5])
strip("ReferenceQueue: GC가 비운 참조 객체를 넣어 주는 우편함", [5])
note(["약한 참조의 대상은 사라져도, 그 대상에 붙여 둔 '부가 정보'(맵의 값, 네이티브 자원)는 누군가 치워야 해요.",
      "참조를 만들 때 큐를 등록하면, GC가 비운 뒤 그 참조 객체를 큐에 넣어요. 프로그램은 poll()이나 remove()로 꺼내 뒷정리를 해요.",
      "큐를 아무도 안 비우면 참조 객체와 부가 정보가 계속 쌓여요. 그 자체가 누수예요(16-13)."], [5], "purple")

# ⑥ 팬텀
P6 = [("객체가 강하게 닿음", "보통 상태", "blue"), ("어디서도 안 닿음(약한 참조도 비워짐)", "finalize가 있다면 먼저 그 차례(16-12)", "orange"),
      ("팬텀으로만 닿음", "GC가 팬텀 참조를 큐에 넣음 → 정리 작업 실행", "purple"), ("메모리 회수", "JDK 9부터 큐에 넣을 때 참조도 자동으로 비움", "gray")]
for k, (nm, d, col) in enumerate(P6):
    y = 126 + k * 52
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 44, fill, line, rx=7, sw=1.2) + a.text(66, y + 27, f"{k + 1}. {nm}", size=12, weight="700", color=line) + a.text(736, y + 27, d, size=11, anchor="end", color=SUB), show=[6])
    if k < 3:
        a.add(a.arrow(400, y + 45, 400, y + 51, "gray", sw=1.4), show=[6])
a.add(a.text(52, 352, "phantom.get()은 늘 null — 객체를 되살릴 방법을 원천 차단(finalize의 부활 문제를 피함, 16-12)", size=11.2, weight="700", color=TEXT)
      + a.text(52, 376, "그래서 정리에 필요한 정보(파일 핸들 번호 등)는 객체가 아니라 '정리 작업' 쪽이 따로 들고 있어야 해요 → Cleaner", size=11, color=SUB), show=[6])
strip("팬텀 참조: 객체를 꺼낼 수는 없고, '완전히 사라졌다'는 알림만", [6])
note(["팬텀 참조는 캐시용이 아니라 '정리'용이에요. 객체가 사라진 뒤 그 객체가 쓰던 바깥 자원을 닫는 데 써요.",
      "JDK 9의 java.lang.ref.Cleaner가 팬텀 참조와 큐, 전용 스레드를 묶어 쓰기 쉽게 만든 도구예요(16-12).",
      "단, 정리가 '언제' 일어날지는 GC에 달려 있어요. 중요한 자원은 try-with-resources로 직접 닫는 게 먼저예요."], [6], "purple")

# ⑦ 비용
B7 = [("약한 참조 0개", 4.437, 0.0), ("10만 개", 15.534, 1.4), ("100만 개", 75.069, 7.6)]
a.add(a.text(52, 130, "약한 참조 n개(가리키는 객체는 이미 쓰레기)를 쥐고 System.gc() 한 번 — G1 전체 GC (실측)", size=11.3, weight="700", color=TEXT), show=[7])
for k, (nm, full, ref) in enumerate(B7):
    y = 146 + k * 62
    a.add(a.text(160, y + 22, nm, size=11.5, anchor="end", weight="700", color=TEXT)
          + a.rect(172, y + 6, full / 80 * 440, 20, C["gray"][1], C["gray"][0], rx=3, sw=1.1) + a.text(178 + full / 80 * 440, y + 21, f"전체 GC {full:.1f} ms", size=11, color=SUB)
          + a.rect(172, y + 30, max(ref / 80 * 440, 2), 18, C["purple"][1], C["purple"][0], rx=3, sw=1.2) + a.text(180 + max(ref / 80 * 440, 2), y + 44, f"참조 처리 {ref} ms", size=11, weight="700", color=C["purple"][0]), show=[7])
a.add(a.text(52, 350, "참조 객체는 GC가 하나하나 '발견 → 판정 → 비우기 → 큐에 넣기'를 해요. 젊은 GC에서도 해요", size=11.2, weight="700", color=TEXT)
      + a.text(52, 374, "로그: -Xlog:gc+phases+ref=debug → 'WeakReference Discovered: 871712, Processed: 871712'", size=10.8, color=SUB), show=[7])
strip("참조 객체는 공짜가 아니다 — 수십만 개면 GC마다 ms 단위", [7])
note(["참조 객체 자체도 객체(보통 32바이트 이상)이고, GC가 따로 처리 목록에 올려 판정해요.",
      "약한 참조를 객체마다 하나씩(수백만 개) 만드는 설계는 메모리와 GC 시간을 함께 써요.",
      "Reference Handler라는 높은 우선순위 스레드가 비워진 참조들을 큐로 옮겨요. 이 스레드가 밀리면 정리가 늦어져요."], [7])

# ⑧ 쓰임새
U8 = [("강한 참조", "거의 모든 코드", "기본", "blue"), ("소프트 참조", "메모리 민감 캐시", "실측: 힙 512 MiB에서 적중률 97%·전체 GC 3번 — 대신 힙을 꽉 채우고, GC 때 적중률이 88%로 출렁임", "green"),
      ("약한 참조", "정규화 맵 · 리스너 · 메타데이터", "WeakHashMap(10-16), ThreadLocal의 키(13-14), 클래스 로더 캐시", "orange"), ("팬텀 참조", "바깥 자원 정리", "Cleaner(16-12), DirectByteBuffer의 메모리 해제(16-18)", "purple")]
for k, (nm, use, ex, col) in enumerate(U8):
    y = 126 + k * 62
    line, fill = C[col]
    a.add(a.rect(52, y, 696, 52, fill, line, rx=7, sw=1.2) + a.text(66, y + 22, nm, size=12, weight="700", color=line) + a.text(190, y + 22, use, size=11.5, weight="700", color=TEXT)
          + a.text(66, y + 43, ex, size=10.6, color=SUB), show=[8])
a.add(a.text(52, 384, "같은 실측에서 크기 제한 LRU는 3만 개면 전체 GC 18번, 1만5천 개면 적중률 53% — 크기를 힙에 맞게 정하는 게 관건", size=10.8, color=MUTED), show=[8])
strip("소프트는 '캐시', 약한은 '따라붙는 정보', 팬텀은 '뒷정리'", [8])
note(["소프트 참조 캐시는 힙의 남는 공간을 전부 캐시로 바꿔요. 혼자 쓰는 힙이면 잘 맞을 수 있지만, 다른 할당과 늘 경쟁해요.",
      "그래서 실무 캐시는 대개 크기·시간 제한이 있는 캐시(Caffeine 등)를 쓰고, 소프트 참조는 보조로만 써요.",
      "약한 참조는 '주인이 살아 있는 동안만 의미 있는' 정보를 붙일 때 써요. 주인이 사라지면 정보도 함께 사라지게요."], [8])

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "16-11_reference-strength.svg"
    pathlib.Path(out).write_text(a.render(), encoding="utf-8")
    print("wrote", out)

"""10-04 fail-fast — 반복자의 expectedModCount vs 리스트의 modCount, CME, it.remove(), 뒤에서 두 번째 함정"""
import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from svg_anim import Anim, C, TEXT, SUB, MUTED  # noqa: E402

W, H = 800, 540
NB = "\u00a0"
a = Anim(W, H, "fail-fast 반복자", "반복자는 만들 때의 변경 횟수를 기억해요",
         "ArrayList는 구조가 바뀔 때마다 modCount를 1씩 올려요. 반복자는 만들어질 때의 modCount를 expectedModCount로 기억하고, "
         "next()를 부를 때마다 둘을 비교해요. for-each 안에서 list.remove로 직접 지우면 modCount만 올라가서 다음 next()에서 "
         "ConcurrentModificationException이 나요. 반복자의 remove()는 지운 뒤 expectedModCount도 맞춰 주니 안전해요. "
         "다만 hasNext()는 비교를 하지 않아서, 뒤에서 두 번째 원소를 지우면 예외 없이 루프가 끝나고 마지막 원소를 건너뛰어요.",
         scenes=[(2.8, "① 반복자를 만들 때 modCount를 기억해요 — expectedModCount = 0"),
                 (2.8, "② next()마다 두 숫자를 비교해요 — 같으면 통과"),
                 (3.0, "③ list.remove(\"가\") — 구조가 바뀌면 modCount가 올라가요"),
                 (3.2, "④ 다음 next()에서 1 ≠ 0 → ConcurrentModificationException"),
                 (3.2, "⑤ it.remove()는 지운 뒤 기억(expectedModCount)도 고쳐요"),
                 (3.4, "⑥ 함정: 뒤에서 두 번째를 지우면 예외 없이 끝나요"),
                 (3.6, "⑦ fail-fast = 버그를 빨리 알리는 장치, 동시성 보호가 아니에요")])


def code_panel(x, y, w, h, title, lines, hl=None, color_lines=None):
    out = a.rect(x, y, w, h, "#FFFFFF", "#D6D2C8", rx=10)
    out += a.text(x + 14, y + 22, title, size=12, weight="700", color=SUB)
    for k, line in enumerate(lines):
        ly = y + 50 + k * 26
        if hl and k in hl:
            out += a.rect(x + 8, ly - 18, w - 16, 25, C["yellow"][1], C["yellow"][0], rx=5, sw=1)
        col = (color_lines or {}).get(k, TEXT)
        out += a.text(x + 16, ly, line.replace(" ", NB), size=12, mono=True, weight="700", color=col)
    return out


CP = (24, 60, 384, 232)
LOOP = ['Iterator<String> it = list.iterator();',
        'while (it.hasNext()) {',
        '    String s = it.next();',
        '    if (s.equals("가"))',
        '        list.remove(s);',
        '}']
a.add(code_panel(*CP, "for (String s : list) 의 실제 모습", LOOP, hl=[0]), show=[1])
a.add(code_panel(*CP, "for (String s : list) 의 실제 모습", LOOP, hl=[2]), show=[2])
a.add(code_panel(*CP, "for (String s : list) 의 실제 모습", LOOP, hl=[4], color_lines={4: C["red"][0]}), show=[3])
a.add(code_panel(*CP, "for (String s : list) 의 실제 모습", LOOP, hl=[2], color_lines={4: C["red"][0]}), show=[4])
LOOP_OK = LOOP[:4] + ['        it.remove();', '}']
a.add(code_panel(*CP, "반복자에게 지워 달라고 하기", LOOP_OK, hl=[4], color_lines={4: C["green"][0]}), show=[5])
LOOP_2ND = ['Iterator<String> it = list.iterator();', 'while (it.hasNext()) {', '    String s = it.next();',
            '    if (s.equals("다"))', '        list.remove(s);', '}']
a.add(code_panel(*CP, "뒤에서 두 번째(\"다\")를 지우면", LOOP_2ND, hl=[1], color_lines={4: C["red"][0]}), show=[6])

# ── 오른쪽: ArrayList 객체 ─────────────────────────────────────────────
LX, LY, LW, LH = 424, 60, 352, 124


def list_obj(cells, size, mod, mod_color="gray", hl=None, skip=None):
    out = a.rect(LX, LY, LW, LH, C["orange"][1], C["orange"][0], rx=10, sw=1.5)
    out += a.text(LX + 14, LY + 22, "ArrayList 객체 (힙)", size=12, weight="700", color=C["orange"][0])
    for i in range(4):
        cx = LX + 16 + i * 62
        out += a.text(cx + 27, LY + 42, str(i), size=10.5, color=MUTED, anchor="middle", mono=True)
        v = cells[i] if i < len(cells) else ""
        if hl == i:
            out += a.rect(cx, LY + 48, 54, 32, C["yellow"][1], C["yellow"][0], rx=6, sw=1.8)
        elif skip == i:
            out += a.rect(cx, LY + 48, 54, 32, C["gray"][1], C["gray"][0], rx=6, sw=1.3, dash="4 3")
        elif v:
            out += a.rect(cx, LY + 48, 54, 32, "#FFFFFF", C["orange"][0], rx=6, sw=1.2)
        else:
            out += a.rect(cx, LY + 48, 54, 32, "#FFFFFF", "#D6D2C8", rx=6, sw=1, dash="3 3")
        if v:
            out += a.text(cx + 27, LY + 69, f'"{v}"', size=12, mono=True, anchor="middle", weight="700",
                          color=MUTED if skip == i else TEXT)
    out += a.text(LX + 268, LY + 62, f"size = {size}", size=12, mono=True, weight="700")
    out += a.text(LX + 16, LY + 108, "modCount", size=12, mono=True, weight="700", color=SUB)
    out += a.badge(LX + 92, LY + 92, str(mod), color=mod_color, size=12)
    out += a.text(LX + 132, LY + 108, "← 구조가 바뀔 때마다 +1", size=11, color=MUTED)
    return out


a.add(list_obj("가나다라", 4, 0), show=[1])
a.add(list_obj("가나다라", 4, 0, hl=0), show=[2])
a.add(list_obj("나다라", 3, 1, mod_color="red"), show=[3])
a.add(list_obj("나다라", 3, 1, mod_color="red", hl=1), show=[4])
a.add(list_obj("나다라", 3, 1, mod_color="green"), show=[5])
a.add(list_obj("가나라", 3, 1, mod_color="red", skip=2), show=[6])

# ── 오른쪽 아래: 반복자 ────────────────────────────────────────────────
IX, IY, IW, IH = 424, 196, 352, 96


def itr(cursor, last, exp, exp_color="gray"):
    out = a.rect(IX, IY, IW, IH, C["blue"][1], C["blue"][0], rx=10, sw=1.5)
    out += a.text(IX + 14, IY + 22, "반복자 it (ArrayList.Itr)", size=12, weight="700", color=C["blue"][0])
    out += a.text(IX + 16, IY + 50, f"cursor = {cursor}", size=12, mono=True, weight="700")
    out += a.text(IX + 150, IY + 50, f"lastRet = {last}", size=12, mono=True, weight="700")
    out += a.text(IX + 16, IY + 80, "expectedModCount", size=12, mono=True, weight="700", color=SUB)
    out += a.badge(IX + 150, IY + 64, str(exp), color=exp_color, size=12)
    return out


a.add(itr(0, -1, 0, "yellow"), show=[1])
a.add(itr(1, 0, 0), show=[2, 3])
a.add(itr(1, 0, 0, "red"), show=[4])
a.add(itr(0, -1, 1, "green"), show=[5])
a.add(itr(3, 2, 0), show=[6])

# ── 아래: 판정 ────────────────────────────────────────────────────────
VX, VY, VW, VH = 24, 306, 752, 76


def verdict(color, head, sub):
    line, fill = C[color]
    return (a.rect(VX, VY, VW, VH, fill, line, rx=10, sw=1.5)
            + a.text(VX + 18, VY + 30, head, size=13.5, weight="700", color=line, mono=True)
            + a.text(VX + 18, VY + 56, sub, size=12, color=SUB))


a.add(verdict("yellow", "new Itr(): expectedModCount = modCount (0)", "반복자는 만들어지는 순간의 변경 횟수를 사진 찍듯 기억해요."), show=[1])
a.add(verdict("green", "next(): checkForComodification() → 0 == 0 ✓", "통과하면 cursor 자리의 원소(\"가\")를 주고 cursor를 1로 옮겨요."), show=[2])
a.add(verdict("red", "list.remove(\"가\") → 원소를 당기고 modCount++ (0 → 1)", "리스트는 바뀌었지만, 반복자의 기억(expectedModCount = 0)은 그대로예요."), show=[3])
a.add(verdict("red", "next(): modCount 1 ≠ expectedModCount 0 → 💥 ConcurrentModificationException",
              "검사가 없었다면 cursor 1의 \"다\"를 줘서 당겨진 \"나\"를 조용히 건너뛰었을 거예요."), show=[4])
a.add(verdict("green", "it.remove(): 지우고 cursor = lastRet, expectedModCount = modCount (1 == 1 ✓)",
              "반복자가 직접 지우면 자기 위치와 기억을 함께 고쳐서 다음 next()가 \"나\"를 정확히 줘요."), show=[5])
a.add(verdict("yellow", "hasNext(): cursor 3 != size 3 ? → false → 루프 종료",
              "hasNext()는 modCount를 비교하지 않아요. 예외 없이 끝나고 \"라\"는 한 번도 보지 못해요."), show=[6])

# ⑥ 보조: 못 본 원소
a.add(a.text(VX + 4, 410, "본 원소: \"가\", \"나\", \"다\" · 못 본 원소: \"라\" ← 버그가 조용히 숨어요", size=12.5, weight="700", color=C["red"][0]), show=[6])
a.add(a.text(VX + 4, 410, "remove 뒤 리스트: [나, 다, 라] — 다음 next()는 cursor 0의 \"나\"", size=12.5, weight="700", color=C["green"][0]), show=[5])
a.add(a.text(VX + 4, 410, "스택 트레이스 맨 위: java.util.ArrayList$Itr.checkForComodification", size=12, mono=True, color=SUB), show=[4])

# ── ⑦ 요약 ──────────────────────────────────────────────────────────
SX, SY, SW_, SH = 24, 60, 752, 410
sm = a.rect(SX, SY, SW_, SH, C["green"][1], C["green"][0], rx=12, sw=1.5)
sm += a.text(SX + SW_ / 2, SY + 40, "fail-fast 다섯 줄 요약", size=16, weight="700", anchor="middle")
LINES = [("구조 변경(add·remove·clear)마다 modCount++", "set(i, x)·있는 키의 put은 구조 변경이 아니라 그대로"),
         ("반복자는 만들 때 expectedModCount = modCount", "next()·remove()마다 비교 → 다르면 CME"),
         ("반복 중 삭제는 it.remove() 또는 removeIf", "반복자가 자기 기억까지 맞춰 줘요"),
         ("hasNext()는 비교하지 않아요", "뒤에서 두 번째를 지우면 예외 없이 마지막을 건너뜀"),
         ("최선의 노력(best-effort)일 뿐", "멀티스레드 안전 장치가 아님 → 동시성 컬렉션(14-11)")]
for k, (h1, h2) in enumerate(LINES):
    yy = SY + 86 + k * 64
    sm += a.rect(SX + 36, yy - 18, 30, 30, "#FFFFFF", C["green"][0], rx=15, sw=1.5)
    sm += a.text(SX + 51, yy + 2, str(k + 1), size=13, weight="700", anchor="middle", color=C["green"][0])
    sm += a.text(SX + 84, yy, h1, size=13.5, weight="700")
    sm += a.text(SX + 84, yy + 22, h2.replace(" ", NB), size=12, color=SUB)
a.add(sm, show=[7])

out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path("10-04_fail-fast.svg")
out.write_text(a.render(), encoding="utf-8")
print(out, out.stat().st_size, "bytes")

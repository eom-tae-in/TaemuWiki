"""05-12 IPv6. 막대와 칸의 길이는 비트 수에 비례해요."""
from netfig import Net

f = Net("05-12", "대표", "주소의 길이", 0, "IPv4 주소는 32비트, IPv6 주소는 128비트예요. IPv6는 앞 64비트가 네트워크, 뒤 64비트가 그 안의 누구예요")
f.text(24, 91, "IPv4", 15, "plain", True); f.box(80, 66, 152, 40, "32비트", tone="rest", size=15)
f.text(24, 151, "IPv6", 15, "plain", True); f.box(80, 126, 304, 40, "어느 네트워크 64", tone="main", size=16); f.box(388, 126, 304, 40, "그 안의 누구 64", tone="shared", size=16)
f.text(232, 192, "2001:db8:0:1", 15, "main", True, "middle", True); f.text(540, 192, "0:0:0:a", 15, "shared", True, "middle", True)
f.done()

f = Net("05-12", "표기", "같은 주소를 짧게", 0, "2001:0db8:0000:0001:0000:0000:0000:000a에서 묶음 앞의 0을 지우고, 이어지는 0 묶음 셋을 ::로 줄여 2001:db8:0:1::a로 써요")
W = 64; X0 = 156
def groups(y, name, cells):
    f.text(24, y + 24, name, 14, "plain", True)
    for i, n, t, c in cells: f.box(X0 + i * (W + 4), y, n * W + (n - 1) * 4, 36, t, tone=c, size=15, code=True)
G = "2001 0db8 0000 0001 0000 0000 0000 000a".split(); S = "2001 db8 0 1 0 0 0 a".split()
groups(66, "다 쓴 모습", [(i, 1, g, "shared" if i in (4, 5, 6) else "main") for i, g in enumerate(G)])
groups(116, "앞의 0 지우기", [(i, 1, g, "shared" if i in (4, 5, 6) else "main") for i, g in enumerate(S)])
groups(166, "0 묶음은 ::", [(i, 1, g, "main") for i, g in enumerate(S[:4])] + [(4, 3, "::", "shared"), (7, 1, "a", "main")])
f.done()

f = Net("05-12", "접두사", "/56을 받은 집", 0, "앞 56비트는 받은 것, 8비트는 서브넷 번호로 256개, 뒤 64비트는 컴퓨터가 정해요")
k = 672 / 128
f.box(24, 66, 56 * k - 2, 46, "받은 부분 56비트", tone="rest", size=16); f.box(24 + 56 * k, 66, 8 * k - 2, 46, "8", tone="shared", size=16); f.box(24 + 64 * k, 66, 64 * k, 46, "컴퓨터가 정하는 64비트", tone="main", size=16)
f.text(24 + 60 * k, 136, "서브넷 256개", 15, "shared", True, "middle")
f.done()

f = Net("05-12", "범위", "어디까지 닿나요", 0, "링크 로컬 fe80은 같은 링크, ULA fd는 조직 안, 전역 2 또는 3으로 시작하는 주소는 인터넷 전체에 닿아요")
f.panel(24, 62, 672, 180, "인터넷 전체", "main"); f.text(676, 88, "2… 또는 3…", 16, "main", True, "end")
f.panel(60, 104, 520, 124, "조직 안", "plan"); f.text(560, 130, "fd…", 16, "plan", True, "end")
f.panel(96, 146, 340, 68, "같은 링크", "shared"); f.text(416, 172, "fe80…", 16, "shared", True, "end")
f.done()

f = Net("05-12", "헤더", "IPv6 기본 헤더 40바이트", 0, "버전 4비트, 트래픽 클래스 8비트, 플로 레이블 20비트, 페이로드 길이 16비트, 다음 헤더 8비트, 홉 제한 8비트, 출발지와 목적지 주소가 각각 128비트예요")
y = f.fields(82, [[("버전 6", 4, "", "rest"), ("트래픽 클래스", 8, "", "rest"), ("플로 레이블", 20, "", "rest")],
                  [("페이로드 길이", 16, "", "main"), ("다음 헤더", 8, "", "shared"), ("홉 제한", 8, "", "plan")]], h=32)
f.box(25, y, 670, 4 * 32 + 12, "출발지 주소 128비트", tone="good", size=16); f.box(25, y + 144, 670, 4 * 32 + 12, "목적지 주소 128비트", tone="good", size=16)
f.done()

f = Net("05-12", "확장", "헤더가 사슬처럼 이어져요", 0, "기본 헤더의 다음 값 44가 단편화 헤더를 가리키고, 단편화 헤더의 다음 값 6이 TCP를 가리켜요")
for x, t, s, c in ((24, "기본 헤더", "다음 = 44", "main"), (268, "단편화 헤더", "다음 = 6", "shared"), (512, "TCP", "", "good")): f.box(x, 66, 184, 62, t, s, tone=c, size=17)
f.arrow(212, 97, 264, 97, ""); f.arrow(456, 97, 508, 97, "")
f.done()

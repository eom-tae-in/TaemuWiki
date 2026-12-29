"""서비스를 어디서 가르면 혼자 배포할 수 있을까요? 변경 서른 건을 지어내서, 가르는 선마다 몇 곳을 함께 고쳐야 했을지 세요."""
from math import ceil
# #region changes
# 한 번의 변경이 건드린 모듈과 그런 변경의 수(지어낸 석 달)
CHANGES = ([{"대여", "장치"}] * 8 + [{"대여"}] * 4 + [{"장치"}] * 3
         + [{"보상"}] * 4 + [{"통계"}] * 5 + [{"알림"}] * 2
         + [{"보상", "알림"}] * 2 + [{"대여", "장치", "보상"}] * 2)
CUTS = {
    "하나로 배포": [{"대여", "장치", "보상", "통계", "알림"}],
    "모듈마다 서비스": [{"대여"}, {"장치"}, {"보상"}, {"통계"}, {"알림"}],
    "대여·장치 | 나머지": [{"대여", "장치"}, {"보상", "통계", "알림"}],
    "대여·장치 | 보상·알림 | 통계": [{"대여", "장치"}, {"보상", "알림"}, {"통계"}],
}
# #endregion
assert len(CHANGES) == 30
def pad(s, n): return s + " " * max(1, n - sum(2 if ord(c) > 0x1100 else 1 for c in s))
print(f"{pad('가르는 선', 32)}서비스  배포 횟수  여러 곳을 함께  대여가 거치는 곳")
for name, cut in CUTS.items():
    touched = [sum(1 for s in cut if s & c) for c in CHANGES]
    path = sum(1 for s in cut if s & {"대여", "장치"})            # 대여 하나가 끝나려면 거치는 서비스
    print(f"{pad(name, 32)}{len(cut):4}  {sum(touched):7}번  {sum(t > 1 for t in touched):4}건({sum(t > 1 for t in touched) / 30:3.0%})  {path}곳, 살아 있을 확률 {0.999 ** path:.1%}")
print("\n통계의 변경은 5건뿐이지만, 하나로 배포하면 대여 서버도 다섯 번 다시 켜져요")

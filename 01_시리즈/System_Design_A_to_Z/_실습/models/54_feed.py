"""채팅과 피드의 크기. 이용자와 횟수는 가정이고 나머지는 계산이에요."""
import math
DAY = 86_400

# #region chat
people, each, rest = 2_000_000, 50, 3         # 가정: 하루 이용자, 한 사람의 메시지, 받는 사람 평균
sent = people * each
print(f"메시지      {sent / 1e8:.0f}억 통/일, 평균 {sent / DAY:,.0f}/s, 혼잡(5배) {sent / DAY * 5:,.0f}/s")
print(f"전달        혼잡 {sent / DAY * 5 * rest:,.0f}/s (받는 사람 {rest}명씩)")
print(f"저장        200바이트 × {sent / 1e8:.0f}억 × 365일 = {sent * 200 * 365 / 1e12:.1f}TB/년")
online = people * 0.2                         # 가정: 다섯 중 하나가 함께 접속
print(f"연결        {online:,.0f}개 ÷ 서버 한 대 50,000개(가정) = {math.ceil(online / 50_000)}대, 두 대 여유 {math.ceil(online / 50_000) + 2}대")
# #endregion

# #region feed
posts, reads, fans, follow = 2_000_000, 40_000_000, 200, 200    # 가정: 하루 글, 하루 피드 보기, 평균 구독자, 평균 구독
print(f"\n올릴 때 나눠 주기   글 {posts / DAY:,.0f}/s × 구독자 {fans}명 = 줄 쓰기 {posts / DAY * fans:,.0f}/s, 보기는 목록 한 번 {reads / DAY:,.0f}/s")
print(f"볼 때 모으기        보기 {reads / DAY:,.0f}/s × 구독 {follow}곳 = 찾기 {reads / DAY * follow:,.0f}/s, 글 쓰기는 {posts / DAY:,.0f}/s")
# #endregion

# #region famous
print("\n구독자 수     줄을 다 쓰는 시간(초당 100,000줄이라면)")
for n in (200, 10_000, 1_000_000, 10_000_000):
    print(f"{n:>10,}명   {n / 100_000:8.3f}초")
# #endregion

"""인기 공연의 문. 안에 몇 명을 두면 초당 몇 명이 들어가고, 줄의 뒷사람은 얼마나 기다리나요?"""
# #region gate
SEATS = 10_000                       # 가정: 자리 수
PEOPLE = 100_000                     # 가정: 여는 순간 줄에 선 사람
STAY = 180                           # 가정: 들어와서 나갈 때까지 평균 3분
GIVE_UP = 0.20                       # 가정: 들어왔다가 안 사는 비율
for inside in (500, 2_000, 5_000):   # 안에 함께 있어도 되는 사람 수
    rate = inside / STAY             # 초당 들어가는 수 = 안에 있는 수 ÷ 머무는 시간
    need = SEATS / (1 - GIVE_UP)     # 다 팔릴 때까지 들어와야 하는 사람
    # #endregion
    print(f"안에 {inside:>5,}명  입장 {rate:5.1f}명/s  다 팔리기까지 {need / rate / 60:5.1f}분  결제 {rate * (1 - GIVE_UP):5.1f}건/s")
print(f"\n번호 {need:,.0f}번 뒤의 {PEOPLE - need:,.0f}명은 자리가 거의 없어요. 줄에 세우지 말고 먼저 알려요.")

# #region poll
POLL = 5                             # 가정: 5초마다 "내 차례인가요?"
print(f"\n줄에서 묻는 요청: {PEOPLE:,}명 ÷ {POLL}초 = {PEOPLE / POLL:,.0f}/s")
print("문의 번호는 모두에게 같은 답이에요. 엣지 100곳이 1초씩 기억하면 우리 서버에는 100/s")
# #endregion

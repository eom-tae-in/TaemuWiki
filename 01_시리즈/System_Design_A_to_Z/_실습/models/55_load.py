"""위치, 사진, 알림의 크기. 사람과 횟수는 가정이고 나머지는 계산이에요."""
import math
DAY = 86_400

# #region place
riders, every = 30_000, 5                     # 가정: 함께 타는 사람, 위치를 보내는 간격(초)
row = 60                                      # 가정: 위치 한 줄 60바이트
print(f"위치  {riders:,}명 ÷ {every}초 = {riders / every:,.0f}/s, 최신 표는 {riders:,}줄, 이력은 {riders / every * row * DAY / 1e9:.0f}GB/일")
for wait in (5, 15, 30):
    print(f"      {wait:>2}초마다면 {riders / wait:6,.0f}/s. 시속 15km로 {15 / 3.6 * wait:4.0f}m 움직인 뒤에 알아요")
# #endregion

# #region photo
photos, size, work = 20_000, 3.0, 0.8         # 가정: 하루 장수, 한 장 MB, 변환 0.8초(CPU 하나)
peak = photos / DAY * 10
print(f"사진  {photos:,}장 × {size:.0f}MB = {photos * size / 1e3:.0f}GB/일. 혼잡 {peak:.1f}장/s × {work}초 = CPU {peak * work:.1f}개")
# #endregion

# #region notice
people, limit = 150_000, 1_000                # 가정: 받을 사람, 발송사가 받아 주는 초당 건수
print(f"알림  {people:,}명 ÷ {limit:,}/s = {people / limit:.0f}초. 그 사이 '반납 완료' 알림은 따로 간 길로 가야 해요")
# #endregion

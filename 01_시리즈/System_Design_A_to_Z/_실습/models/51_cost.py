"""한 달 비용, 대여 한 건의 비용, 장애를 줄이는 데 써도 되는 돈을 계산해요.
가격은 AWS 가격 목록(서울, 2026-12월 게시)에서 읽은 정가예요. 세금, 약정 할인, 무료 등급은 빼고, 전송 100GB만 무료로 봤어요."""

# #region prices
WON, MONTH = 1400, 730                 # 가정: 1달러 1,400원. 한 달은 730시간
SERVER = 0.1003                        # m7g.large 한 시간
DB_ONE, DB_TWO = 0.2344, 0.4688        # db.m7g.large 한 대, 다른 구역의 대기본까지
DISK_ONE, DISK_TWO = 0.131, 0.262      # gp3 1GB 한 달
OUT, LOG = 0.126, 0.76                 # 밖으로 보내기 1GB, 기록 넣기 1GB
DOOR, DOOR_UNIT = 0.0225, 0.008        # 로드밸런서 한 시간, 처리량 한 단위 한 시간
# #endregion
RIDES, MAPS = 90_000 * 30, 1_800_000 * 30                         # 한 달의 대여와 지도 조회(교재의 가정)
ASKS = MAPS + RIDES * 6                                           # 대여 한 번에 요청 여섯 번이라고 가정
PERSON = 50_000                                                   # 가정: 사람 한 시간 5만 원
won = lambda usd: usd * WON

# #region bill
out_gb = MAPS * 12_000 / 1e9                    # 지도 응답 12,000바이트
log_gb = ASKS * 183 / 1e9                       # 기록 한 줄 183바이트(잰 값)
bill = {
    "서버 10대": won(10 * SERVER * MONTH),
    "DB와 대기본, 100GB": won(DB_TWO * MONTH + 100 * DISK_TWO),
    f"지도 응답 보내기 {out_gb:,.0f}GB": won((out_gb - 100) * OUT),
    "로드밸런서": won((DOOR + DOOR_UNIT) * MONTH),
    f"접근 기록 {log_gb:.0f}GB": won(log_gb * LOG),
}
unsure = RIDES * 0.001                          # 가정: 대여 0.1%는 사람이 확인
people = {"당번과 배포 60시간": 60 * PERSON,
          f"불명 대여 {unsure:,.0f}건 × 5분": unsure * 5 / 60 * PERSON}
# #endregion

def pad(s, n): return s + " " * max(1, n - sum(2 if ord(c) > 0x1100 else 1 for c in s))
total = sum(bill.values()) + sum(people.values())
print("[한 달 비용]")
for part in (bill, people):
    for k, v in part.items(): print(f"  {pad(k, 30)}{v / 1e4:8,.1f}만 원  {v / total:5.1%}  대여 한 건에 {v / RIDES:5.2f}원")
print(f"  {pad('합', 30)}{total / 1e4:8,.1f}만 원         대여 한 건에 {total / RIDES:5.2f}원")

print("\n[기록에 무엇을 남기나]")
for name, size, lines in (("요청마다 한 줄", 183, 1), ("한 줄에 스무 줄 더(DEBUG)", 183, 21), ("지도 응답 본문까지", 183 + 12_000 * MAPS / ASKS, 1)):
    gb = ASKS * size * lines / 1e9; print(f"  {pad(name, 28)}{gb:6,.0f}GB  {won(gb * LOG) / 1e4:6,.1f}만 원")

# #region breakeven
LOSS = 90_000 / 24 * 1_000     # 가정: 한 시간에 3,750건, 한 건에 1,000원을 잃음
def breakeven(name, extra_month, hours_now, hours_then):
    saved = (hours_now - hours_then) * LOSS          # 장애 한 번에 줄어드는 손해
    per_year = extra_month * 12 / saved              # 이보다 자주 나면 이득
# #endregion
    print(f"  {pad(name, 26)}{extra_month / 1e4:6.1f}만 원  {hours_now:3.0f}시간 -> {hours_then * 60:3.0f}분  {saved / 1e4:7,.0f}만 원   {1 / per_year:4.1f}년에 한 번")
    return per_year
print("\n[장애 한 번을 줄이는 데 써도 되는 돈]\n  대안                       달마다 더  멈춤 시간       한 번에 줄임  본전이 되는 사고")
breakeven("다른 구역에 DB 대기본", won((DB_TWO - DB_ONE) * MONTH + 100 * (DISK_TWO - DISK_ONE)), 2, 0.05)
breakeven("분기마다 복구 훈련", 3 * 8 * PERSON / 3, 6, 2)
breakeven("다른 지역에 대기 서버와 DB", won(4 * SERVER * MONTH + DB_ONE * MONTH + 100 * DISK_ONE) + 20 * PERSON, 6, 0.5)

print("\n[한 건을 잃는 손해의 가정을 바꾸면: 다른 지역의 대기본]")
for loss in (100, 1_000, 10_000):
    extra = won(4 * SERVER * MONTH + DB_ONE * MONTH + 100 * DISK_ONE) + 20 * PERSON
    n = extra * 12 / (5.5 * 90_000 / 24 * loss); print(f"  한 건 {loss:6,}원 -> 1년에 {n:5.2f}번보다 자주 나야 이득")

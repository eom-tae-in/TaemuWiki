"""지도를 보는 18,000명을 묻기와 열어 두기로 저마다 받으면 무엇이 얼마나 드는지 세어 봐요. 계산이고, 측정이 아니에요."""
import random

PEOPLE, EVERY, SERVERS = 18_000, 6, 3        # 지도를 보는 사람, 묻는 간격(초), 서버 수
PER_LINK_KB, BEAT = 50, 30                   # 열린 연결 하나가 쓰는 메모리(가정), 살아 있다는 신호의 간격(초)

print(f'6초마다 묻기      초당 {PEOPLE // EVERY:,}건, 요청이 끝나면 서버는 잊어요')
print(f'열어 두기         연결 {PEOPLE:,}개, 서버마다 {PEOPLE // SERVERS:,}개와 메모리 {PEOPLE // SERVERS * PER_LINK_KB / 1000:.0f}MB\n                  살아 있다는 신호 초당 {PEOPLE // BEAT:,}건')

rnd = random.Random(40); lost = PEOPLE // SERVERS
print(f'\n서버 한 대를 배포해 연결 {lost:,}개가 끊긴 뒤, 1초에 가장 몰린 재접속')
for name, wait in (('바로 다시', lambda: 0.2 * rnd.random()), ('0~5초 흩어서', lambda: 5 * rnd.random()), ('0~30초 흩어서', lambda: 30 * rnd.random())):
    slot = [0] * 40
    for _ in range(lost): slot[int(wait())] += 1
    print(f'  {name:<12}{max(slot):>6,}건')
print(f'\n두 서버가 {lost:,}개를 나눠 받은 뒤: 서버마다 {PEOPLE // (SERVERS - 1):,}개\n배포가 끝나 셋이 돼도 연결은 저절로 돌아오지 않아요')

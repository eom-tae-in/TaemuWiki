"""10분 시연 대본. 진짜로 켠 V2에 물으면서, 몇 분에 무엇을 보여 주는지 함께 찍어요.
   python3 demo.py           한 번에 쭉
   python3 demo.py --wait    엔터를 칠 때마다 다음 장면. 진짜 시연에서 써요"""
from accept import *

SCENES = [('0:00', '반납은 왜 보상을 기다리지 않나요?', None, None),
          ('0:40', '빌리고, 반납하고, 포인트를 받아요', 'happy', '반납의 답은 먼저, 포인트와 알림은 뒤에'),
          ('2:00', '답을 못 들은 앱이 다시 물어요', lost_answer, '요청 번호가 같으면 대여도 하나'),
          ('3:00', '자정 1밀리초 전과 정각', midnight, '처리한 때가 아니라 잠근 때가 금액을 골라요'),
          ('4:20', '지급하기 전에 프로그램을 죽여요', killed, '할 일이 DB에 남아 있어서 이어서 해요'),
          ('6:00', '같은 대여에 다른 사람을 적은 소식', conflict, '다시 보내지 않고 조사함에 넣어요. 뒤의 일은 계속해요'),
          ('7:20', '다른 지역의 같은 번호', same_ids, '토큰의 지역과 주소의 지역을 견줘요'),
          ('8:20', '이 구조가 못 하는 것', None, '보상 코드가 프로세스를 죽이면 반납도 멈춰요. 그때는 떼는 것을 다시 봐요'),
          ('9:20', '결정과 다시 볼 조건', None, '한 배포로 시작해요. 배포를 기다린 날과 지급 지연을 매달 재요')]

def happy(w):
    s, r = w.ride(EARLY); first = r['reward']['status']; w.paid(); told = w.until(lambda: w.call('GET', '/lab/phone')[1])
    return want(True, f"반납 {s} {r['status']}, 보상 {first} → {w.says()}. {w.money()['balance']}점. 알림: {told[0]['words']}")

w = World('v2'); began = time.time()
try:
    for at, title, case, point in SCENES:
        if '--wait' in sys.argv: input()
        print(f'{at}  {title}')
        if case: w.reset(); print('      ' + (happy if case == 'happy' else case)(w)[1])
        if point: print('      말할 것: ' + point)
    print(f'프로그램이 쓴 시간은 {time.time() - began:.0f}초예요. 나머지는 말하는 시간이에요')
finally: w.close()

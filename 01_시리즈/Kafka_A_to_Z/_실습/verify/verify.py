#!/usr/bin/env python3
"""기록/에 남은 실행 결과에서 시나리오마다 기대값을 찾아 판정해요. 새로 실행하지는 않아요(실행은 record.sh).

  python3 verify/verify.py            모두
  python3 verify/verify.py A01 C03    고른 것만
"""
import re
import sys
from pathlib import Path

BOX = Path(__file__).resolve().parent.parent / '기록'
CASES = {}

def log(name): return (BOX / f'{name}.txt').read_text(encoding='utf-8')
def has(name, *parts):
    """기록에 이 글들이 이 차례로 나오는지"""
    text, at = log(name), 0
    for p in parts:
        found = text.find(p, at)
        if found < 0: return f'{name}에서 못 찾음: {p}'
        at = found + len(p)
    return ''
def lacks(name, *parts): return next((f'{name}에 있으면 안 됨: {p}' for p in parts if p in log(name)), '')
def number(name, pattern): return [float(x.replace(',', '')) for x in re.findall(pattern, log(name))]
def true(ok, why): return '' if ok else why
def case(name):
    def add(f): CASES[name] = f; return f
    return add

@case('A01')
def _():
    yield has('cli/00-status', 'ClusterId:', '클러스터 ID가 준비할 때 뽑은 값과 같음: 예')
    yield has('cli/00-create', 'Leader: 1', 'Isr: 1', 'lab06-returns:0:0', 'lab06-returns:0:0')

@case('A02')
def _(): yield has('cli/00-read', 'Offset:0\tA:R1\tE1,200', 'Offset:1\tA:R1\tE2,200', 'Offset:2\tA:R1\tE1,900')

@case('A03')
def _():
    yield true(log('cli/00-read') == log('cli/00-read2'), '두 번 읽은 결과가 달라요')
    yield has('cli/00-end', 'lab06-returns:0:3')
    yield has('cli/00-again', 'Offset:0\tE1,200', 'Offset:0\tE1,200', 'lab06-again:0:1', 'lab06-again:0:2')

@case('A04')
def _():
    yield has('java/TwoGroups', '저장한 위치  보상 1, 통계 3', '처음 0, 끝 3')
    size = number('java/TwoGroups', r'디스크 (\d+)바이트') + number('java/TwoGroups', r'읽기 전 (\d+)바이트')
    yield true(size[0] == size[1], '읽은 뒤 파일 크기가 달라졌어요')
    yield has('java/SharedName', '[E2, E4, E6]', '[E1, E3, E5]', '[E1, E2, E3, E4, E5, E6]', '[E1, E2, E3, E4, E5, E6]')

@case('D01')
def _():
    yield has('java/RetryOrResend', '멱등 끔 → 요청 2번, 성공(오프셋 1), 저장된 줄 2', '멱등 켬 → 요청 2번, 성공(오프셋 0), 저장된 줄 1')
    yield has('java/RetryOrResend', '앱이 다시 send, 멱등 켬', '저장된 줄 2', '멱등 켬 → 오프셋 0과 1, 저장된 줄 2')

@case('A06')
def _():
    pairs = re.findall(r'계산 (\d), 실제 (\d)', log('java/KeyBytes'))
    yield true(len(pairs) == 9 and all(a == b for a, b in pairs), '계산과 실제가 달라요')
    yield has('java/KeyBytes', 'A:B17  UTF-8   413a423137            계산 2', '0041003a004200310037', '22413a42313722')
    yield has('cli/13-other-client', 'consistent_random: A:B17→0', 'murmur2_random: A:B17→2')

@case('C01')
def _(): yield has('first/GroupProbe-classic', 'classic four=[0, 1, 1, 1] three=[1, 1, 1]')

@case('C02')
def _():
    yield has('first/GroupProbe-consumer', 'consumer four=[0, 1, 1, 1] three=[1, 1, 1]')
    yield has('java/WhoDecides', 'classic: 그룹 종류 Classic, 나누는 방법 range', 'consumer: 그룹 종류 Consumer, 나누는 방법 uniform', 'consumer에 session.timeout.ms → 시작 실패', 'consumer에 heartbeat.interval.ms → 시작 실패')
    put = number('java/Moves', r'내려놓은 파티션 (\d)개')
    yield true(put == [6, 2, 2], f'내려놓은 수가 달라요: {put}')

@case('C04')
def _():
    yield has('java/GrowPartitions', 'A:B17  늘리기 전 2번, 늘린 뒤 5번  ← 바뀜', '제자리에 그대로인 것 8건', '[9 반납됨, 8 대여 중]')

@case('C05')
def _():
    in_ = [[int(x) for x in m.split(', ')] for m in re.findall(r'들어온 건수 \[(.*?)\]', log('java/HotRegion'))]
    yield true(max(in_[0]) == 900 and max(in_[1]) < 400, f'쏠림이 달라요: {in_}')
    a, b = number('java/HotRegion', r'다 끝난 때 ([\d.]+)초'); yield true(a > 2 * b, f'걸린 시간의 차이가 작아요: {a}, {b}')
    yield true(log('java/HotRegion').count('같은 자전거끼리의 순서: 지켜짐') == 2, '자전거의 순서가 어긋났어요')

@case('A05')
def _():
    yield has('java/Restart', '보상 그룹(저장한 위치 1), earliest → 1번부터', '보상 그룹(저장한 위치 1), latest → 1번부터', '새 그룹, earliest → 0번부터', '새 그룹, latest → 3번부터, 받은 번호 []', '받은 번호 [3]', 'NoOffsetForPartitionException')

@case('C03')
def _():
    a, b = log('java/LateOwner').split('대여 번호가 기본키인 원장')
    yield true('B가 0번을 받음. 그룹이 저장한 위치 없음' in a and 'CommitFailedException' in a and '[A:R1←B, A:R1←A], 잔액 1,400점' in a, '막는 키가 없을 때가 달라요')
    yield true('A의 지급은 이미 있는 대여라 막힘' in b and '[A:R1←B], 잔액 1,200점' in b, '기본키가 있을 때가 달라요')
    yield has('java/Frozen', 'A가 또 지급함', '[A:R1←B, A:R1←A]', 'A가 쓰려다 막힘', '[A:R1←B]')

@case('C06')
def _():
    yield true(number('java/OutOfOrder', r'다음 위치 (\d+)') == [101, 101, 101, 104], '저장할 위치가 달라요')
    yield has('java/OutOfOrder', '가장 큰 번호로 저장(104) → 다시 받은 것 []', '지급된 대여 3건', '다시 받은 것 [101, 102, 103]', '이미 지급해서 막힌 것 2건, 지급된 대여 4건', '받은 것 [100, 103]', '받은 목록으로 세면 104')

@case('B01')
def _():
    first = log('java/StopAt').split('지급하고 위치를 저장')[0]
    yield true('두 일 사이 멈춤 → 지급 0번, 잔액 1,000점, 밀린 양 0' in first, '먼저 저장했을 때의 결말이 달라요')
    yield has('first/LedgerProbe', 'early resume=1 next=1 balance=1000 []')

@case('B02')
def _():
    yield true('두 일 사이 멈춤 → 지급 2번, 잔액 1,400점' in log('java/StopAt').split('지급하고 위치를 저장')[1], '먼저 지급했을 때의 결말이 달라요')
    yield has('first/LedgerProbe', 'naive resume=0 next=1 balance=1400 [PAID_WITHOUT_GUARD, PAID_WITHOUT_GUARD]')

@case('D02')
def _(): yield has('first/TxProbe', 'abort groupNext=0', 'raw=[abort-E1,200,')

@case('D03')
def _():
    yield has('first/TxProbe', 'commit groupNext=1', 'raw=[abort-E1,200, commit-E1,200] committed=[commit-E1,200]')
    yield has('java/Transform', '출력 토픽에 적힌 줄 75, 확정된 줄 75, 두 번 나온 대여 15건', '출력 토픽에 적힌 줄 75, 확정된 줄 60, 두 번 나온 대여 0건, 빠진 대여 0건')

@case('D04')
def _(): yield has('java/Waiting', '아직 열려 있음 → 모두 읽기 [T1, P2], 확정된 것만 []', '끝 0', '확정한 뒤', '확정된 것만 [T1, P2]', '아직 열려 있음 → 모두 읽기 [T1, P2], 확정된 것만 []', '취소한 뒤', '확정된 것만 [P2]')

@case('D05')
def _(): yield has('java/Fenced', '옛 프로듀서의 commitTransaction → InvalidProducerEpochException', '옛 프로듀서의 abortTransaction → ProducerFencedException', '확정된 것만 읽기 [새것]', 'A의 sendOffsetsToTransaction → CommitFailedException', '확정된 결과 []')

@case('D06')
def _(): yield has('java/DbInside', '취소 → 이번 지급 됨, 원장 1줄', '확정 → 이번 지급 됨, 원장 2줄, 잔액 1,400점', '취소 → 이번 지급 됨, 원장 1줄', '확정 → 이번 지급 막힘, 원장 1줄, 잔액 1,200점', '확정된 결과 1건')

@case('B03')
def _():
    yield has('java/Inbox', '0번 E1,200 → APPLIED', '저장한 위치 null', '0번 E1,200 → REPLAY', '잔액 1,200점')
    yield has('first/LedgerProbe', 'safe resume=0 next=3 balance=1200 [APPLIED, REPLAY, SAME_GRANT, CONFLICT]')

@case('B04')
def _(): yield has('java/Inbox', '1번 E2,200 → SAME_GRANT', '수신 기록 [E1 A|R1|RETURN|U1|200, E2 A|R1|RETURN|U1|200]', '지급 원장 [A R1 200 E1]')

@case('B05')
def _():
    yield true(log('java/Inbox').count('2번 E1,900 → CONFLICT') == 2, '충돌을 두 번 읽지 않았어요')
    yield has('java/Inbox', '충돌 [2번 E1 같은 사건 ID, 다른 내용 OPEN]')

@case('B06')
def _(): yield has('java/TwoAtOnce', '먼저 조회하고 넣기 → 지급 2건', '앞 서버가 커밋 → 뒤 서버 SAME_GRANT (기다렸다가)', '앞 서버가 되돌림 → 뒤 서버 APPLIED (기다렸다가)', 'B 지역의 R1 → 뒤 서버 APPLIED (바로)', '900점 → 뒤 서버 CONFLICT', '{APPLIED=300, SAME_GRANT=300}', '지급 300건, 원장 합계 60,000점, 잔액 60,000점')

@case('F02')
def _():
    yield has('java/OldState', '옛것은 버리기 → 지도 [10 대여 가능], 자전거 수 7대', '번호를 이어서 → 자전거 수 6대')
    yield has('java/Missing', '빈틈을 안 보면 → 6대, 원본 7대', '빈틈을 보면 → [6번까지 7대], 원본 7대')

@case('F06')
def _():
    yield true('두 일 사이에서 꺼짐 → 반납 1건, 사건 1건' in log('java/DualWrite').split('편지함에 함께 적기')[1], '편지함인데 사건이 빠졌어요')
    yield has('java/SentNotMarked', '끝까지 실행 → 토픽 23줄, "보냈음" 20통', '서로 다른 사건 20건', '지급 20건')
    yield has('java/Cdc', '서로 다른 사건 25건', '지급 25건')

@case('E01')
def _():
    for path in ('spring/SpringProbe', 'spring/SpringProbe-gradle'): yield has(path, 'sent=0 received=A:R1|E1,200 committed=1')

@case('E02')
def _():
    text = log('spring/SecondFails')
    yield true(text.count('끝: 저장된 위치 3, 지급 3건, 잔액 600점') == 4, '네 경우의 결말이 달라요')
    died = text.split('[두 번째에서 프로세스가 죽음, ack-mode=')
    yield true('-- 다시 켬 --\n  A:R2 받음' in died[1] and 'REPLAY' not in died[1], 'RECORD인데 R2부터가 아니에요')
    yield true('-- 다시 켬 --\n  A:R1 받음' in died[2] and died[2].count('REPLAY') == 1, 'BATCH인데 R1부터가 아니에요')

@case('E03')
def _():
    left, tracked = log('spring/HandOff').split('[결과(Future)를 돌려줌]')
    yield true('저장된 위치 10, 지급 4건' in left and '지급 안 된 것 6건' in left, '넘기고 돌아온 쪽이 잃지 않았어요')
    yield true('지급 10건' in tracked and '지급 안 된 것 0건' in tracked, 'Future를 돌려준 쪽이 잃었어요')
    yield has('spring/OutOfOrderAck', 'E3 끝남 → 저장된 위치 3', 'E1 끝남 → 저장된 위치 1', 'E3 끝남 → 저장된 위치 null', 'E1 끝남 → 저장된 위치 3')

@case('E04')
def _():
    here, aside = log('spring/ThirdTime').split('[재시도 토픽')
    for part in (here, aside): yield true(part.count('실패') == 2 and '지급 3건, 잔액 600점, 저장된 위치 3' in part, '실패 두 번, 지급 세 건이 아니에요')
    order = lambda part: re.findall(r'(R\d) APPLIED', part)
    yield true(order(here) == ['R1', 'R2', 'R3'], f'그 자리에서 기다렸는데 순서가 {order(here)}')
    yield true(order(aside) == ['R1', 'R3', 'R2'], f'재시도 토픽인데 순서가 {order(aside)}')

@case('E05')
def _():
    bare, wrapped = log('spring/CannotRead').split('[ErrorHandlingDeserializer')
    yield true('만 번 넘음' in bare and '받은 것 [E1], 저장된 위치 1' in bare, '감싸지 않았는데 멈추지 않았어요')
    yield true('횟수 1번' in wrapped and '받은 것 [E1, E3], 저장된 위치 3' in wrapped, '감쌌는데 넘어가지 못했어요')
    yield has('spring/WhatDltGot', '격리 0건', '원본과 다름', '원본과 같음')
    yield has('spring/IntoDlt', '[E1,200, E2,200, E1,900, E4,200]', '[R1 200, R4 200], 저장된 위치 4', '격리 토픽          1건')
    kept, lost = log('spring/DltDown').split('[격리 보내기의 결과를 확인하지 않음]')
    yield true('기다리는 중, 저장된 위치 1' in kept and '격리된 것 [R2]' in kept, '격리에 실패했는데 멈추지 않았어요')
    yield true('저장된 위치 3' in lost and '격리된 것 []' in lost, '결과를 확인하지 않은 쪽에 사본이 있어요')

@case('E06')
def _():
    yield has('spring/ReplayTwice', '받은 것 5 = 지급 2 + 닫음 0 + 안 끝남 3 → 맞음', '첫 번째 누름: 보냄 1건', '두 번째 누름: 보냄 0건', '원장의 답 [REPLAY]', '받은 것 5 = 지급 4 + 닫음 1 + 안 끝남 0 → 맞음', '그대로 4건')

@case('F05')
def _():
    yield has('spring/FourCombos', '1판 → 2판         station=모름', '2판 → 1판         memo=null', '2판 → 2판         station=시청역')
    yield has('spring/Changes', '200점 → 0점')
    one, two, three = log('spring/DeployOrder').strip().split('\n\n')
    yield true('실패 5건' in one and '실패 5건' in two, '한 번에 바꿨는데 실패가 없어요')
    yield true(three.count('실패 0건') == 5, '세 번에 나눴는데 실패가 있어요')

@case('F01')
def _():
    yield has('first/StreamsProbe', 'records A:R1=2 B:R1=1')
    yield has('java/CountRides', 'E3 반납       {A=2, B=1}      {A=1, B=1}', 'E4 취소       {A=3, B=1}      {A=0, B=1}', 'E5 반납       {A=4, B=1}      {A=1, B=1}')
    rows = [l.split()[-3:] for l in log('java/SumPoints').strip().split('\n')[1:]]
    yield true(all(r[1] == r[2] for r in rows), '칸을 더한 값이 원장과 달라요'); yield true(rows[-1][0] != rows[-1][2], '줄을 더한 값이 원장과 같아요')
    parts = re.findall(r'일감 0_\d\s+\{A=(\d+), B=(\d+)\}', log('java/Repartition'))
    yield true(len(parts) == 3 and sum(int(a) for a, _ in parts) == 60, '파티션마다 센 A를 더하면 60이 아니에요'); yield has('java/Repartition', '{A=60, B=30}')
    yield has('spring/StreamsAppKt', 'A=1, B=1')

@case('F03')
def _():
    t = log('java/StreamOrTable'); rows = [l.split() for l in t.split('\n')[1:4]]
    yield true(rows[0] == ['"반납됨"', '1', '"반납됨"', '1'] and rows[1] == ['"null"', '2', '"null"', '1'] and rows[2][-3:] == ['2', '없음', '0'], '세 값의 처리가 기대와 달라요')
    yield has('java/StreamOrTable', '저장소에 물으면 A:B17 = null, 변경 기록 토픽에는 3줄', '브로커가 청소한 뒤에야 0줄')

@case('F04')
def _():
    yield has('java/Grace', '벽시계만 한 시간 뒤로           2일 00:00:05  2건', '마감 A|2026-12-01 2건', '늦음 A|2026-12-01 E5', '버린 레코드 1건', '{A|2026-12-01=3}')
    yield has('java/WhichDay', '[도착한 시각, 서울의 하루]', '2건', '2건', '[반납한 시각, 서울의 하루]', '3건', '1건')
    yield has('java/QuietPartition', '진짜 브로커(A는 0번, B는 1번)           [A|2026-12-01 2건]')
    yield has('java/AfterRestart', '껐다 켜고, 1일 23:59                    2건', '[2026-12-01 1건 마감, 2026-12-01 3건 마감]')

@case('G01')
def _():
    yield has('java/WhoIsWho', '투표자         [1, 2, 3]', 'ha          성공, 오프셋 0', 'strict      성공, 오프셋 0')
    yield true(len(re.findall(r'^(?:ha|strict)-0\s+\d번\s+\[1, 2, 3]\s+\[1, 2, 3]\s+[23]$', log('java/WhoIsWho'), re.M)) == 2, '두 토픽의 복제본, ISR, 최소치가 달라요')
    yield has('java/WhatIsWritten', '[레코드 세 건 보내기]\n  적힌 것 없음')
    alone = log('java/ThreeAlone')
    yield true(all(f'[{i}]          [{i}]' in alone for i in (1, 2, 3)) and '클러스터 ID는 1가지' in alone, '저마다 준비한 세 대가 갈라지지 않았어요')

@case('G02')
def _():
    yield has('first/ReplicaProbe', 'during ISR=2', 'lab06-ha ack offset=1', 'lab06-strict NotEnoughReplicasException')
    early, late = log('java/OneDown').split('[새 리더가 정해진 뒤]')
    yield true('TimeoutException' in early.split('모두 실패')[1], '리더가 없는 동안의 실패가 없어요')
    yield true('ha      성공 5번' in late and 'strict  NotEnoughReplicasException 5번' in late, '새 리더가 선 뒤의 결과가 갈리지 않아요')
    yield has('java/WithRetries', 'NotEnoughReplicasException', 'TimeoutException', '성공')

@case('G03')
def _():
    yield has('first/ReplicaProbe', 'after ISR=3', 'lab06-ha ack offset=2', 'lab06-strict ack offset=1')
    yield true(len(re.findall(r'빠진 것 \[]', log('java/OneDown'))) == 2, '성공이라고 들은 것이 빠졌어요')
    yield has('java/Truncated', '오프셋 1  E2  0대', '[1번이 돌아온 뒤의 디스크]\n1번\n  오프셋 0  E1  0대\n  오프셋 1  E3  1대')
    patient, hasty = log('java/Rolling').split('[프로세스가 뜨면')
    yield true('실패 0건' in patient and hasty.count('토픽에 없는 것 0건') == 1 and patient.count('토픽에 없는 것 0건') == 1, '기다린 재시작이 실패했거나 성공한 것을 잃었어요')

@case('G04')
def _():
    text = log('java/SlowDown')
    rows = re.findall(r'^(\d+)\s+(\d+)\s+(\d+)\s+([\d,]+)\s', text, re.M)
    slow = [int(done) for second, come, done, late in rows if 9 < int(second) <= 24]
    peak = max(int(late.replace(',', '')) for *_, late in rows)
    yield true(slow and max(slow) < 150 and peak > 1000, 'DB를 느리게 해도 밀리지 않았어요')
    yield true(rows and rows[-1][3] == '0', '되돌린 뒤에도 밀린 것이 남았어요')
    end = re.search(r'반납 ([\d,]+)건 - 지급 ([\d,]+)건 = (\d+)건 → 밀린 것 0건 \+ 격리 (\d+)건 \+ 모르는 것 0건', text)
    yield true(end and end[3] == end[4], '반납 - 지급이 격리한 수와 달라요')
    yield has('java/SlowDown', '연결 기다림', '예상', '실제')
    yield has('java/HotPartition', '[한 지역에 집중]', '2번      200')
    yield has('java/ZeroLag', '밀린 양 0', '빠진 것 7건')

@case('G05')
def _():
    yield has('java/LeastPrivilege', '됨', '기대와 다른 것 0건', 'is Denied operation')
    yield has('java/SameTopic', '토픽 하나에 함께', '부산 3건, 서울 3건', '지역마다 다른 토픽', '부산 3건, 서울 0건', '읽기 거절: [서울 토픽]')

@case('G06')
def _():
    text = log('java/Failover')
    yield has('java/Failover', '서비스가 돌아오기까지(RTO)', 'dr에 없던 사건(RPO)', '다시 보낸 뒤 남은 공백        0건         0건')
    same = re.search(r'반납 (\d+)건 = 지급 (\d+)건, 잔액 ([\d,]+)점', text)
    yield true(same and same[1] == same[2] and int(same[3].replace(',', '')) == 200 * int(same[1]), '반납과 지급, 잔액이 맞지 않아요')
    yield true(int(re.search(r'지급하지 않은 것 (\d+)건', text)[1]) > 0, '다시 읽은 것이 없어 중복을 막았는지 알 수 없어요')
    yield true(re.search(r'dr에만 있는 사건 [1-9]', text), '돌아가면 안 되는 까닭이 안 보여요')
    yield has('java/NumbersDiffer', 'main의 번호를 그대로', '100건', '바꿔 적은 위치', '0건')
    yield has('java/TwoLedgers', '2,000', '4,000')

if __name__ == '__main__':
    bad = 0
    for name in sys.argv[1:] or sorted(CASES):
        try: wrong = [w for w in CASES[name]() if w]
        except FileNotFoundError as e: wrong = [f'기록이 없어요: {e.filename}']
        bad += bool(wrong)
        print(name, '통과' if not wrong else '실패: ' + ' / '.join(wrong))
    print(f'시나리오 {len(sys.argv[1:] or CASES)}개, 실패 {bad}개')
    sys.exit(1 if bad else 0)

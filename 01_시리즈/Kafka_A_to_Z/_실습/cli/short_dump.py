"""kafka-dump-log.sh의 긴 줄에서 트랜잭션을 볼 때 필요한 것만 골라 보여 줘요. 표준 입력으로 받아요."""
import re, sys
batch = {}
for line in sys.stdin:
    if line.startswith('baseOffset:'):
        batch = dict(re.findall(r'(\w+): (\S+)', line))
    elif line.startswith('| offset:'):
        r = dict(re.findall(r'(\w+): (\S+)', line)); who = batch['producerId']; who = '없음' if who == '-1' else 'P' + who
        what = r['endTxnMarker'] + ' 표시(control)' if 'endTxnMarker' in r else '값 ' + r['payload']
        kind = '트랜잭션' if batch['isTransactional'] == 'true' else '평범'
        print(f"{r['offset']}번 {what:<{19 - what.count('표시') * 2 - what.count('값')}} {kind}  {who} epoch {batch['producerEpoch']} 순번 {batch['baseSequence']}")

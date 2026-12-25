"""통합 프로젝트의 V2를 켜 두고 손으로 눌러 봐요. 칠 명령을 포트까지 채워서 보여 줘요.
   python3 play.py          켜 두기. 다 보면 Enter
   python3 play.py --try    아래 명령을 차례로 대신 쳐 보기
PG_URL이 없으면 임시 폴더의 H2에 저장해서 도커 없이도 돼요. 시계는 3월 31일 밤 11시(한국)로 맞춰 둬요."""
import textwrap

from accept import *

w = World('v2'); at = f'127.0.0.1:{w.app.port}'
mine = "-H 'Authorization: Bearer lab-A-U1'"; json_ = "-H 'Content-Type: application/json'"
STEPS = [
    ('지도 보기', f'curl -s {at}/tenants/A/stations/S1'),
    ('B17 빌리기', f"curl -s {at}/tenants/A/rentals {mine} \\\n  -H 'Idempotency-Key: K1' {json_} \\\n  -d '{{\"bike\":\"B17\"}}'"),
    ('자물쇠가 "열렸어요"라고 말하기(가짜 장치)', f"curl -s {at}/device/results {json_} \\\n  -d '{{\"tenant\":\"A\",\"command\":\"C1\",\"outcome\":\"UNLOCKED\"}}'"),
    ('반납하기', f"curl -s {at}/tenants/A/rentals/R1/returns {mine} \\\n  {json_} -d '{{\"lockedAt\":\"2026-03-31T14:00:10Z\"}}'"),
    ('어떻게 됐나', f'curl -s {at}/tenants/A/rentals/R1 {mine}'),
    ('내 포인트', f'curl -s {at}/tenants/A/me/rewards {mine}'),
    ('B 지역의 나는 누구인가요', f'curl -s {at}/tenants/B/me/rewards {mine}')]
try:
    w.reset(); w.until(lambda: w.call('GET', '/tenants/A/stations/S1')[1]['bikes'])
    if '--try' in sys.argv:
        for name, cmd in STEPS:
            said = subprocess.run(cmd, shell=True, capture_output=True, text=True).stdout
            print(f'[{name}]\n{textwrap.fill(said.replace(',"', ', "'), 76, break_on_hyphens=False)}\n')
            if name == '반납하기': w.paid()
    else:
        print(f'켜졌어요: http://{at}\n다른 터미널에서 위에서부터 하나씩 쳐 보세요.\n')
        for name, cmd in STEPS: print(f'# {name}\n{cmd}\n')
        input('다 봤으면 Enter: ')
finally: w.close(); print('껐어요')

#!/usr/bin/env python3
"""시나리오 하나를 새로 돌리고, 결과가 기대와 같은지 따로 판정해요.

    python3 verify/verify.py A03            A03을 새로 돌려서 판정
    python3 verify/verify.py A03 C04        여러 개
    python3 verify/verify.py all            36개 모두 (한 시간 안쪽)
    python3 verify/verify.py --saved all    돌리지 않고 기록/에 있는 결과만 판정 (1초)
    python3 verify/verify.py --list         무엇이 있는지

기대는 실험 코드가 아니라 이 파일에 적혀 있어요. 근거는 'RD_검증_기록과_참고자료'의 같은 번호에 있어요.
실험은 저마다 새 컨테이너에서 돌고, 끝나면 컨테이너를 지워요.
"""
import os, re, subprocess, sys, tempfile, time
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent
LIMIT = 600                                                 # 시나리오 하나에 줄 시간(초)


def norm(s):
    """빈칸 여럿은 하나로, 1,000은 1000으로. 모양이 아니라 내용을 견줘요."""
    s = re.sub(r'(?<=\d),(?=\d{3})', '', s)
    return '\n'.join(re.sub(r'\s+', ' ', l).strip() for l in s.split('\n'))


class Has:
    """이 글자들이 이 차례로 나와야 해요."""
    def __init__(self, rec, why, *pieces): self.rec, self.why, self.pieces = rec, why, pieces
    def fail(self, t):
        at = 0
        for p in self.pieces:
            i = t.find(norm(p), at)
            if i < 0: return f'"{p}"가 {"그 자리에 " if norm(p) in t else ""}없어요'
            at = i + len(norm(p))


class Num:
    """정규식으로 숫자를 꺼내 조건을 확인해요. every면 맞는 줄 모두가 지켜야 해요."""
    def __init__(self, rec, why, pattern, ok, every=False): self.rec, self.why, self.pattern, self.ok, self.every = rec, why, pattern, ok, every
    def fail(self, t):
        got = [tuple(float(x) for x in m.groups()) for m in re.finditer(self.pattern, t)]
        if not got: return f'숫자를 못 찾았어요: {self.pattern}'
        bad = [g for g in (got if self.every else got[:1]) if not self.ok(*g)]
        if bad: return f'관측한 값 {bad[0]}가 조건에 안 맞아요'


class Not:
    """나오면 안 되는 것."""
    def __init__(self, rec, why, pattern): self.rec, self.why, self.pattern = rec, why, pattern
    def fail(self, t):
        m = re.search(self.pattern, t)
        if m: return f'나오면 안 되는 "{m[0]}"가 있어요'


G = 'GET lab05:{A:B17}:naive\n'
AUDIT = [Num('spring/' + r, f'여섯 검사가 모두 0 ({r})', r'(?:승인이 둘 이상|변경 기록이 없음|승인이 없음|마지막 변경과 다름|다른 지역 사람의 승인): (\d+)', lambda n: n == 0, every=True) for r in ('OneMorning', 'Rush')]

CASES = {                                                   # 번호: (record.sh의 부, 제목, 확인할 것)
'A01': ([1], '삭제 0건과 1건 이후 늦은 저장', [
    Has('cli/00-first', '처음에는 없고 삭제는 0건', G + '(nil)', 'DEL lab05:{A:B17}:naive\n(integer) 0'),
    Has('cli/00-first', '두 번째 삭제는 1건인데도 옛값이 남음', 'SET lab05:{A:B17}:naive 8:HELD EX 30', '(integer) 1', G + '"7:AVAILABLE"')]),
'A02': ([5], '원본의 조건으로 한 번만 승인', [
    Has('probe/TwoApprovals', '바뀐 행은 0과 1', '[0, 1]'), Has('probe/TwoApprovals', 'A/B17만 8', 'A/B17 8:HELD, A/B18 7:AVAILABLE, B/B17 7:AVAILABLE')]),
'A03': ([5], '새 버전을 본 뒤에 온 늦은 저장', [
    Has('probe/GuardCases', '올림, 거절, 채움 차례', 'A03', 'ADVANCED', 'fill 7:AVAILABLE → STALE', 'fill 8:HELD → FILLED', '화면이 보는 값: 8:HELD')]),
'A04': ([5], '중복, 역순, 다른 본문, 앞선 버전', [
    Has('probe/GuardCases', '다섯 가지 답', 'A04', '→ UNCHANGED', '→ UNCHANGED', 'advance 7 → STALE', '→ CONFLICT', '→ AHEAD'), Has('probe/GuardCases', '값과 만료 시각이 그대로', '값 8:HELD, 끝나는 시각이 그대로인가: true')]),
'A05': ([5], '버전 기억만 사라짐', [
    Has('probe/GuardCases', '남은 값을 믿지 않고 다시 만들라고 함', 'A05', '화면이 보는 값 null', 'NEED_REBUILD'),
    Has('probe/Rebuild', '다시 만드는 순서에 따라 갈림', '늦은 7의 저장: FILLED', '원본 8:HELD, 화면이 보는 값 7:AVAILABLE', '늦은 7의 저장: STALE')]),
'A06': ([5], '원본은 바뀌었는데 소식이 아직 안 옴', [
    Has('probe/GuardCases', '늦은 화면이어도 승인은 0행, 소식 뒤에 맞춰짐', 'A06', '원본 9:AVAILABLE, 화면이 보는 값 8:HELD', '바꾼 행 0', '화면이 보는 값: 9:AVAILABLE')]),
'B01': ([3], 'TTL이 사라지는 덮어쓰기', [
    Has('cli/10-ttl', '덮어쓰면 -1, 지우면 -2', 'TTL lab05:{A:S1}:ttl\n(integer) -2', 'SET lab05:{A:S1}:ttl 16\nOK\n> TTL lab05:{A:S1}:ttl\n(integer) -1', 'KEEPTTL', 'DEL', '(integer) -2', 'TTL lab05:{A:S1}:plain\n(integer) -1'),
    Num('cli/10-ttl', '지킨 기한은 0보다 크고 120초 이하', r'PTTL \S+\n\(integer\) (\d+)', lambda n: 0 < n <= 120_000, every=True),
    Has('cli/10-field', '필드도 다시 쓰면 기한이 사라짐', '1) (integer) 60', '1) (integer) -1')]),
'B02': ([2, 3], '같은 정보의 다섯 모양과 전환 경계', [
    Has('cli/08-encoding', '모양은 넘을 때 바뀌고 지워도 안 돌아옴', '"int"', '"embstr"', '"raw"', '"listpack"', '"hashtable"', 'HDEL', '"hashtable"'),
    Num('probe/SameData', '필드 512개와 513개 사이에서 커짐', r'512개: listpack (\d+)바이트\n필드 513개: hashtable (\d+)바이트', lambda a, b: b > 5 * a), Has('cli/04-shapes', '다른 자료형의 명령은 거절', 'WRONGTYPE')]),
'B03': ([2], '최근 목록, 즐겨찾기, 순위', [
    Has('cli/05-shapes', '목록은 중복과 순서, 집합은 하나로', '1) "S1"\n2) "S2"\n3) "S1"', 'SCARD', '(integer) 2'), Has('cli/05-shapes', '순위와 한 번 더 온 지급', '1) "U2"\n2) "120"\n3) "U3"\n4) "90"\n5) "U1"\n6) "90"', '"130"', '"170"')]),
'B04': ([2], '반경 검색과 대여 가능 여부', [
    Num('cli/06-geo', 'S1은 1m 안, S2는 80~100m', r'1\) "S1"\n2\) "([\d.]+)"\n2\) 1\) "S2"\n2\) "([\d.]+)"', lambda a, b: a < 1 and 80 < b < 100), Has('probe/NearestAvailable', '빌릴 수 있는 곳만, 비면 더 넓게', '빌릴 수 있는 곳만: [S2', '고른 뒤 거르기: []', '다시 찾기: [S3')]),
'B05': ([2], '비트맵과 HyperLogLog의 수와 메모리', [
    Has('cli/07-count', '둘 다 2명', 'BITCOUNT lab05:{A}:day\n(integer) 2', 'PFCOUNT lab05:{A}:visits\n(integer) 2'), Num('probe/CountVisitors', '100만 명에서 오차 3% 안', r'1000000명 [\d.]+MB [\d.]+KB [\d.]+KB (\d+)', lambda n: abs(n / 1e6 - 1) < .03),
    Num('probe/CountVisitors', '번호가 띄엄띄엄이면 Bitmap이 Set보다 큼', r'Set ([\d.]+)MB, Bitmap ([\d.]+)MB', lambda s, b: b > s)]),
'B06': ([3], 'SCAN으로 훑기와 큰 키의 비용', [
    Has('probe/ScanWhole', '내내 있던 키는 빠지지 않음', '빠진 것 0개', '빠진 것: 0개'), Num('probe/BigOrSmall', '큰 Hash를 지우는 일이 작은 것보다 백 배 넘게 김', r'큰 Hash 하나 [\d.]+MB \d+µs (\d+)µs[^\n]*\n[^\n]*MB \d+µs (\d+)µs', lambda a, b: a > 100 * b)]),
'C01': ([4], '파이프라인과 두 가지 MULTI 오류', [
    Has('cli/13-multi', '실행 중 오류는 앞뒤가 남음', '1) OK\n2) (error) ERR value', '1) "1"\n2) "HELD"\n3) "1"'), Has('cli/13-multi', '넣을 때 오류는 모두 취소', 'EXECABORT', 'EXISTS lab05:{A:tx}:queued\n(integer) 0'),
    Has('probe/CutIn', 'MULTI 안에서는 값이 한 가지', 'MULTI 안에 GET 20000개: 본 값 1가지'), Num('probe/CutIn', '파이프라인에서는 여러 가지', r'파이프라인에 GET 20000개: 본 값 (\d+)가지', lambda n: n > 1)]),
'C02': ([4], 'WATCH 충돌과 무충돌', [
    Has('cli/14-watch', '충돌하면 (nil)과 8, 아니면 9', 'A(TX)> EXEC\n(nil)', '"8"', 'A(TX)> EXEC\n1) OK', '"9"'), Has('cli/14-empty', '빈 묶음은 빈 배열', '(nil)', '(empty array)')]),
'C03': ([6], '10초에 세 번, 거절은 기한을 늘리지 않음', [
    Has('cli/20-quota', '셋은 되고 둘은 거절, 새 창에서 다시', '1 1\n1 2\n1 3', '0 3\n0 3', '1 1'), Num('cli/20-quota', '끝나는 시각이 그대로', r'PEXPIRETIME \S+\n\(integer\) (\d+)[\s\S]*PEXPIRETIME \S+\n\(integer\) (\d+)', lambda a, b: a == b),
    Has('probe/Quota40', '40명이 함께 와도 셋', '허용 3, 거절 37, 끝나는 시각이 그대로인가: true', 'U2: [1, 1], 다른 지역의 U1: [1, 1]')]),
'C04': ([6], '기한이 끝난 작업자의 해제', [
    Has('cli/22-lease', '남의 임대는 0, 내 것은 1', ", owner-A\n0", '"owner-B"', ", owner-B\n1"), Has('probe/Gap', '확인과 삭제가 떨어지면 남의 것을 지움', '따로 지우기', '지운 수 1', '한 번에 지운 수 0 → 남은 주인 owner-B')]),
'C05': ([6], '42 다음에 온 41', [
    Has('probe/Fence', '새 번호 뒤의 옛 번호는 0행', '42 저장 1행, 41 저장 0행 → new·42'), Has('probe/Fence', '새 번호를 아직 안 썼으면 옛 번호가 지나감', '41 저장 1행', '42 저장 1행 → new·42')]),
'C06': ([6], '표시 직후와 커밋 직후의 죽음', [
    Has('probe/Crash', '표시만 믿으면 승인 없이 끝났다고 답함', '표시만 믿기', '승인 기록 0건'), Has('probe/Crash', '원본이 판정하면 두 자리 모두 승인 1건', '원본이 판정 표시 직후', '201 R1 버전 8', '승인 기록 1건', '원본이 판정 커밋 직후', '201 R1 버전 8', '승인 기록 1건')]),
'D01': ([7], '끊긴 사이 나간 v9', [
    Has('cli/24-gap', '받은 연결 수 1, 0, 1', 'v8\n(integer) 1', 'v9\n(integer) 0', 'v10\n(integer) 1'), Not('cli/24-gap', '끊긴 사이의 v9는 오지 않음', r'│ \d\) "v9"'), Has('probe/Resync', '다시 이을 때 원본을 읽어 v9를 메움', '화면은 아직 v8', '받은 소식 [v8], 화면 v9', '받은 소식 [v8, v10], 화면 v10')]),
'D02': ([7], '만료 소식의 늦음과 빠짐', [
    Num('probe/LateNotice', '키가 많으면 마지막 소식이 0.5초 넘게 늦음', r'400000개:.*?마지막 (\d+)ms', lambda n: n > 500), Num('events/ExpiryCharge', '소식으로 붙은 요금은 10건보다 적음', r'붙인 요금: (\d+)건 / 10건', lambda n: n < 10), Has('events/ExpiryCharge', '원본을 훑으면 10건', '한 번 더 훑으면 0건', '요금: 10건')]),
'D03': ([7], '읽은 직후 1건, 확인 뒤 0건, 본문 1건', [
    Has('cli/26-group', '읽으면 1건, 확인하면 0건, 본문은 남음', 'XPENDING', '1) (integer) 1', 'XACK', '1) (integer) 0', 'XLEN', '(integer) 1'), Has('cli/26-start', '$는 만든 뒤의 것만', 'from-now w1', '"1001-0"', 'from-start w1', '"1000-0"', '"1001-0"')]),
'D04': ([7], '죽은 w1의 일을 w2가 이어받기', [
    Has('events/Takeover', '두 자리 모두 지급 1건', '읽은 직후 죽음(코드 137)', '지급 1건, 잔액 1200, 확인 안 된 것 0건', '커밋 직후 죽음(코드 137)', '지급 1건, 잔액 1200, 확인 안 된 것 0건')]),
'D05': ([7], '확인 전에 본문이 잘림', [
    Has('cli/27-trim', '본문은 없고 번호만, 넘겨받으면 목록에서도 사라짐', 'XPENDING', '1) (integer) 1', 'XAUTOCLAIM', '2) (empty array)\n3) 1) "1001-0"', '1) (integer) 0'), Has('events/Reconcile', '대사가 빠진 R2를 찾아 지급', '지급이 없는 것: [R2]', '남은 누락: []')]),
'D06': ([7], '네 번 도착해도 1,200점', [
    Has('events/SameReward', '네 가지 판정', '→ 지급', '→ 이미 받은 이벤트', '→ 이미 준 보상', '→ 본문 충돌, 격리'), Num('events/SameReward', '언제나 지급 1건, 잔액 1,200', r'지급 (\d+)건, 잔액 (\d+)', lambda a, b: a == 1 and b == 1200, every=True)]),
'E01': ([8], '자바에서 넣고 CLI에서 확인', [
    Has('spring/roundtrip', '넣고 읽고 지우기', 'read=[8:HELD, 7:AVAILABLE] ttl=positive delete=0,1', '7:AVAILABLE'), Has('spring/FourShapes', '기본 RedisTemplate의 키는 글자가 아님', 'RedisTemplate 그대로', r'\xac\xed', '읽기: null')]),
'E02': ([8], '캐시 표시의 실제 동작', [
    Has('spring/WhyEveryTime', '원본 3번, 1번, 0번', '원본 3번, Redis의 키 없음', '원본 1번', '원본 0번'), Has('spring/RedisDown', '기본 지우기는 실패해도 조용함', '지우기: 오류 없이 끝남', '그대로 있음', 'immediateWrites', '지우기: 오류')]),
'E03': ([5], '서버 안 캐시의 버전, 연결 세대, 원본 시각', [
    Has('standalone/LocalProbe', '두 늦은 저장은 거절, 31초와 32초', 'stale=false oldEpoch=false at31=HELD at32=MISS'), Has('probe/Levels', '끊긴 서버는 다시 이으며 비움', 'B는 7:AVAILABLE', '다시 이은 뒤: 8:HELD')]),
'E04': ([8], 'DB는 커밋됐는데 Redis가 실패', [
    Has('spring/OutboxCrash', '죽은 뒤 안 알린 1건을 새 앱이 알림', '앱이 죽음(137) 원본 8:HELD, 안 알린 일 1건', '안 알린 일 0건, Redis 8:HELD'), Has('spring/OutboxCrash', '옛것을 다시 알려도 안 뒤집힘', '이미 알린 8과 9를', 'Redis 10:HELD')]),
'E05': ([12], '오래된 표시와 동시 승인, 재전송', [
    Has('spring/OneMorning', '약속한 답', '409 BIKE_UNAVAILABLE', 'STALE', '201 R1 버전 8', '409 KEY_REUSED', '403 NOT_YOUR_TENANT', '버전 9', '201 R2 버전 10', '201 R1 버전 8'), Has('spring/OneMorning', '다른 자전거는 그대로', 'A/B18 7:AVAILABLE, B/B17 7:AVAILABLE'),
    Num('spring/LostCommit', '답을 잃은 뒤 다시 물으면 승인 1건', r'다시 201 R\d+ 버전 8 원본 8:HELD, 승인 (\d+)건', lambda n: n == 1, every=True), *AUDIT]),
'E06': ([5], '인기 키가 사라진 순간 100명', [
    Num('probe/Stampede', '100번, 1번, 2번, 1번', r'저마다 읽기 (\d+)번[^\n]*\n[^\n]*합치기 (\d+)번[^\n]*\n[^\n]*합치기 (\d+)번[^\n]*\n[^\n]*표시까지 (\d+)번', lambda *n: n == (100, 1, 2, 1)), Num('probe/LeaderFails', '실패를 나누면 1번, 한도 0.1초면 0.2초 안', r'실패도 함께 받기 (\d+)번[^\n]*\n0\.1초만 기다리기 1번 (\d+)ms', lambda n, ms: n == 1 and ms < 200)]),
'F01': ([9], 'RDB와 AOF를 따로 다시 켜기', [
    Has('cli/32-restart', 'RDB는 v1, AOF는 v2', 'rdb> GET lab05:recover\n"v1"', 'aof> GET lab05:recover\n"v2"'), Num('cli/32-kill', '갑자기 죽으면 잃는 수', r'저장 안 함 \d+ \d+ (\d+)\nRDB, 중간에 한 번 \d+ \d+ (\d+)\nAOF, 1초마다 fsync \d+ \d+ (\d+)\nAOF, 매번 fsync \d+ \d+ (\d+)', lambda a, b, c, d: a > b > 0 and c == d == 0)]),
'F02': ([3], '메모리 한계와 축출 정책', [
    Has('cli/11-refuse', '쓰기만 거절되고 읽기와 삭제는 됨', 'OOM command not allowed', '"7:AVAILABLE"', 'DEL', '(integer) 1', 'evicted_keys:0'), Num('probe/MemoryFull', 'noeviction은 거절, 축출은 0', r'noeviction [^\n]*쓰기 거절 (\d+)번[^\n]*밀려난 키 (\d+)개', lambda a, b: a > 0 and b == 0),
    Num('probe/MemoryFull', 'allkeys-lru는 거절 0, 축출 있음', r'allkeys-lru [^\n]*쓰기 거절 (\d+)번[^\n]*밀려난 키 (\d+)개', lambda a, b: a == 0 and b > 0, every=True)]),
'F03': ([9], '복제와 Sentinel', [
    Has('cli/34-wait', '멈춘 복제본에서 WAIT은 0, 값은 주 노드에', 'WAIT 1 3000\n(integer) 1', 'WAIT 1 500\n(integer) 0', '"8:HELD"', 'READONLY'), Has('spring/Failover', '승격 뒤 앱이 이어서 씀', '+promoted-slave', '앱의 첫 성공', '옛 값 8:HELD', '없는 쓰기 0건')]),
'F04': ([10], '세 주 노드의 슬롯과 돌려보내기', [
    Has('cli/37-tag', '슬롯 넷', '(integer) 15526', '(integer) 15526', '(integer) 4724', '(integer) 3401'), Has('cli/37-tag', '스크립트, CROSSSLOT, MOVED', 'SEEDED', 'FILLED', 'ADVANCED', 'STALE', 'CROSSSLOT', 'MOVED 15526'), Has('cli/38-move', '옮기는 중의 답', 'ASK 15526', 'TRYAGAIN', 'ASKING', '"8"')]),
'F05': ([11], '적중률과 원본 부하', [
    Has('probe/TwoFloors', '65%, 80%, 93%, 5배', '적중률 65%', '적중률 80%', '93%', '7%', '5배'), Num('probe/MapOf40', '40개가 모두 맞는 화면은 11~15%', r'제각각 만료[^\n]*통째로 적중 ([\d.]+)%', lambda n: 11 < n < 15), Num('probe/MapOf40', '함께 만료되면 90% 넘음', r'함께 만료[^\n]*통째로 적중 ([\d.]+)%', lambda n: n > 90)]),
'F06': ([11], '최소 권한과 데이터 범위', [
    Has('cli/43-acl', '한 건은 되고 두 건은 막힘', '"AVAILABLE"', "no permissions to run the 'set' command", 'No permissions to access a key'), Has('cli/43-change', '바꾼 뒤에도 옛 연결은 남고, 끊어야 끝남', 'WRONGPASS', 'old> GET lab05:{A:B17}:status\n"AVAILABLE"', 'CLIENT KILL USER', '(연결이 끊겼어요)'), Has('cli/43-backup', '백업은 권한을 안 지킴', 'other> GET lab05:{B:R7}:phone\n"010-0000-0417"')]),
}


def run(ids, out):
    """필요한 기록만 새로 만들어요. 같은 부는 한 번에 돌려요."""
    need = sorted({c.rec for i in ids for c in CASES[i][2]}); parts = sorted({p for i in ids for p in CASES[i][0]})
    env = {**os.environ, 'ONLY': ' '.join(need), 'OUT': str(out), 'LC_ALL': 'C.UTF-8'}
    try: subprocess.run(['bash', str(LAB / 'record.sh'), *map(str, parts)], env=env, stdin=subprocess.DEVNULL, timeout=LIMIT * len(ids))
    except subprocess.TimeoutExpired: print(f'시간 초과: {LIMIT * len(ids)}초 안에 못 끝냈어요. docker ps로 남은 lab05 컨테이너를 확인해요')


def judge(i, out):
    print(f'{i} · {CASES[i][1]}'); good = True
    for c in CASES[i][2]:
        f = out / f'{c.rec}.txt'; why = c.fail(norm(f.read_text(encoding='utf-8'))) if f.exists() else '기록이 없어요. 실험이 돌지 않았어요'
        print(f'   {"통과" if not why else "실패"}  {c.why}' + (f'\n         {why}\n         본 곳: {f}' if why else '')); good &= not why
    return good


if __name__ == '__main__':
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    if '--list' in sys.argv or not args:
        print(__doc__); [print(f'  {i}  {v[1]}') for i, v in CASES.items()]; sys.exit(0 if '--list' in sys.argv else 2)
    ids = list(CASES) if 'all' in args else [a.upper() for a in args]
    for i in ids:
        if i not in CASES: sys.exit(f'없는 번호예요: {i}. --list로 확인해요')
    saved = '--saved' in sys.argv; out = LAB / '기록' if saved else Path(tempfile.mkdtemp(prefix='rd-verify-')); start = time.time()
    if not saved: run(ids, out)
    bad = [i for i in ids if not judge(i, out)]
    print(f'\n{len(ids)}개 가운데 {len(ids) - len(bad)}개 통과' + (f', 실패 {" ".join(bad)}' if bad else '') + ('' if saved else f' ({time.time() - start:.0f}초). 새 기록은 {out}'))
    sys.exit(1 if bad else 0)

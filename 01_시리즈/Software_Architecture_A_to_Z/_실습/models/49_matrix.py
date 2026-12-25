"""기준 코드의 사본에 고장을 하나씩 넣고, 일곱 종류의 시험 가운데 무엇이 알아차리는지 봐요. 기준 코드는 고치지 않아요. 1분쯤 걸려요."""
from pathlib import Path
from tempfile import TemporaryDirectory
from concurrent.futures import ThreadPoolExecutor
import os, shutil, subprocess, xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parents[1]
KINDS = [('도메인', 'K1Domain'), ('흐름', 'K2UseCase'), ('저장소', 'K3RealBook'), ('모듈', 'K4RewardModule'), ('계약', 'K5Contract'), ('구조', 'ArchitectureTest'), ('끝까지', 'K7EndToEnd')]
R = 'ride/rewards/'
#region faults
FAULTS = [
    ('정각을 옛 단가로 계산', R + 'domain/ReturnPolicy.java',
     'returnedAt.isBefore(CUT)', '!returnedAt.isAfter(CUT)'),
    ('반납 시각 대신 지금으로 계산', R + 'application/PostReward.java',
     'policy.quote(e.returnedAt())', 'policy.quote(java.time.Instant.now())'),
    ('지급을 찾을 때 지역을 빠뜨림', R + 'adapter/JdbcRewardBook.java',
     'WHERE tenant=? AND rental_id', "WHERE ? <> '' AND rental_id"),
    ('원장의 유일 제약이 사라짐', '../resources/rewards.sql',
     'PRIMARY KEY(tenant, rental_id, purpose)', 'CHECK (at_ms IS NOT NULL)'),
    ('지급의 트랜잭션이 빠짐', R + 'adapter/RewardConfig.java',
     'event -> tx.execute(status -> useCase.post(event))', 'useCase'),
    ('이용자와 자전거를 바꿔 담음', 'ride/rental/adapter/JdbcReturns.java',
     'e.rider(), e.bike()', 'e.bike(), e.rider()'),
    ('보상이 대여의 속을 씀', R + 'application/PostReward.java',
     'public record', 'class Leak { ride.rental.domain.Rental r; }\n'
     'public record'),
    ('지급하기 전에 확인부터 함', 'ride/delivery/Relay.java',
     'var result', 'pending.acknowledge(tenant, eventId); var result'),
]
#endregion

def w(s, n): return s + ' ' * (n - sum(2 if ord(c) > 0x1100 else 1 for c in s))

def run(folder):
    p = subprocess.run(['mvn', *(['-o'] if os.environ.get('OFFLINE') else []), '-q', '-B', '-ntp', 'test', '-Dtest=K*,ArchitectureTest', '-Dsurefire.failIfNoSpecifiedTests=false'], cwd=folder, capture_output=True, text=True)
    seen = {}
    for f in (folder / 'target/surefire-reports').glob('TEST-*.xml'):
        s = ET.parse(f).getroot(); cases = list(s.iter('testcase'))
        bad = sum(1 for c in cases if c.find('failure') is not None or c.find('error') is not None)
        seen[s.get('name').split('.')[-1]] = (len(cases), bad, float(s.get('time')))
    if len(seen) < 8: raise SystemExit('시험이 다 돌지 않았어요\n' + p.stdout[-2000:])
    return seen

if __name__ == '__main__':
    with TemporaryDirectory() as tmp:
        def fresh(n):
            d = Path(tmp) / f'ride{n}'; shutil.copytree(HERE / 'lab09/src', d / 'src'); shutil.copytree(HERE / 'kinds/src', d / 'src', dirs_exist_ok=True)
            (d / 'pom.xml').write_text((HERE / 'lab09/pom.xml').read_text().replace('  </dependencies>', (HERE / 'kinds/pom-extra.xml').read_text() + '  </dependencies>')); return d
        def broken(i):
            name, file, old, new = FAULTS[i]; d = fresh(i); f = d / 'src/main/java' / file; s = f.read_text(); assert s.count(old) >= 1, name
            f.write_text(s.replace(old, new)); return run(d)
        base = run(fresh('')) # 시간은 혼자 돌릴 때 재요
        if any(b for _, b, _ in base.values()): raise SystemExit(f'기준이 통과하지 않아요: {base}')
        print(w('넣은 고장', 30) + ''.join(w(k, 7) for k, _ in KINDS))
        with ThreadPoolExecutor(3) as pool:
            for (name, *_), got in zip(FAULTS, pool.map(broken, range(len(FAULTS)))):
                print(w(name, 30) + ''.join(w('잡음' if got[c][1] else '-', 7) for _, c in KINDS))
        print(); print(w('시험의 수', 30) + ''.join(w(f'{base[c][0]}', 7) for _, c in KINDS)); print(w('걸린 시간(초)', 30) + ''.join(w(f'{base[c][2]:.1f}', 7) for _, c in KINDS))
        print(f"\n가짜 장부도 저장소 규격 {base['K3FakeBook'][0]}건을 통과해요.")

"""인수 폴더 하나를 받아서, 처음 보는 사람이 이어받을 수 있는지 검사해요.
    ./run models/67_handover                       반례와 통합 프로젝트의 문서를 나란히
    ./run models/67_handover#capstone/docs         하나만, 까닭까지
"""
import csv
import re
import sys
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent
CODE = LAB / 'capstone/src/main/java/capstone'
OWNER = re.compile(r'\S+ 담당')


def table(folder, name):
    f = folder / name
    if not f.exists():
        return None
    return list(csv.DictReader(f.read_text(encoding='utf-8').splitlines()))


# #region threats
def threats(folder):
    """위협마다 막는 것, 확인하는 시험, 담당이 있어야 해요."""
    rows = table(folder, 'threats.csv')
    if rows is None:
        return ['위협 표가 없어요']
    out = []
    for r in rows:
        for k in ('막는 것', '확인하는 시험', '담당'):
            if not r.get(k, '').strip():
                out.append(f'{r["번호"]} {r["위협"]}: {k} 칸이 비었어요')
    return out


def tests(folder):
    """적힌 시험이 진짜로 있어야 해요."""
    java = (CODE / 'accept/Accept.java').read_text(encoding='utf-8')
    count = java[java.index('Part[] table'):].split('}')[0].count('::')
    real = {f'인수 {n}' for n in range(1, count + 1)} | {'브라우저'}
    real |= set(re.findall(r'"(L\d\d)"', java))
    out = []
    for name in ('threats.csv', 'runbook.csv'):
        for r in table(folder, name) or []:
            said = r.get('확인하는 시험') or r.get('연습한 시험') or ''
            for t in filter(None, (x.strip() for x in said.split('·'))):
                if t not in real:
                    out.append(f'{name}: "{t}"라는 시험이 없어요')
    return out
# #endregion


def clients(folder):
    """클라이언트마다 모든 칸이 차 있어야 해요. 없으면 없다고 적어요."""
    rows = table(folder, 'clients.csv')
    if rows is None:
        return ['클라이언트 표가 없어요']
    return [f'{r["이름"]}: {k} 칸이 비었어요' for r in rows for k, v in r.items() if not (v or '').strip()]


# #region matrix
def matrix(folder):
    """칸은 답의 번호이거나 '미정'이에요. 미정에는 정할 사람이 있어야 해요."""
    rows = table(folder, 'matrix.csv')
    if rows is None:
        return ['권한 행렬이 없어요']
    out = []
    for r in rows:
        cells = {k: v for k, v in r.items()
                 if k not in ('동작', '방법', '길', '조건과 정할 사람')}
        for k, v in cells.items():
            if not re.fullmatch(r'(미정 )?[2-4]\d\d', (v or '').strip()):
                out.append(f'{r["동작"]} / {k}: "{v}"는 무슨 뜻인지 알 수 없어요')
        waits = any((v or '').startswith('미정') for v in cells.values())
        if waits and not OWNER.search(r['조건과 정할 사람'] or ''):
            out.append(f'{r["동작"]}: 미정인데 정할 사람이 없어요')
    return out
# #endregion


def runbook(folder):
    """증상마다 첫 확인, 먼저 할 것, 다시 여는 조건, 담당이 있어야 해요."""
    rows = table(folder, 'runbook.csv')
    if rows is None:
        return ['장애 대응표가 없어요']
    return [f'{r["증상"]}: {k} 칸이 비었어요' for r in rows
            for k in ('첫 확인', '먼저 할 것과 하지 말 것', '다시 여는 조건', '담당') if not (r.get(k) or '').strip()]


# #region flows
KNOWN = {'/oauth2/authorize', '/oauth2/token', '/oauth2/jwks',
         '/login', '/logout'}      # 스프링이 만들어 주는 길


def flows(folder):
    """순서도의 화살표에 적힌 길이 코드에 있어야 해요."""
    f = folder / 'flows.md'
    if not f.exists():
        return ['순서도가 없어요']
    said = set(re.findall(r': (GET|POST|PUT) (/[\w/{}.-]*)',
                          f.read_text(encoding='utf-8')))
    code = '\n'.join(p.read_text(encoding='utf-8')
                     for p in CODE.glob('*/*.java'))
    real = {(v.upper(), p) for v, p in
            re.findall(r'@(Get|Post|Put)Mapping\((?:value = )?"([^"]+)"', code)}
    return [f'{v} {p}: 코드에 없는 길이에요' for v, p in sorted(said)
            if p not in KNOWN and (v, p) not in real]
# #endregion


def public(folder):
    """바깥에 주는 문서에 안쪽 말이 없어야 해요."""
    words = [w for w in (LAB / 'capstone/docs/internal_words.txt').read_text(encoding='utf-8').splitlines()
             if w and not w.startswith('#')]
    files = list((folder / 'public').glob('*')) if (folder / 'public').exists() else []
    if folder == LAB / 'capstone/docs':
        files.append(LAB / 'capstone/openapi/rental-api.yaml')
    if not files:
        return ['바깥에 줄 문서가 따로 없어요']
    return [f'{f.name}: 안쪽 말 "{m[0]}"' for f in files
            for w in words for m in re.finditer(w, f.read_text(encoding='utf-8'))]


def decisions(folder):
    """결정마다 다시 볼 조건이 있어야 해요."""
    rows = table(folder, 'decisions.csv')
    if rows is None:
        return ['결정 표가 없어요']
    return [f'{r["번호"]}: 다시 볼 조건이 없어요' for r in rows if not (r.get('다시 볼 조건') or '').strip()]


CHECKS = [('위협에 막는 것·시험·담당', threats), ('적힌 시험이 진짜 있음', tests), ('클라이언트 칸이 참', clients),
          ('행렬의 칸을 읽을 수 있음', matrix), ('증상에서 되살리기까지', runbook), ('순서도의 길이 코드에 있음', flows),
          ('공개 문서에 안쪽 말 없음', public), ('결정에 다시 볼 조건', decisions)]


def pad(s, w):
    return s + ' ' * max(1, w - sum(2 if ord(c) >= 0x1100 else 1 for c in s))


def main(argv):
    if argv:
        folder, bad = LAB / argv[0], 0
        for name, f in CHECKS:
            found = f(folder)
            bad += len(found)
            print(f'{pad(name, 30)}{"좋음" if not found else str(len(found)) + "건"}')
            for x in found:
                print('  ' + x)
        return 1 if bad else 0
    folders = [LAB / 'models/67/picture', LAB / 'capstone/docs']
    print(pad('검사', 30) + pad('그림만 넘긴 인수', 20) + '통합 프로젝트의 인수')
    total = [0, 0]
    for name, f in CHECKS:
        found = [f(x) for x in folders]
        total = [a + len(b) for a, b in zip(total, found)]
        print(pad(name, 30) + pad(*[f'{len(found[0])}건' if found[0] else '좋음', 20]) + (f'{len(found[1])}건' if found[1] else '좋음'))
    print(pad('합계', 30) + pad(f'{total[0]}건', 20) + f'{total[1]}건')
    print('\n그림만 넘긴 인수에서 찾은 것')
    for _, f in CHECKS:
        for x in f(folders[0]):
            print('  ' + x)
    return 1 if total[1] else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))

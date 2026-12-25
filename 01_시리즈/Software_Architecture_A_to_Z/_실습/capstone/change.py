"""요구 변경 세 번을 차례로 넣어 보고, 어디가 얼마나 바뀌는지 세요. 본래 폴더는 고치지 않고 사본에서 해요.
   python3 change.py make        사본 0(처음), 1(단가), 2(지정 대여소), 3(통합 지갑)을 만들고 컴파일해요
   python3 change.py diff        앞의 사본과 견줘 바뀐 파일과 줄을 세요
   python3 change.py old         새 코드에 옛 시험을 그대로 돌려요. 무엇이 걸리나
   python3 change.py tests       시험까지 고친 사본의 시험을 모두 돌려요
changes/ 안에는 그 변경에서 새로 쓰거나 고친 파일만 통째로 들어 있어요."""
import difflib
import os
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent / '.runtime' / 'cap'
NAMES = ['처음', '1-price', '2-station', '3-wallet']
WORDS = ['처음', '단가', '지정 대여소', '통합 지갑']
MODULES = ['v1', 'v2', 'v3-app', 'v3-reward', 'contracts']
pad = lambda s, n: s + ' ' * (n - sum(2 if ord(c) >= 0x1100 else 1 for c in s))


def copy(step, to, tests=None):
    """처음 판에 step번째 변경까지 덮어써요. tests를 주면 시험만 그때 것으로 둬요."""
    shutil.rmtree(to, ignore_errors=True); shutil.copytree(HERE, to, ignore=shutil.ignore_patterns('target', 'changes', '__pycache__'))
    for n in range(1, step + 1):
        for f in (HERE / 'changes' / NAMES[n]).rglob('*'):
            if f.is_dir() or (tests is not None and n > tests and 'test' in f.parts): continue
            into = to / f.relative_to(HERE / 'changes' / NAMES[n]); into.parent.mkdir(parents=True, exist_ok=True); shutil.copy(f, into)
    (to / 'STEP').write_text(str(step))

def mvn(where, *goals): return subprocess.run(['mvn', *(['-o'] if os.environ.get('OFFLINE') else []), '-B', '-ntp', '-fae', *goals], cwd=where, capture_output=True, text=True).stdout

def files(root): return {f.relative_to(root): f for m in MODULES for f in (root / m).rglob('*') if f.is_file() and 'target' not in f.parts}

def kind(f): return '시험' if 'test' in f.parts else '업무' if f.suffix == '.java' else '표·설정·견본'

def diff():
    for n in 1, 2, 3:
        a, b = files(ROOT / str(n - 1)), files(ROOT / str(n))
        print(f'[변경 {n}. {WORDS[n]}]\n{pad("모듈", 12)}{pad("업무 고침", 11)}{pad("업무 새로", 11)}{pad("표·설정·견본", 14)}{pad("시험", 6)}더한 줄  뺀 줄')
        for m in MODULES:
            seen = {'업무': [0, 0], '표·설정·견본': [0, 0], '시험': [0, 0]}; plus = minus = 0
            for f, path in sorted(b.items()):
                if f.parts[0] != m: continue
                old, new = (a[f].read_text().splitlines() if f in a else []), path.read_text().splitlines()
                if old == new and f in a: continue
                seen[kind(f)][f not in a] += 1
                for line in difflib.unified_diff(old, new, lineterm='', n=0): plus += line[0] == '+' and line[:3] != '+++'; minus += line[0] == '-' and line[:3] != '---'
            if plus + minus: print(f'{pad(m, 12)}{seen["업무"][0]:<11}{seen["업무"][1]:<11}{sum(seen["표·설정·견본"]):<14}{sum(seen["시험"]):<6}{plus:<9}{minus}')

def old():
    def one(n):
        to = ROOT / f'{n}-old'; copy(n, to, tests=n - 1); out = mvn(to, 'test', '-Dmaven.test.failure.ignore=true'); lines = []
        for m in MODULES[:4]:
            broken = sorted(set(re.findall(rf'ERROR.*/{m}/src/test/java/\S*?(\w+)\.java', out))); reports = [x.read_text() for x in (to / m / 'target/surefire-reports').glob('*.xml')]
            failed = [t for x in reports for t in re.findall(r'<testcase name="([^"]+?)(?:\{[^"]*)?" [^>]*[^/]>\s*<(?:failure|error)', x)]
            if broken: lines.append(f'  {pad(m, 11)}컴파일 안 됨: {", ".join(broken)}')
            for t in failed: lines.append(f'  {pad(m, 11)}실패: {t.split("(")[0]}')
        return f'[변경 {n}. {WORDS[n]}] 새 코드에 옛 시험\n' + ('\n'.join(lines) or '  걸린 시험이 없어요')
    with ThreadPoolExecutor(3) as pool: print('\n'.join(pool.map(one, (1, 2, 3))))

def tests():
    def one(n):
        out = mvn(ROOT / str(n), 'test', '-Dmaven.test.failure.ignore=true'); total = re.findall(r'Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: \d+$', out, re.M)
        return f'{pad(WORDS[n], 14)}' + '  '.join(f'{m} {t}건' + (f' 중 {int(f) + int(e)}건 실패' if int(f) + int(e) else '') for m, (t, f, e) in zip(MODULES, total))
    with ThreadPoolExecutor(2) as pool: print('\n'.join(pool.map(one, range(4))))

if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else ''
    if what == 'make':
        for n in range(4): copy(n, ROOT / str(n))
        with ThreadPoolExecutor(2) as pool: outs = list(pool.map(lambda n: mvn(ROOT / str(n), 'process-classes'), range(4)))
        print('\n'.join(f'사본 {n} {pad(WORDS[n], 14)}{"컴파일됨" if "BUILD SUCCESS" in o else "실패"}' for n, o in enumerate(outs)))
    elif what in ('diff', 'old', 'tests'): globals()[what]()
    else: print(__doc__)

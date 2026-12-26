"""36장: 경로 필터와 필수 검사(G01), 동시 실행 정책. GitHub 문서에 적힌 규칙을 옮긴 셈이에요. 진짜 GitHub에서 돌린 것이 아니에요"""
import re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent.parent)); from table import flush

#region paths
def rule(p):                                  # **는 폴더까지, *는 한 폴더 안에서만
    return re.compile(re.escape(p).replace(r'\*\*', '.*').replace(r'\*', '[^/]*') + '$')

def runs(changed, paths):                     # 바뀐 파일이 하나라도 맞으면 돌아요
    return any(rule(p).match(f) for f in changed for p in paths)

def required(started, passed):                # 필수 검사로 지정한 이름의 상태
    if not started: return '기다림: 병합 못 함'
    return '성공' if passed else '실패: 병합 못 함'
#endregion paths

text = (Path(__file__).parent.parent / 'lab08/.github/workflows/ci.yml').read_text()
P = re.findall(r'"([^"]+)"', re.search(r'paths: \[(.*)\]', text).group(1))
print('ci.yml의 paths:', ', '.join(P), end='\n\n')
rows = [['바뀐 파일', '워크플로', '필수가 이 워크플로면', 'job만 건너뛰면']]
for f in ('demo/src/main/java/lab/RideApp.java', 'demo/README.md', 'README.md', 'build-common/versions.xml', '.github/workflows/ci.yml'):
    r = runs([f], P); rows.append([f, '돌아요' if r else '안 돌아요', required(r, True), '성공' if r else '건너뜀 = 성공'])
flush(rows)

print('\n[1분마다 셋이 와요. 하나에 5분 걸려요]')
def policy(cancel, queue):
    out, running, waiting = {}, None, []
    for t, n in ((0, 'A'), (1, 'B'), (2, 'C')):
        if running is None: running = (n, t)
        elif cancel: out[running[0]] = f'{t}분에 취소'; running = (n, t)
        else:
            if waiting and queue == 'single': out[waiting.pop()] = f'{t}분에 취소 (시작도 못 함)'
            waiting.append(n)
    end = running[1] + 5; out[running[0]] = f'{end}분에 끝'
    for n in waiting: end += 5; out[n] = f'{end}분에 끝'
    return [out[n] for n in 'ABC']
rows = [['정책', 'A', 'B', 'C'], ['cancel-in-progress: true', *policy(True, 'single')], ['적지 않음 (queue: single)', *policy(False, 'single')], ['queue: max', *policy(False, 'max')]]
flush(rows)

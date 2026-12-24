#!/usr/bin/env python3
"""명령어 사전의 버전과 빠르기를 서버의 COMMAND DOCS와 견주고, 표의 명령을 정말 쳐 봤는지 확인해요.

    python3 verify/dictionary.py

사전은 사람이 쓴 글이라 옮겨 적다 틀릴 수 있어요. 그래서 서버가 스스로 말하는 값과 따로 견줘요.
"""
import json, re, subprocess, sys
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent
NOTE = LAB.parent / 'RD_명령어_사전.md'

def docs():
    out = subprocess.run(['docker', 'run', '--rm', '--network', 'none', 'redis:8.2.13', 'sh', '-c', "redis-server --save '' > /dev/null & until redis-cli PING 2> /dev/null | grep -q PONG; do sleep 0.1; done; redis-cli --json COMMAND DOCS"], capture_output=True, text=True)
    flat = {}
    for name, d in json.loads(out.stdout).items():
        flat[name] = d
        for sub, v in (d.get('subcommands') or {}).items(): flat[sub.replace('|', ' ')] = v
    return flat

def shape(text):
    """O( ) 안을 글자 이름과 빈칸 없이. O(log(N)+M)과 O(log N + M)을 같게 봐요."""
    t = re.sub(r'log\((\w)\)', r'log\1', re.sub(r'[\\ ]', '', text))
    t = re.sub(r'N\*logN', 'NlogN', re.sub(r'M\*logN', 'MlogN', re.sub(r'logN\*M', 'MlogN', t)))
    return re.findall(r'O\((?:[^()]|\([^)]*\))*\)', t)

def main():
    if not NOTE.exists(): sys.exit(f'{NOTE.name}가 실습 폴더 옆에 없어요. 교재 폴더째 받아서 돌려 주세요.')
    server, bad, seen, checked = docs(), [], set(), 0
    typed = {f: f.read_text(encoding='utf-8') for f in sorted((LAB / '기록' / 'cli').glob('dict-*.txt'))}
    said = '\n'.join(typed.values()).upper()
    every = '\n'.join(f.read_text(encoding='utf-8') for f in (LAB / '기록').rglob('*.txt'))
    errors = 0
    for line in NOTE.read_text(encoding='utf-8').splitlines():
        cell = re.split(r'(?<!\\)\|', line)
        if not re.match(r'\| `[A-Z]', line) or len(cell) not in (6, 7): continue
        names = [re.match(r'[A-Z][A-Z_-]*(?: [A-Z-]{2,}(?= |$))?', c)[0] for c in re.findall(r'`([A-Z][^`]*)`', cell[1])]
        if len(cell) == 6 and not names[0].startswith('SENTINEL'):              # 오류 표: 책의 어느 기록에든 정말 나왔는지
            for name in names:
                errors += 1
                if not re.search(rf'(?<![\w]){name} ', every): bad.append(f'{name}: 이 오류를 본 기록이 없어요')
            continue
        for name in names:
            key = name.lower() if name.lower() in server else name.split()[0].lower()
            shown = name if name.lower() in server or name.startswith('SENTINEL') else name.split()[0]
            seen.add(shown)
            if not re.search(rf'^(?:\S*> |\$ .*REDIS-CLI ){re.escape(shown)}\b', said, re.M): bad.append(f'{shown}: 쳐 본 기록이 없어요')
            if len(cell) == 6: continue                                  # Sentinel은 서버의 명령 목록에 없어요
            speed, _, since = cell[3].partition('·'); d = server[key]; checked += 1
            if name == names[0] and d['since'] != since.strip(): bad.append(f'{shown}: 버전이 {since.strip()}라고 적혔는데 서버는 {d["since"]}')
            mine, real = shape(speed), shape(d.get('complexity', ''))
            lost = [o for o in mine if o not in real and not (o.replace('M', 'N') in real)]
            if name == names[0] and mine and real and lost: bad.append(f'{shown}: {lost}라고 적혔는데 서버는 {d["complexity"][:90]}')
            if name == names[0] and '슬롯' not in line and re.search(r'키 …|키 새키|새키|새이름', cell[1]) and shown not in ('HSET',) and '필드' not in cell[1] and '값 …' not in cell[1]: bad.append(f'{shown}: 키가 여럿인데 슬롯 표시가 없어요')
    print(f'사전의 명령 {len(seen)}개, 버전과 빠르기를 견준 것 {checked}개, 정말 본 오류 {errors}종, 친 기록 {len(typed)}묶음')
    print('\n'.join(bad) or '모두 서버의 말과 같아요'); sys.exit(1 if bad else 0)

if __name__ == '__main__': main()

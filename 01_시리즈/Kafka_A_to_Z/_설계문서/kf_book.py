#!/usr/bin/env python3
"""Kafka A to Z 원고 도구.

  python3 -I kf_book.py fill    코드와 실행 기록을 본문에 채우고 {{NN}} 링크를 풀어요
  python3 -I kf_book.py check   링크, 굵은 글씨, 장 구성, 표, 그림을 검사해요
  python3 -I kf_book.py merge   올인원 합본을 만들어요
  python3 -I kf_book.py all     셋을 차례로 해요

본문의 코드 블록은 여는 줄에 출처를 적어요. 채워진 내용을 손으로 고치면 다음 fill에서 덮여요.
  ```java src=LocalProbe                _실습의 LocalProbe.java 전체
  ```java src=StaleCache#aside          '// #region aside' 구역
  ```lua src=guard.lua                  _실습의 guard.lua 전체 (구역은 '-- #region 이름')
  ```text out=cli/00-first lines=1-8    _실습/기록/cli/00-first.txt의 1~8줄
  ```text out=cli/04-shapes part=2      그 기록의 둘째 토막(빈 줄이나 '# 설명'으로 나뉜 것)
접힌 상자 안에서는 줄마다 앞에 '> '를 붙여 적어요.
링크: {{12}} 장, {{ex-12}} 연습문제, {{sol-12}} 해설, {{iv-12}} 면접 질문, {{C03}} 검증 기록의 시나리오
"""
import re
import sys
import textwrap
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAB = ROOT / '_실습'
PARTS = [
    ('1부', '한 번 반납한 사건을 따라가다', range(0, 4)),
    ('2부', '저장된 로그를 직접 읽다', range(4, 8)),
    ('3부', '보내는 쪽의 성공 조건', range(8, 12)),
    ('4부', '누구에게 어떤 순서로 보일까', range(12, 16)),
    ('5부', '읽은 위치와 끝낸 위치', range(16, 20)),
    ('6부', '한 번 처리했다는 말의 범위', range(20, 24)),
    ('7부', 'DB와 Kafka 사이의 빈틈', range(24, 28)),
    ('8부', 'Java와 Spring에서 동작을 확인하다', range(28, 32)),
    ('9부', '실패한 레코드를 다루다', range(32, 36)),
    ('10부', '사건에서 상태와 통계를 만들다', range(36, 40)),
    ('11부', '브로커와 컨트롤러가 고장 났을 때', range(40, 44)),
    ('12부', '지연과 비용과 접근 권한과 복구', range(44, 48)),
    ('13부', '돌멩이 서비스 통합 프로젝트', range(48, 52)),
]
def part_file(p): return f'KF-{p[0]}_' + p[1].replace(' ', '_')
CHAPTER_FILE = {n: part_file(p) for p in PARTS for n in p[2]}
FRONT = ['KF_학습_로드맵', 'KF_실습_안내']
BACK = ['KF_연습문제', 'KF_연습문제_해설', 'KF_면접_질문', 'KF_설계_결정문', 'KF_장애_대응서', 'KF_버전별_설정표', 'KF_용어_사전', 'KF_검증_기록과_참고자료']
MERGED = 'Kafka_All_in_One'
NOTES = FRONT + [part_file(p) for p in PARTS] + BACK
REQUIRED = ['먼저 답부터', '어떤 일이 있었나요', '입력과 기대값', '실행 직전', '실행 직후', '일부러 깨 봐요', '고치고 다시 재요', '무엇을 고를까', '스스로 확인하기', '출처']
LINKS = {'ex': ('KF_연습문제', '연습문제'), 'sol': ('KF_연습문제_해설', '해설'), 'iv': ('KF_면접_질문', '면접 질문')}
BUILD_DIRS = {'build', '.gradle', 'node_modules', '.runtime'}

_sources = {}
def source(name):
    """이름으로 _실습의 파일을 찾아요. 같은 이름이 여럿이면 'fee-lab/FeePolicy'처럼 경로의 한 조각을 앞에 붙여요."""
    if not _sources:
        for ext in ('redis', 'conf', 'csv', 'java', 'kt', 'kts', 'sql', 'yaml', 'yml', 'sh', 'js', 'json', 'txt', 'lua', 'properties', 'py', 'http', 'proto', 'avsc'):
            for f in sorted(LAB.rglob(f'*.{ext}')):
                rel = f.relative_to(LAB).parts
                if BUILD_DIRS & set(rel) or rel[0] == '기록': continue
                _sources.setdefault(f.stem if ext in ('java', 'kt') else f.name, []).append(f)
    *where, last = name.split('/')
    found = [f for f in _sources.get(last, []) if all(w in f.relative_to(LAB).parts for w in where)]
    if len(found) != 1: raise SystemExit(f'소스가 {len(found)}개예요: {name} ' + ' '.join(str(f.relative_to(LAB)) for f in found))
    return found[0]

def excerpt(spec):
    name, _, region = spec.partition('#')
    f = source(name)
    lines = f.read_text(encoding='utf-8').splitlines()
    if region:
        start = [i for i, l in enumerate(lines) if re.search(rf'(//|--|#) #region {re.escape(region)}\s*$', l)]
        if len(start) != 1: raise SystemExit(f'구역을 못 찾았어요: {spec}')
        depth, end = 0, None
        for i in range(start[0], len(lines)):
            depth += ('#region' in lines[i]) - ('#endregion' in lines[i])
            if depth == 0: end = i; break
        lines = lines[start[0] + 1:end]
    elif f.suffix in ('.java', '.kt') and 'standalone' not in f.relative_to(LAB).parts[:1]:
        body = [i for i, l in enumerate(lines) if l.strip() and not re.match(r'(package|import)\b', l)]
        lines = lines[body[0]:]
    out, skip = [], False
    for l in lines:                         # 기록용 줄('// 기록'으로 끝나는 줄)과 구역 표시는 본문에서 빼요
        if '#region' in l or '#endregion' in l or re.search(r'(//|--|#) 기록$', l.rstrip()): continue
        out.append(l.rstrip())
    text = textwrap.dedent('\n'.join(out)).strip('\n')
    text = '\n'.join(tidy(l) for l in text.split('\n'))
    return re.sub(r'\n{3,}', '\n\n', text)

# 10배 한 정수로 더해요. 1.7을 더하면 파이썬 버전(3.11까지와 3.12부터)마다 끝자리가 달라 줄바꿈이 바뀌어요
def columns(line): return sum(17 if unicodedata.east_asian_width(c) in 'WF' else 10 for c in line) / 10
def tidy(line):
    """본문 너비(80칸)를 넘는 줄의 꼬리 주석은 간격을 줄이고, 그래도 넘으면 윗줄로 올려요. 코드는 바꾸지 않아요."""
    m = re.match(r'^(\s*)(\S.*?)\s{2,}((?://|--) .*)$', line)
    if columns(line) <= 80 or not m: return line
    short = f'{m[1]}{m[2]}  {m[3]}'
    return short if columns(short) <= 80 else f'{m[1]}{m[3]}\n{m[1]}{m[2]}'

def record(spec):
    f = LAB / '기록' / (spec + '.txt')
    if not f.exists(): raise SystemExit(f'실행 기록이 없어요: {f}')
    text = f.read_text(encoding='utf-8').rstrip('\n')
    return text


def pieces(text):
    """기록을 토막으로 나눠요. 빈 줄이 나오거나 '# 설명' 줄이 시작하면 새 토막이에요. 1부터 세요."""
    out = [[]]
    for l in text.split('\n'):
        if not l.strip(): out.append([]); continue
        if l.startswith('# ') and any(not x.startswith('# ') for x in out[-1]): out.append([])
        out[-1].append(l)
    return ['\n'.join(x) for x in out if x]

# out 뒤에 lines=3-8을 적으면 기록의 그 줄만, part=2나 part=2-3을 적으면 그 토막만 실어요
FENCE = re.compile(r'^(> )?```(\w+) (src|out)=(\S+)( (lines|part)=(\d+)(?:-(\d+))?)?[^\n]*\n(.*?)^(?:> )?```$', re.S | re.M)
def fill_text(text):
    def one(m):
        body = excerpt(m[4]) if m[3] == 'src' else record(m[4])
        if m[5]:
            a, z = int(m[7]) - 1, int(m[8] or m[7])
            cut = body.split('\n') if m[6] == 'lines' else pieces(body)
            if z > len(cut): raise SystemExit(f'기록이 그보다 짧아요: {m[4]}{m[5]} (끝은 {len(cut)})')
            body = ('\n' if m[6] == 'lines' else '\n\n').join(cut[a:z])
        body = body.strip('\n')   # 기록이 빈 줄로 시작해도 본문에서는 첫 줄부터
        whole = f'```{m[2]} {m[3]}={m[4]}{m[5] or ""}\n{body}\n```'
        return re.sub(r'^', '> ', whole, flags=re.M) if m[1] else whole
    text = FENCE.sub(one, text)
    text = re.sub(r'\{\{(\d\d)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^kf-{m[1]}|{m[1]}장]]', text)
    text = re.sub(r'\{\{(ex|sol|iv)-(\d\d)\}\}', lambda m: f'[[{LINKS[m[1]][0]}#^{m[1]}-{m[2]}|{LINKS[m[1]][1]} {m[2]}]]', text)
    text = re.sub(r'\{\{([A-G]\d\d)\}\}', lambda m: f'[[KF_검증_기록과_참고자료#^{m[1].lower()}|{m[1]}]]', text)
    # 표 안의 링크는 |를 \\|로 적어야 칸이 갈라지지 않아요
    return re.sub(r'^\|.*$', lambda m: re.sub(r'\[\[([^\]|\\]*)\|([^\]]*)\]\]', lambda k: f'[[{k[1]}\\|{k[2]}]]', m[0]), text, flags=re.M)

GROUPS = {'A': '첫 레코드와 같은 자리 다시 읽기', 'B': '1,000점, 1,400점, 1,200점', 'C': '파티션을 맡는 일과 끝내는 일',
          'D': 'Kafka 안의 트랜잭션과 그 바깥', 'E': 'Spring Boot와 실패한 레코드', 'F': '집계와 상태와 외부 연동', 'G': '세 대의 브로커와 운영'}
def chapters():
    """장 번호, 제목, 본문을 차례로 줘요."""
    for f in sorted(ROOT.glob('KF-*부_*.md'), key=lambda f: int(re.search(r'KF-(\d+)부', f.name)[1])):
        for piece in re.split(r'^(?=## \d\d장\. )', f.read_text(encoding='utf-8'), flags=re.M)[1:]:
            m = re.match(r'## (\d\d)장\. (.*?) \^kf-', piece); yield m[1], m[2], piece

def scenario_map(box):
    """장마다 어떤 시나리오가 있는지. 카드의 '관련 장과 파일'에서 모아요."""
    where = {}
    for f in sorted(box.glob('KF_카드_[A-G]0*.md')):
        row = next(r for r in f.read_text(encoding='utf-8').split('\n') if r.startswith('관련 장과 파일'))
        for ch in dict.fromkeys(re.findall(r'\{\{(\d\d)\}\}', row)): where.setdefault(ch, []).append(f'{{{{{f.stem[-3:]}}}}}')
    where |= dict.fromkeys(('49', '50'), ['[[KF_검증_기록과_참고자료#^vf-capstone|인수 조건]]'])
    return '| 장 | 물음 | 시나리오 |\n|---|---|---|\n' + '\n'.join(f"| {{{{{n}}}}} | {q} | {', '.join(where.get(n, [])) or '본문의 실험'} |" for n, q, _ in chapters())

SITES = (('Apache Kafka 4.2 문서', 'kafka.apache.org'), ('Kafka의 제안서와 이슈', 'cwiki.apache.org issues.apache.org'), ('Spring', 'docs.spring.io spring.io'),
         ('PostgreSQL, Debezium', 'www.postgresql.org debezium.io'), ('스키마', 'avro.apache.org protobuf.dev docs.confluent.io'), ('그 밖', ''))
def sources():
    """장마다의 링크를 원문별로 모아요. 이름은 처음 적은 것을 써요."""
    names, used = {}, {}
    for n, _, body in chapters():
        for name, url in re.findall(r'(?<!!)\[([^\]]+)\]\((https?://[^)]+)\)', body):
            names.setdefault(url, name); used.setdefault(url, []).append(n) if n not in used.get(url, []) else None
    known = ' '.join(s for _, s in SITES).split(); out = []
    for title, sites in SITES:
        rows = sorted((names[u], u) for u in names if (u.split('/')[2] in sites.split() if sites else u.split('/')[2] not in known))
        out.append(f'### {title}\n\n| 원문 | 쓴 장 |\n|---|---|\n' + '\n'.join(f"| [{a}]({u}) | {', '.join(f'{{{{{n}}}}}' for n in used[u])} |" for a, u in rows))
    return '\n\n'.join(out)

def cards():
    """_설계문서/카드의 시나리오 카드를 모아 검증 기록 노트를 만들어요. 앞말과 뒷말도 같은 폴더에 있어요."""
    box = Path(__file__).parent / '카드'
    if not (box / 'KF_카드_앞말.md').exists(): return
    out, group = [(box / 'KF_카드_앞말.md').read_text(encoding='utf-8').rstrip()], ''
    for f in sorted(box.glob('KF_카드_[A-G]0*.md')):
        name = f.stem[-3:]
        if name[0] != group: group = name[0]; out.append(f'## 실습 {group} · {GROUPS[group]}')
        title, *rows = f.read_text(encoding='utf-8').strip().split('\n')
        rows = [r.split(': ', 1) for r in rows if r.strip()]
        out.append(f'### {name} · {title} ^{name.lower()}\n\n| 항목 | 내용 |\n|---|---|\n' + '\n'.join(f'| {k} | {v} |' for k, v in rows))
    if (box / 'KF_카드_뒷말.md').exists(): out.append((box / 'KF_카드_뒷말.md').read_text(encoding='utf-8').rstrip()
        .replace('@@연결표@@', scenario_map(box)).replace('@@원문@@', sources()))
    f, new = ROOT / 'KF_검증_기록과_참고자료.md', fill_text('\n\n'.join(out) + '\n')
    if not f.exists() or f.read_text(encoding='utf-8') != new: f.write_text(new, encoding='utf-8'); print('채움 검증 기록')

def fill():
    cards()
    for n in NOTES:
        f = ROOT / (n + '.md')
        if f.exists():
            old = f.read_text(encoding='utf-8'); new = fill_text(old)
            if new != old: f.write_text(new, encoding='utf-8'); print('채움', n)

def strip_code(t):
    t = re.sub(r'^(?:> )?(```|~~~).*?^(?:> )?\1\s*$', '', t, flags=re.S | re.M)
    return re.sub(r'`[^`\n]*`', '코드', t)

PICTURE = re.compile(r'!\[\[([^\]|]+\.svg)(?:\|\d+)?\]\]')
def first_screen(c):
    """장의 첫 화면이 네 가지 순서를 지키는지 봐요. 빠진 것의 이름을 돌려줘요."""
    head = re.split(r'^### ', c, flags=re.M)
    if len(head) < 2 or head[0].count('\n') > 2 or not head[1].startswith('먼저 답부터'): return '제목 바로 아래의 "먼저 답부터"'
    body = head[1].split('\n', 1)[1].strip()
    if not re.match(r'\*\*[^\n]+\*\*[^\n]*\n\n(!\[\[|```mermaid)', body): return '한 문장 답과 바로 이어지는 대표 그림'
    rest = re.sub(r'\A[^\n]+\n\n(!\[\[[^\n]+|```mermaid.*?^```)\s*', '', body, flags=re.S | re.M)
    return '' if re.fullmatch(r'(- [^\n]+\n?){3}\s*', rest) else '기억할 세 줄'

def pictures(texts, bad):
    """그림 파일이 있는지, 쓰지 않는 그림이 남았는지, 글자가 작지 않은지 봐요."""
    used = set()
    for n, t in texts.items():
        for name in PICTURE.findall(strip_code(t)):
            used.add(name); f = ROOT / 'assets' / name
            if not f.exists(): bad.append(f'{n}: 그림 파일이 없어요 {name}'); continue
            sizes = [float(x) for x in re.findall(r'font-size="([\d.]+)"', f.read_text(encoding='utf-8'))]
            if sizes and min(sizes) * 700 / 720 < 12: bad.append(f'{n}: 그림의 글자가 작아요 {name}')
    for f in (ROOT / 'assets').glob('*.svg'):
        if f.name not in used: bad.append(f'쓰지 않는 그림이 있어요 {f.name}')

def anchors_of(t): return re.findall(r' \^([\w-]+)\s*$', strip_code(t), re.M)

def check(only=None):
    bad, soon, anchors, texts = [], set(), {}, {}
    for n in NOTES + [MERGED]:
        f = ROOT / (n + '.md')
        if f.exists():
            texts[n] = f.read_text(encoding='utf-8')
            ids = anchors_of(texts[n]); anchors[n] = set(ids)
            for i in set(ids):
                if ids.count(i) > 1: bad.append(f'{n}: 겹친 식별자 ^{i}')
    for n, t in texts.items():
        if fill_text(t) != t and n != MERGED: bad.append(f'{n}: fill을 다시 해야 해요')
        if len(re.findall(r'^(?:> )?```', t, re.M)) % 2: bad.append(f'{n}: 닫히지 않은 코드 블록')
        if n != MERGED:
            for k in re.finditer(r'^(> )?```(\w+) src=\S+\n(.*?)^(?:> )?```$', t, re.S | re.M):
                for l in k[3].splitlines():
                    l = l[2:] if k[1] else l
                    if columns(l) > (122 if k[1] else 81): bad.append(f'{n}: 코드가 화면보다 넓어요({columns(l):.0f}칸): {l.strip()[:60]}')
            for k in [] if not re.match(r'KF-\d+부', n) else re.finditer(r'^```text out=(java|cli|first|streaming|spring|capstone)/\S+[^\n]*\n(.*?)^```$', t, re.S | re.M):     # 접지 않은 실행 결과
                for l in k[2].splitlines():
                    if columns(l) > 81: bad.append(f'{n}: 실행 결과가 화면보다 넓어요({columns(l):.0f}칸): {l.strip()[:60]}')
        body = strip_code(t)
        for m in re.finditer(r'(?<!!)\[\[([^\]|#]*)(?:#(\^?)([^\]|\\]+))?', body):
            target, anchor = m[1].strip('\\') or n, m[3]
            if target in texts:
                if m[2] and anchor not in anchors[target]: (soon.add if (target != n or '검증' in n or n == MERGED) and target in NOTES + [MERGED] else bad.append)(f'{n}: 없는 식별자 {m[0]}')
            elif target.startswith('KF') and not list(ROOT.rglob(target + '.md')): soon.add(f'{target} 노트')
        if '{{' in body: bad.append(f'{n}: 풀리지 않은 링크 {{{{')
        for line in body.splitlines():
            if re.search(r'[^\s*][.,!?)"\'’”%\]`]\*\*[가-힣]', line) and re.search(r'\*\*[^*]+[.,!?)"\'’”%\]`]\*\*[가-힣]', line):
                bad.append(f'{n}: 굵은 글씨가 깨져요: {line.strip()[:70]}')
            if line.count('**') % 2: bad.append(f'{n}: 짝이 안 맞는 별표: {line.strip()[:70]}')
            if len(re.findall(r'(?<!~)~(?!~)', line)) > 1: bad.append(f'{n}: 한 줄에 ~가 둘: {line.strip()[:70]}')
            if re.search(r'(습니다|합니다|입니다)[.\s]', re.sub(r'"[^"]*"', '', line)) and not line.lstrip().startswith(('>', '### ', '#### ')): bad.append(f'{n}: 해요체 아님: {line.strip()[:70]}')
            plain = re.sub(r'"[^"]*"', '', line)
            if n != MERGED and re.search(r'[①-⑫]\s*(?:은|는|이|가|을|를|과|와|에|의|도|만|처럼|까지|부터|번)|(?<!\d)\d번(?:째)? (?:줄|방법|경우|순서|그림|칸)|(?:첫|두|세|네|다섯) ?번째 (?:방법|경우|줄|그림|순서)[은는이가을를에의도]', plain):
                bad.append(f'{n}: 번호로 되불러요: {line.strip()[:70]}')
            if '—' in line: bad.append(f'{n}: 줄표: {line.strip()[:70]}')
        rows = t.splitlines()
        for i, l in enumerate(rows):          # 표의 칸 수
            if re.match(r'^\|[-: |]+\|$', l) and i:
                cols = lambda s: len(re.findall(r'(?<!\\)\|', re.sub(r'`[^`]*`', lambda m: m[0].replace('|', ''), s)))
                for j in range(i - 1, len(rows)):
                    if not rows[j].startswith('|'): break
                    if cols(rows[j]) != cols(l): bad.append(f'{n}: 표 칸 수가 달라요: {rows[j][:60]}')
    pictures(texts, bad)
    for p in PARTS:
        n = part_file(p)
        if n not in texts: soon.add(f'{n} 노트'); continue
        chapters = re.split(r'^## (?=\d\d장)', texts[n], flags=re.M)[1:]
        found = [int(c[:2]) for c in chapters]
        if found != list(p[2]): soon.add(f'{n}: 지금 있는 장 {found}')
        for c in chapters:
            for need in REQUIRED:
                if not re.search(rf'^####? .*{need}', c, re.M): bad.append(f'{n} {c[:2]}장: "{need}" 절이 없어요')
            if len(PICTURE.findall(c)) + c.count('```mermaid') < 3: bad.append(f'{n} {c[:2]}장: 그림이 3개보다 적어요')
            lack = first_screen(c)
            if lack: bad.append(f'{n} {c[:2]}장: 첫 화면에 {lack}이(가) 없어요')
            if not re.search(r'^\|', c, re.M): bad.append(f'{n} {c[:2]}장: 표가 없어요')
            for word in ('핵심 세 문장', '직접 바꿔 볼 과제', '면접 질문', '이 책을 덮을 기준' if c[:2] == '51' else '다음 장', '직접 실행', '증거의 수준'):
                if word not in c: bad.append(f'{n} {c[:2]}장: "{word}"가 없어요')
    for f in ('KF_연습문제', 'KF_연습문제_해설', 'KF_면접_질문'):
        if f in texts:
            k = len(re.findall(r'^### ', texts[f], re.M)); print(f'{f}: 문항 {k}개')
            if k < 52: soon.add(f'{f}: 문항이 52개보다 적어요({k})')
    bad = list(dict.fromkeys(bad))
    if soon: print('아직 안 쓴 것:', *sorted(soon), sep='\n  ')
    print('\n'.join(bad) or '검사 통과'); print(f'노트 {len(texts)}개, 문제 {len(bad)}건')
    return not bad

def merge():
    out = ['---', 'tags: [infra, spring]', '---', '# Kafka A to Z: 반납은 한 번인데 마일리지는 왜 두 번 들어왔을까?', '',
           '> [!abstract] 이 문서는 열세 부와 부록을 한 권으로 합친 책이에요',
           '> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `kf_book.py merge`를 실행해 주세요.', '', '## 전체 목차', '']
    bodies = []
    for n in NOTES:
        f = ROOT / (n + '.md')
        if not f.exists(): continue
        t = re.sub(r'\A---\n.*?\n---\n', '', f.read_text(encoding='utf-8'), flags=re.S)
        t = re.sub(r'^(이전: |\[\[KF_학습_로드맵\|학습 로드맵\]\] ·).*?$', '', t, flags=re.M)
        title = re.search(r'^# (.+?)(?: \^[\w-]+)?$', t, re.M)[1]
        top = 'top-' + str(NOTES.index(n))
        out.append(f'- [[#^{top}|{title}]]')
        for m in re.finditer(r'^## (\d\d장\. .+?) \^(kf-\d\d)$', t, re.M): out.append(f'  - [[#^{m[2]}|{m[1]}]]')
        parts = re.split(r'(^```.*?^```$)', t, flags=re.S | re.M)
        for i in range(0, len(parts), 2):
            x = re.sub(r'^(#{1,5}) ', r'#\1 ', parts[i], flags=re.M)
            x = re.sub(r'^## (.+?)(?: \^[\w-]+)?$', rf'## \1 ^{top}', x, count=1, flags=re.M) if i == 0 else x
            for k in NOTES:
                x = x.replace(f'[[{k}#', '[[#').replace(f'[[{k}\\|', f'[[#^top-{NOTES.index(k)}\\|')
                x = x.replace(f'[[{k}|', f'[[#^top-{NOTES.index(k)}|').replace(f'[[{k}]]', f'[[#^top-{NOTES.index(k)}|{k}]]')
            parts[i] = x.replace(f'한 권으로 읽기 [[{MERGED}]]', '한 권으로 읽기는 지금 이 문서예요')
        bodies.append(''.join(parts).strip())
    text = '\n'.join(out) + '\n\n---\n\n' + '\n\n---\n\n'.join(bodies) + '\n'
    (ROOT / (MERGED + '.md')).write_text(text, encoding='utf-8')
    print(f'합본 {len(text):,}자, {len(text.encode()):,}바이트')

if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    if what in ('fill', 'all'): fill()
    if what in ('merge', 'all'): merge()
    if what in ('check', 'all'): sys.exit(0 if check() else 1)

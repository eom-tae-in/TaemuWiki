#!/usr/bin/env python3
"""동시성 & 데이터 정합성 A to Z 원고 도구.

  python3 -I cc_book.py fill    코드와 실행 기록을 본문에 채우고 {{NN}} 링크를 풀어요
  python3 -I cc_book.py check   링크, 굵은 글씨, 장 구성, 표, 그림을 검사해요
  python3 -I cc_book.py merge   올인원 합본을 만들어요
  python3 -I cc_book.py all     셋을 차례로 해요

본문의 코드 블록은 여는 줄에 출처를 적어요. 채워진 내용을 손으로 고치면 다음 fill에서 덮여요.
  ```java src=OneBike                   _실습의 OneBike.java 전체 (java/ 아래의 한 파일 프로그램은 import까지)
  ```java src=SixOrders#replay          '// #region replay' 구역
  ```text out=java/OneBike-100          _실습/기록/java/OneBike-100.txt
접힌 상자 안에서는 줄마다 앞에 '> '를 붙여 적어요.
링크: {{12}} 장, {{ex-12}} 연습문제, {{sol-12}} 해설, {{iv-12}} 면접 질문, {{T3}} 검증 기록의 시험
"""
import re
import sys
import textwrap
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAB = ROOT / '_실습'
PARTS = [
    ('1부', '눈으로 이해하는 경쟁과 정합성', range(0, 4)),
    ('2부', 'Java 메모리 모델과 동기화', range(4, 8)),
    ('3부', '스레드가 늘어날 때 생기는 실제 문제', range(8, 12)),
    ('4부', '데이터베이스가 보장하는 범위', range(12, 16)),
    ('5부', 'Spring과 JPA의 실제 트랜잭션 경계', range(16, 20)),
    ('6부', 'API와 한 번의 업무 효과', range(20, 24)),
    ('7부', '여러 인스턴스와 분산 환경', range(24, 28)),
    ('8부', '메시지와 캐시에서 정합성 지키기', range(28, 32)),
    ('9부', '서비스 간 복구와 검증 방법', range(32, 36)),
    ('10부', '하나의 서비스를 끝까지 검증하기', range(36, 40)),
]
def part_file(p): return f'CC-{p[0]}_' + p[1].replace(' ', '_')
CHAPTER_FILE = {n: part_file(p) for p in PARTS for n in p[2]}
FRONT = ['CC_학습_로드맵']
BACK = ['CC_한눈_비교표', 'CC_설계_결정_기록', 'CC_연습문제', 'CC_연습문제_해설', 'CC_면접_질문', 'CC_용어_사전', 'CC_검증_기록과_참고자료']
MERGED = 'Concurrency_Data_Consistency_All_in_One'
NOTES = FRONT + [part_file(p) for p in PARTS] + BACK
REQUIRED = ['먼저 답부터', '어떤 일이 있었나요', '실행 직전', '실행 직후', '무엇을 고를까', '스스로 확인하기', '출처']
LINKS = {'ex': ('CC_연습문제', '연습문제'), 'sol': ('CC_연습문제_해설', '해설'), 'iv': ('CC_면접_질문', '면접 질문')}
BUILD_DIRS = {'build', 'bin', '.gradle', 'node_modules'}

_sources = {}
def source(name):
    if not _sources:
        for ext in ('java', 'kt', 'sql', 'yaml', 'yml', 'gradle', 'sh', 'txt', 'lua', 'properties'):
            for f in sorted(LAB.rglob(f'*.{ext}')):
                rel = f.relative_to(LAB).parts
                if BUILD_DIRS & set(rel) or rel[0] == '기록': continue
                _sources.setdefault(f.stem if ext in ('java', 'kt') else f.name, f)
    if name not in _sources: raise SystemExit(f'소스를 못 찾았어요: {name}')
    return _sources[name]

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
    elif f.suffix in ('.java', '.kt') and 'java' not in f.relative_to(LAB).parts[:1]:
        body = [i for i, l in enumerate(lines) if l.strip() and not re.match(r'(package|import)\b', l)]
        lines = lines[body[0]:]
    out, skip = [], False
    for l in lines:                         # 기록용 줄('// 기록'으로 끝나는 줄)과 구역 표시는 본문에서 빼요
        if '#region' in l or '#endregion' in l or re.search(r'(//|--|#) 기록$', l.rstrip()): continue
        out.append(l.rstrip())
    text = textwrap.dedent('\n'.join(out)).strip('\n')
    text = '\n'.join(tidy(l) for l in text.split('\n'))
    return re.sub(r'\n{3,}', '\n\n', text)

def columns(line): return sum(1.7 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in line)
def tidy(line):
    """본문 너비(80칸)를 넘는 줄의 꼬리 주석은 간격을 줄이고, 그래도 넘으면 윗줄로 올려요. 코드는 바꾸지 않아요."""
    m = re.match(r'^(\s*)(\S.*?)\s{2,}((?://|--) .*)$', line)
    if columns(line) <= 80 or not m: return line
    short = f'{m[1]}{m[2]}  {m[3]}'
    return short if columns(short) <= 80 else f'{m[1]}{m[3]}\n{m[1]}{m[2]}'

def record(spec):
    f = LAB / '기록' / (spec + '.txt')
    if not f.exists(): raise SystemExit(f'실행 기록이 없어요: {f}')
    return f.read_text(encoding='utf-8').rstrip('\n')

FENCE = re.compile(r'^(> )?```(\w+) (src|out)=(\S+)[^\n]*\n(.*?)^(?:> )?```$', re.S | re.M)
def fill_text(text):
    def one(m):
        body = excerpt(m[4]) if m[3] == 'src' else record(m[4])
        whole = f'```{m[2]} {m[3]}={m[4]}\n{body}\n```'
        return re.sub(r'^', '> ', whole, flags=re.M) if m[1] else whole
    text = FENCE.sub(one, text)
    text = re.sub(r'\{\{(\d\d):([^}|]+)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^cc-{m[1]}|{m[2]}]]', text)
    text = re.sub(r'\{\{(\d\d)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^cc-{m[1]}|{m[1]}장]]', text)
    text = re.sub(r'\{\{(ex|sol|iv)-(\d\d)\}\}', lambda m: f'[[{LINKS[m[1]][0]}#^{m[1]}-{m[2]}|{LINKS[m[1]][1]} {m[2]}]]', text)
    text = re.sub(r'\{\{(T\d{1,2})\}\}', lambda m: f'[[CC_검증_기록과_참고자료#^{m[1].lower()}|{m[1]}]]', text)
    # 표 안의 링크는 |를 \\|로 적어야 칸이 갈라지지 않아요
    return re.sub(r'^\|.*$', lambda m: re.sub(r'\[\[([^\]|\\]*)\|([^\]]*)\]\]', lambda k: f'[[{k[1]}\\|{k[2]}]]', m[0]), text, flags=re.M)

def fill():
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
            words = [w for h, w in re.findall(r'<text\b([^>]*)>(.*?)</text>', f.read_text(encoding='utf-8'), re.S) if 'class="code"' not in h]
            count = sum(len(re.sub(r'<[^>]+>|&\w+;|\s', '', w)) for w in words)
            if count > 160: bad.append(f'{n}: 그림 {name}의 글이 {count}자예요(160자까지)')
            if 'id="pretendard"' not in f.read_text(encoding='utf-8'): bad.append(f'{n}: 그림 {name}에 글꼴이 없어요')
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
                    if columns(l) > 82: bad.append(f'{n}: 코드가 화면보다 넓어요({columns(l):.0f}칸): {l.strip()[:60]}')
        body = strip_code(t)
        for m in re.finditer(r'(?<!!)\[\[([^\]|#]*)(?:#(\^?)([^\]|\\]+))?', body):
            target, anchor = m[1].strip('\\') or n, m[3]
            if target in texts:
                if m[2] and anchor not in anchors[target]: (soon.add if target != n and target in NOTES else bad.append)(f'{n}: 없는 식별자 {m[0]}')
            elif target.startswith('CC') and not list(ROOT.rglob(target + '.md')): soon.add(f'{target} 노트')
        if '{{' in body: bad.append(f'{n}: 풀리지 않은 링크 {{{{')
        for line in body.splitlines():
            if re.search(r'[^\s*][.,!?)"\'’”%\]]\*\*[가-힣]', line) and re.search(r'\*\*[^*]+[.,!?)"\'’”%\]]\*\*[가-힣]', line):
                bad.append(f'{n}: 굵은 글씨가 깨져요: {line.strip()[:70]}')
            if line.count('**') % 2: bad.append(f'{n}: 짝이 안 맞는 별표: {line.strip()[:70]}')
            if len(re.findall(r'(?<!~)~(?!~)', line)) > 1: bad.append(f'{n}: 한 줄에 ~가 둘: {line.strip()[:70]}')
            if re.search(r'(습니다|합니다|입니다)[.\s]', re.sub(r'"[^"]*"', '', line)) and not line.lstrip().startswith('>'): bad.append(f'{n}: 해요체 아님: {line.strip()[:70]}')
            plain = re.sub(r'"[^"]*"', '', line)
            if n != MERGED and re.search(r'[①-⑫]\s*(?:은|는|이|가|을|를|과|와|에|의|도|만|처럼|까지|부터|번)|(?<!\d)\d번(?:째)? (?:줄|방법|경우|순서|그림|칸)|(?<!모)(?:첫|두|세|네|다섯) ?(?:번째)? (?:방법|경우|줄|그림|순서)[은는이가을를에의도]', plain):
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
            for word in ('핵심 세 문장', '직접 바꿔 볼 과제', '면접 질문', '이 책을 덮어도' if c[:2] == '39' else '다음 장', '직접 실행'):
                if word not in c: bad.append(f'{n} {c[:2]}장: "{word}"가 없어요')
    for f in ('CC_연습문제', 'CC_연습문제_해설', 'CC_면접_질문'):
        if f in texts:
            k = len(re.findall(r'^### ', texts[f], re.M)); print(f'{f}: 문항 {k}개')
            if k < 40: soon.add(f'{f}: 문항이 40개보다 적어요({k})')
    bad = list(dict.fromkeys(bad))
    if soon: print('아직 안 쓴 것:', *sorted(soon), sep='\n  ')
    print('\n'.join(bad) or '검사 통과'); print(f'노트 {len(texts)}개, 문제 {len(bad)}건')
    return not bad

SOURCES = '## 장마다 근거로 삼은 문서'
def sources():
    """장의 출처에 적은 바깥 문서를 검증 기록의 끝에 표로 모아요. 장을 고치면 따라 바뀌어요."""
    rows = []
    for p in PARTS:
        f = ROOT / (part_file(p) + '.md')
        if not f.exists(): continue
        for c in re.split(r'^## (?=\d\d장)', f.read_text(encoding='utf-8'), flags=re.M)[1:]:
            links = dict.fromkeys(re.findall(r'(?<!!)\[([^\[\]]+)\]\((https?://[^)\s]+)\)', c.split('### 출처')[-1]))
            rows.append(f'| {{{{{c[:2]}}}}} | ' + (' · '.join(f'[{t}]({u})' for t, u in links) or '직접 실행한 결과만') + ' |')
    f = ROOT / 'CC_검증_기록과_참고자료.md'; t = f.read_text(encoding='utf-8').split('\n' + SOURCES)[0].rstrip()
    f.write_text(t + '\n\n' + SOURCES + '\n\n주장마다 어느 문서를 봤는지는 각 장의 출처에 있어요. 이 표는 그 문서를 한곳에 모은 것이에요.\n\n| 장 | 문서 |\n|---|---|\n' + '\n'.join(rows) + '\n', encoding='utf-8')

def merge():
    out = ['---', 'tags: [java, spring, database]', '---', '# 동시성 & 데이터 정합성 A to Z: 자전거 한 대에 왜 두 명이 승인됐을까?', '',
           '> [!abstract] 이 문서는 열 부와 부록을 한 권으로 합친 책이에요',
           '> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `cc_book.py merge`를 실행해 주세요.', '', '## 전체 목차', '']
    bodies = []
    for n in NOTES:
        f = ROOT / (n + '.md')
        if not f.exists(): continue
        t = re.sub(r'\A---\n.*?\n---\n', '', f.read_text(encoding='utf-8'), flags=re.S)
        t = re.sub(r'^(이전: |\[\[CC_학습_로드맵\|학습 로드맵\]\] ·).*?$', '', t, flags=re.M)
        title = re.search(r'^# (.+?)(?: \^[\w-]+)?$', t, re.M)[1]
        top = 'top-' + str(NOTES.index(n))
        out.append(f'- [[#^{top}|{title}]]')
        for m in re.finditer(r'^## (\d\d장\. .+?) \^(cc-\d\d)$', t, re.M): out.append(f'  - [[#^{m[2]}|{m[1]}]]')
        parts = re.split(r'(^```.*?^```$)', t, flags=re.S | re.M)
        for i in range(0, len(parts), 2):
            x = re.sub(r'^(#{1,5}) ', r'#\1 ', parts[i], flags=re.M)
            x = re.sub(r'^## (.+?)(?: \^[\w-]+)?$', rf'## \1 ^{top}', x, count=1, flags=re.M) if i == 0 else x
            for k in NOTES:
                x = x.replace(f'[[{k}#', '[[#').replace(f'[[{k}\\|', f'[[#^top-{NOTES.index(k)}\\|')
                x = x.replace(f'[[{k}|', f'[[#^top-{NOTES.index(k)}|').replace(f'[[{k}]]', f'[[#^top-{NOTES.index(k)}|{k}]]')
            parts[i] = x
        bodies.append(''.join(parts).strip())
    text = '\n'.join(out) + '\n\n---\n\n' + '\n\n---\n\n'.join(bodies) + '\n'
    (ROOT / (MERGED + '.md')).write_text(text, encoding='utf-8')
    print(f'합본 {len(text):,}자, {len(text.encode()):,}바이트')

if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    if what in ('fill', 'all'): sources(); fill()
    if what in ('merge', 'all'): merge()
    if what in ('check', 'all'): sys.exit(0 if check() else 1)

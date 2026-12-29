#!/usr/bin/env python3
"""JPA & ORM A to Z 원고 도구.

  python3 -I jpa_book.py fill    코드와 실행 기록을 본문에 채우고 {{NN}} 링크를 풀어요
  python3 -I jpa_book.py check   링크, 굵은 글씨, 장 구성, 표를 검사해요
  python3 -I jpa_book.py merge   통합본을 만들어요
  python3 -I jpa_book.py all     셋을 차례로 해요

본문의 코드 블록은 여는 줄에 출처를 적어요. 채워진 내용을 손으로 고치면 다음 fill에서 덮여요.
  ```java src=Ch00RenameTest#a1     실습의 Ch00RenameTest.java에서 '// #region a1' 구역
  ```java src=Station               파일 전체(package와 import는 뺌)
  ```text out=00-A1                 _실습/기록/mysql/00-A1.txt
  ```text out=postgres/00-A1        다른 DB의 기록
접힌 상자 안에서는 줄마다 앞에 '> '를 붙여 적어요.

장마다 첫 화면(질문, 한 문장 답, 대표 그림, 기억할 세 줄)이 있어야 해요. 그림은 Mermaid와 assets/의 SVG를 모두 인정해요.
그림은 _설계문서/그림/partN.py가 만들어요. 그림 파일을 손으로 고치면 다음에 만들 때 덮여요.
"""
import re
import sys
import textwrap
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAB = ROOT / '_실습'
PARTS = [
    ('1부', '코드 두 줄에서 시작하기', range(0, 4)),
    ('2부', '객체의 생명주기와 트랜잭션 안의 상태', range(4, 8)),
    ('3부', '정확한 엔티티와 키 설계', range(8, 12)),
    ('4부', '관계의 주인과 변경 전파', range(12, 16)),
    ('5부', '조회를 설계하는 도구', range(16, 20)),
    ('6부', '로딩과 N+1과 페이지네이션', range(20, 24)),
    ('7부', '쓰기 경계와 동시성', range(24, 28)),
    ('8부', '운영 가능한 코드로 다듬기', range(28, 32)),
    ('9부', '돌멩이 서비스 통합 실전', range(32, 36)),
]
def part_file(p): return f'JPA-{p[0]}_' + p[1].replace(' ', '_')
CHAPTER_FILE = {n: part_file(p) for p in PARTS for n in p[2]}
FRONT = ['JPA_학습_로드맵']
GUIDE = 'JPA_실습_안내'                     # 이 노트만 _실습 폴더 안에 있어요
BACK = [GUIDE, 'JPA_연습문제', 'JPA_연습문제_해설', 'JPA_한눈_비교표', 'JPA_면접_질문', 'JPA_용어_사전', 'JPA_참고자료와_검증_기록']
MERGED = 'JPA_ORM_A_to_Z_통합본'
NOTES = FRONT + [part_file(p) for p in PARTS] + BACK
def note_path(n): return (LAB if n == GUIDE else ROOT) / (n + '.md')
REQUIRED = ['먼저 답부터', '눈으로 따라가기', '실행 직전', '실행 직후', '틀리기 쉬운 경우', '더 나은 선택', '스스로 확인하기', '출처']

_sources = {}
def source(name):
    if not _sources:
        for ext in ('java', 'kt', 'sql', 'yaml', 'gradle'):
            for f in LAB.rglob(f'*.{ext}'):
                if 'build' not in f.relative_to(LAB).parts[:-1]:
                    _sources.setdefault(f.name if ext not in ('java', 'kt') else f.stem, f)
    if name not in _sources: raise SystemExit(f'소스를 못 찾았어요: {name}')
    return _sources[name]

def excerpt(spec):
    name, _, region = spec.partition('#')
    f = source(name)
    lines = f.read_text(encoding='utf-8').splitlines()
    if region:
        start = [i for i, l in enumerate(lines) if re.search(rf'(//|--|#) #region {re.escape(region)}\s*$', l)]
        if len(start) != 1: raise SystemExit(f'구역을 못 찾았어요: {spec}')
        depth = 0                                    # 구역 안에 작은 구역이 있을 수 있어요
        for end in range(start[0], len(lines)):
            depth += ('#region' in lines[end]) - ('#endregion' in lines[end])
            if depth == 0: break
        lines = lines[start[0] + 1:end]
    elif f.suffix in ('.java', '.kt'):
        body = [i for i, l in enumerate(lines) if l.strip() and not re.match(r'(package|import)\b', l)]
        lines = lines[body[0]:]
    out, skipping = [], False
    for l in lines:                         # 관측용 log 줄과 구역 표시는 본문에서 빼요
        if skipping:
            skipping = not l.rstrip().endswith(';'); continue
        if re.match(r'\s*(log\.|SqlTrace\.clear\(\))', l):
            skipping = not re.search(r';\s*(//.*)?$', l); continue
        if '#region' in l or '#endregion' in l: continue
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
    path = spec if '/' in spec else 'mysql/' + spec
    f = LAB / '기록' / (path + '.txt')
    if not f.exists(): raise SystemExit(f'실행 기록이 없어요: {f}')
    return f.read_text(encoding='utf-8').rstrip('\n')

FENCE = re.compile(r'^(> )?```(\w+) (src|out)=(\S+)[^\n]*\n(.*?)^(?:> )?```$', re.S | re.M)
def fill_text(text):
    def one(m):
        body = excerpt(m[4]) if m[3] == 'src' else record(m[4])
        whole = f'```{m[2]} {m[3]}={m[4]}\n{body}\n```'
        return re.sub(r'^', '> ', whole, flags=re.M) if m[1] else whole
    text = FENCE.sub(one, text)
    text = re.sub(r'\{\{(\d\d)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^jpa-{m[1]}|{m[1]}장]]', text)
    # 표 안의 링크는 |를 \\|로 적어야 칸이 갈라지지 않아요
    return re.sub(r'^\|.*$', lambda m: re.sub(r'\[\[([^\]|\\]*)\|([^\]]*)\]\]', lambda k: f'[[{k[1]}\\|{k[2]}]]', m[0]), text, flags=re.M)

def fill():
    for n in NOTES:
        f = note_path(n)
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

def check(names=None):
    bad = []
    anchors, texts = {}, {}
    for n in NOTES + [MERGED]:
        f = note_path(n)
        if f.exists():
            texts[n] = f.read_text(encoding='utf-8')
            ids = re.findall(r' \^([\w-]+)\s*$', strip_code(texts[n]), re.M)
            anchors[n] = set(ids)
            for i in ids:
                if ids.count(i) > 1: bad.append(f'{n}: 겹친 식별자 ^{i}')
    for n, t in texts.items():
        if t.count('\n```') % 2: bad.append(f'{n}: 닫히지 않은 코드 블록')
        body = strip_code(t)
        called = [l.strip()[:40] for l in body.split('\n') if re.search('[①-⑳]', l)]
        if called: bad.append(f'{n}: 번호로 부른 줄 {len(called)}개, 이름으로 써요: {called[0]}…')
        for m in re.finditer(r'\[\[([^\]|#]*)(?:#\^?([^\]|\\]+))?', body):
            target, anchor = m[1].strip('\\') or n, m[2]
            if target in texts and '#^' in m[0] and anchor not in anchors[target]: bad.append(f'{n}: 없는 식별자 {m[0]}')
            if target.startswith('JPA') and target not in texts: bad.append(f'{n}: 없는 노트 {target}')
        if '{{' in body: bad.append(f'{n}: 풀리지 않은 링크 {{{{')
        for line in body.splitlines():
            if re.search(r'[^\s*][.,!?)"\'’”%\]]\*\*[가-힣]', line) and re.search(r'\*\*[^*]+[.,!?)"\'’”%\]]\*\*[가-힣]', line):
                bad.append(f'{n}: 굵은 글씨가 깨져요: {line.strip()[:70]}')
            if line.count('**') % 2: bad.append(f'{n}: 짝이 안 맞는 별표: {line.strip()[:70]}')
            if len(re.findall(r'(?<!~)~(?!~)', line)) > 1: bad.append(f'{n}: 한 줄에 ~가 둘: {line.strip()[:70]}')
            if re.search(r'(습니다|합니다|입니다)[.\s]', re.sub(r'"[^"]*"', '', line)) and not line.lstrip().startswith('>'): bad.append(f'{n}: 해요체 아님: {line.strip()[:70]}')
            if '—' in line and n != MERGED: bad.append(f'{n}: 줄표: {line.strip()[:70]}')
        rows = [l for l in t.splitlines()]
        for i, l in enumerate(rows):          # 표의 칸 수
            if re.match(r'^\|[-: |]+\|$', l) and i:
                cols = lambda s: len(re.findall(r'(?<!\\)\|', re.sub(r'`[^`]*`', lambda m: m[0].replace('|', ''), s)))
                for j in range(i - 1, len(rows)):
                    if not rows[j].startswith('|'): break
                    if cols(rows[j]) != cols(l): bad.append(f'{n}: 표 칸 수가 달라요: {rows[j][:60]}')
    pictures(texts, bad)
    for p in PARTS:
        n = part_file(p)
        if n not in texts: continue
        chapters = re.split(r'^## (?=\d\d장)', texts[n], flags=re.M)[1:]
        found = [int(c[:2]) for c in chapters]
        if found != list(p[2]): bad.append(f'{n}: 장 번호가 달라요 {found}')
        for c in chapters:
            for need in REQUIRED:
                if not re.search(rf'^####? .*{need}', c, re.M): bad.append(f'{n} {c[:2]}장: "{need}" 절이 없어요')
            if '```mermaid' not in c and not PICTURE.search(c): bad.append(f'{n} {c[:2]}장: 그림이 없어요')
            lack = first_screen(c)
            if lack: bad.append(f'{n} {c[:2]}장: 첫 화면에 {lack}이(가) 없어요')
            if not re.search(r'^\|', c, re.M): bad.append(f'{n} {c[:2]}장: 표가 없어요')
    for f in ('JPA_연습문제', 'JPA_연습문제_해설', 'JPA_면접_질문'):
        if f in texts:
            k = len(re.findall(r'^### ', texts[f], re.M)); print(f'{f}: 문항 {k}개')
            if k < 36: bad.append(f'{f}: 문항이 36개보다 적어요')
    print('\n'.join(dict.fromkeys(bad)) or '검사 통과'); print(f'노트 {len(texts)}개, 문제 {len(dict.fromkeys(bad))}건')
    return not bad

def merge():
    out = ['---', 'tags: [spring, database]', '---', '# JPA & ORM A to Z 통합본', '',
           '> [!abstract] 이 문서는 아홉 부와 부록을 한 권으로 합친 책이에요',
           '> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `jpa_book.py merge`를 실행해 주세요.', '', '## 전체 목차', '']
    bodies = []
    for n in NOTES:
        f = note_path(n)
        if not f.exists(): continue
        t = re.sub(r'\A---\n.*?\n---\n', '', f.read_text(encoding='utf-8'), flags=re.S)
        t = re.sub(r'^(이전: |\[\[JPA_학습_로드맵\|학습 로드맵\]\] ·).*?$', '', t, flags=re.M)
        title = re.search(r'^# (.+?)(?: \^[\w-]+)?$', t, re.M)[1]
        top = 'top-' + str(NOTES.index(n))
        out.append(f'- [[#^{top}|{title}]]')
        for m in re.finditer(r'^## (\d\d장\. .+?) \^(jpa-\d\d)$', t, re.M): out.append(f'  - [[#^{m[2]}|{m[1]}]]')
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
    print(f'통합본 {len(text):,}자, {len(text.encode()):,}바이트')

if __name__ == '__main__':
    what = sys.argv[1] if len(sys.argv) > 1 else 'all'
    if what in ('fill', 'all'): fill()
    if what in ('merge', 'all'): merge()
    if what in ('check', 'all'): sys.exit(0 if check() else 1)

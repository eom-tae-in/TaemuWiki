#!/usr/bin/env python3
"""소프트웨어 아키텍처 A to Z 원고 도구.

  python3 -I sa_book.py fill    코드와 실행 기록을 본문에 채우고 {{NN}} 링크를 풀어요
  python3 -I sa_book.py check   링크, 굵은 글씨, 장 구성, 표, 그림을 검사해요
  python3 -I sa_book.py merge   올인원 합본을 만들어요
  python3 -I sa_book.py all     셋을 차례로 해요

본문의 코드 블록은 여는 줄에 출처를 적어요. 채워진 내용을 손으로 고치면 다음 fill에서 덮여요.
  ```java src=LocalProbe                _실습의 LocalProbe.java 전체
  ```java src=StaleCache#aside          '// #region aside' 구역
  ```java src=lab09/Relay whole         파일을 한 글자도 빼지 않고 그대로
  ```text out=cli/00-first lines=1-8    _실습/기록/cli/00-first.txt의 1~8줄
  ```text out=cli/04-shapes part=2      그 기록의 둘째 토막(빈 줄이나 '# 설명'으로 나뉜 것)
접힌 상자 안에서는 줄마다 앞에 '> '를 붙여 적어요.
링크: {{12}} 장, {{ex-12}} 연습문제, {{sol-12}} 해설, {{iv-12}} 면접 질문, {{C03}} 실습 카드
"""
import re
import sys
import textwrap
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LAB = ROOT / '_실습'
PARTS = [
    ('1부', '처음 만나는 아키텍처와 변경 비용', range(0, 4)),
    ('2부', '책임과 의존성을 코드에서 읽는 법', range(4, 8)),
    ('3부', '전략적 DDD와 도메인 탐색', range(8, 12)),
    ('4부', '전술적 DDD와 일관성 경계', range(12, 16)),
    ('5부', '계층형 헥사고날 클린 아키텍처', range(16, 20)),
    ('6부', '모듈형 모놀리스와 Spring Modulith', range(20, 24)),
    ('7부', '영속성과 트랜잭션의 경계', range(24, 28)),
    ('8부', '모듈과 서비스 사이의 계약', range(28, 32)),
    ('9부', '이벤트 기반 아키텍처와 전달 보장', range(32, 36)),
    ('10부', '조회 모델 CQRS 이벤트 소싱', range(36, 40)),
    ('11부', '마이크로서비스로 분리할 조건', range(40, 44)),
    ('12부', '여러 서비스에 걸친 업무와 장애 처리', range(44, 48)),
    ('13부', '아키텍처 검증과 운영 증거', range(48, 52)),
    ('14부', '레거시 개선과 단계적 이관', range(52, 56)),
    ('15부', '의사결정과 팀을 위한 문서', range(56, 60)),
    ('16부', '돌멩이 서비스 종합 프로젝트와 기술 면접', range(60, 64)),
]
def part_file(p): return f'SA-{p[0]}_' + p[1].replace(' ', '_')
CHAPTER_FILE = {n: part_file(p) for p in PARTS for n in p[2]}
FRONT = ['SA_학습_로드맵', 'SA_실습_안내']
BACK = ['SA_연습문제', 'SA_연습문제_해설', 'SA_면접_질문', 'SA_45분_설계_면접', 'SA_설계_문서', 'SA_설계_결정문', 'SA_계약과_변경_이력', 'SA_운영_안내서', 'SA_용어_사전', 'SA_실습_과제와_기록', 'SA_검증_기록과_참고자료', 'SA_기준_코드']
MERGED = 'Software_Architecture_All_in_One'
NOTES = FRONT + [part_file(p) for p in PARTS] + BACK
REQUIRED = ['먼저 답부터', '먼저 예상해 보세요', '일부러 깨 봐요', '무엇을 고를까요', '한 장으로 정리하면', '스스로 확인하기', '출처']
SEVEN = ['나온 배경', '푸는 문제', '움직이는 방법', '장점', '단점과 한계', '맞는 때', '맞지 않는 때', '대안과 맞바꿈']
LINKS = {'ex': ('SA_연습문제', '연습문제'), 'sol': ('SA_연습문제_해설', '해설'), 'iv': ('SA_면접_질문', '면접 질문')}
BUILD_DIRS = {'build', 'target', '.gradle', 'node_modules', '.runtime'}

_sources = {}
def source(name):
    """이름으로 _실습의 파일을 찾아요. 같은 이름이 여럿이면 'fee-lab/FeePolicy'처럼 경로의 한 조각을 앞에 붙여요."""
    if not _sources:
        for ext in ('redis', 'conf', 'csv', 'java', 'kt', 'kts', 'sql', 'yaml', 'yml', 'sh', 'js', 'json', 'txt', 'lua', 'properties', 'py', 'http', 'proto', 'xml', 'gradle', 'md'):
            for f in sorted(LAB.rglob(f'*.{ext}')):
                rel = f.relative_to(LAB).parts
                if BUILD_DIRS & set(rel) or rel[0] == '기록': continue
                _sources.setdefault(f.stem if ext in ('java', 'kt') else f.name, []).append(f)
    if (LAB / name).is_file(): return LAB / name          # 경로를 끝까지 적었으면 그 파일이에요
    *where, last = name.split('/')
    found = [f for f in _sources.get(last, []) if all(w in f.relative_to(LAB).parts for w in where)]
    if len(found) != 1: raise SystemExit(f'소스가 {len(found)}개예요: {name} ' + ' '.join(str(f.relative_to(LAB)) for f in found))
    return found[0]

def excerpt(spec, whole=False):
    name, _, region = spec.partition('#')
    f = source(name)
    if whole: return f.read_text(encoding='utf-8').rstrip('\n')
    lines = f.read_text(encoding='utf-8').splitlines()
    if region:
        start = [i for i, l in enumerate(lines) if re.search(rf'(//|--|#) ?(#region|region) {re.escape(region)}\s*$', l)]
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
    done, quoted = [], False                              # 여러 줄 글자(""") 안에 주석을 끼워 넣으면 틀린 코드가 돼요
    for l in text.split('\n'):
        new = tidy(l)
        if quoted and '\n' in new: new = '\n'.join(reversed(new.split('\n')))         # 글자가 닫힌 다음 줄에 적어요
        done.append(new); quoted ^= l.count('"""') % 2 == 1
    text = '\n'.join(done)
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
FENCE = re.compile(r'^(> )?```(\w+) (src|out)=(\S+)( whole| (lines|part)=(\d+)(?:-(\d+))?)?[^\n]*\n(.*?)^(?:> )?```$', re.S | re.M)
def fill_text(text):
    def one(m):
        body = excerpt(m[4], m[5] == ' whole') if m[3] == 'src' else record(m[4])
        if m[6]:
            a, z = int(m[7]) - 1, int(m[8] or m[7])
            cut = body.split('\n') if m[6] == 'lines' else pieces(body)
            if z > len(cut): raise SystemExit(f'기록이 그보다 짧아요: {m[4]}{m[5]} (끝은 {len(cut)})')
            body = ('\n' if m[6] == 'lines' else '\n\n').join(cut[a:z])
            if m[3] == 'src': body = textwrap.dedent(body)
        whole = f'```{m[2]} {m[3]}={m[4]}{m[5] or ""}\n{body}\n```'
        return re.sub(r'^', '> ', whole, flags=re.M) if m[1] else whole
    text = FENCE.sub(one, text)
    text = re.sub(r'\{\{(\d\d)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^sa-{m[1]}|{m[1]}장]]', text)
    text = re.sub(r'\{\{(ex|sol|iv)-(\d\d)\}\}', lambda m: f'[[{LINKS[m[1]][0]}#^{m[1]}-{m[2]}|{LINKS[m[1]][1]} {m[2]}]]', text)
    text = re.sub(r'\{\{([A-J]\d\d)\}\}', lambda m: f'[[SA_실습_과제와_기록#^{m[1].lower()}|{m[1]}]]', text)
    # 표 안의 링크는 |를 \\|로 적어야 칸이 갈라지지 않아요
    return re.sub(r'^\|.*$', lambda m: re.sub(r'\[\[([^\]|\\]*)\|([^\]]*)\]\]', lambda k: f'[[{k[1]}\\|{k[2]}]]', m[0]), text, flags=re.M)

GROUPS = {'A': '정책을 바꾸기 전에 질문을 바꿔 본다', 'B': '도메인 언어와 경계 후보부터 검증한다', 'C': '모듈이 외부에 약속하는 것부터 쓴다', 'D': '반납 확정과 발송 대기를 함께 저장한다',
          'E': '보상이 금액과 실제 지급 횟수를 책임진다', 'F': '코드가 약속한 일과 실제 결과를 대조한다', 'G': '구조 위반과 정책 변경을 자동 검증한다', 'H': 'DB 접근 권한과 지역 경계를 나눠 확인한다',
          'I': '최신 버전만 남겼는데 잔액이 틀리는 이유', 'J': '보상을 독립 서비스로 분리할 조건을 시험한다'}
def cards():
    """_설계문서/카드의 과제 카드를 모아 실습 기록 노트를 만들어요. 앞말과 뒷말도 같은 폴더에 있어요."""
    box = Path(__file__).parent / '카드'
    if not (box / '앞말.md').exists(): return
    out, group = [(box / '앞말.md').read_text(encoding='utf-8').rstrip()], ''
    for f in sorted(box.glob('[A-J]0*.md')):
        if f.stem[0] != group: group = f.stem[0]; out.append(f'## 실습 {group} · {GROUPS[group]}')
        title, *rows = f.read_text(encoding='utf-8').strip().split('\n')
        rows = [r.split(': ', 1) for r in rows if r.strip()]
        out.append(f'### {f.stem} · {title} ^{f.stem.lower()}\n\n| 항목 | 내용 |\n|---|---|\n' + '\n'.join(f'| {k} | {v} |' for k, v in rows))
    if (box / '뒷말.md').exists(): out.append((box / '뒷말.md').read_text(encoding='utf-8').rstrip())
    f, new = ROOT / 'SA_실습_과제와_기록.md', fill_text('\n\n'.join(out) + '\n')
    if not f.exists() or f.read_text(encoding='utf-8') != new: f.write_text(new, encoding='utf-8'); print('채움 실습 카드')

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
    if '**먼저 알면 좋은 것**' not in head[0]: return '제목 아래의 "먼저 알면 좋은 것 · 이전 · 다음" 줄'
    if len(head) < 2 or head[0].strip().count('\n') > 2 or not head[1].startswith('먼저 답부터'): return '제목 바로 아래의 "먼저 답부터"'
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
            for k in re.finditer(r'^(?:> )*```\w+ (?:src|out)=(\S+)[^\n]*\n(?:>?[ \t]*\n)*(?:> )*```$', t, re.M): bad.append(f'{n}: 빈 코드 상자: {k[1]}')
            for k in re.finditer(r'^```text out=(\S+)[^\n]*\n(.*?)^```$', t, re.S | re.M):
                for l in k[2].splitlines():
                    if columns(l) > 80: bad.append(f'{n}: 실행 결과가 화면보다 넓어요({columns(l):.0f}칸): {k[1]}: {l.strip()[:50]}'); break
            for k in re.finditer(r'^(> )?```(\w+) src=\S+\n(.*?)^(?:> )?```$', t, re.S | re.M):
                for l in k[3].splitlines():
                    l = l[2:] if k[1] else l
                    if columns(l) > (122 if k[1] else 80): bad.append(f'{n}: 코드가 화면보다 넓어요({columns(l):.0f}칸): {l.strip()[:60]}')
        body = strip_code(t)
        for m in re.finditer(r'(?<!!)\[\[([^\]|#]*)(?:#(\^?)([^\]|\\]+))?', body):
            target, anchor = m[1].strip('\\') or n, m[3]
            if target in texts:
                if m[2] and anchor not in anchors[target]: (soon.add if (target != n or '검증' in n or '실습' in n or n == MERGED) and target in NOTES + [MERGED] else bad.append)(f'{n}: 없는 식별자 {m[0]}')
            elif target.startswith('SA') and not list(ROOT.rglob(target + '.md')): soon.add(f'{target} 노트')
        if '{{' in body: bad.append(f'{n}: 풀리지 않은 링크 {{{{')
        for line in body.splitlines():
            if re.search(r'[^\s*][.,!?)"\'’”%\]`]\*\*[가-힣]', line) and re.search(r'\*\*[^*]+[.,!?)"\'’”%\]`]\*\*[가-힣]', line):
                bad.append(f'{n}: 굵은 글씨가 깨져요: {line.strip()[:70]}')
            if line.count('**') % 2: bad.append(f'{n}: 짝이 안 맞는 별표: {line.strip()[:70]}')
            if len(re.findall(r'(?<!~)~(?!~)', line)) > 1: bad.append(f'{n}: 한 줄에 ~가 둘: {line.strip()[:70]}')
            if re.search(r'(습니다|합니다|입니다)[.\s]', re.sub(r'"[^"]*"', '', re.sub(r'^\| [^|]*\|', '', line))) and not line.lstrip().startswith(('>', '### ', '#### ')): bad.append(f'{n}: 해요체 아님: {line.strip()[:70]}')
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
            if '```mermaid' not in c: bad.append(f'{n} {c[:2]}장: Mermaid 그림이 없어요')
            lack = first_screen(c)
            if lack: bad.append(f'{n} {c[:2]}장: 첫 화면에 {lack}이(가) 없어요')
            if not re.search(r'^\|', c, re.M): bad.append(f'{n} {c[:2]}장: 표가 없어요')
            for q in SEVEN:
                if not re.search(rf'^\| \*\*{q}\*\* \|', c, re.M): bad.append(f'{n} {c[:2]}장: 정리 표에 "{q}"가 없어요')
            for word in ('핵심 세 문장', '직접 풀어 보기', '면접 질문', '꼬리 질문', '다음 장', '실무에서 만나면', '증거의 수준', '이번 장에서 바뀌는 것', '업무에 물어볼 것', '이 장의 실습', '**원인**', '**고친 뒤**', '**그래도 남는 위험**'):
                if word not in c: bad.append(f'{n} {c[:2]}장: "{word}"가 없어요')
    for f in ('SA_연습문제', 'SA_연습문제_해설', 'SA_면접_질문'):
        if f in texts:
            k = len(re.findall(r'^### ', texts[f], re.M)); print(f'{f}: 문항 {k}개')
            if k < 64: soon.add(f'{f}: 문항이 64개보다 적어요({k})')
    bad = list(dict.fromkeys(bad))
    if soon: print('아직 안 쓴 것:', *sorted(soon), sep='\n  ')
    print('\n'.join(bad) or '검사 통과'); print(f'노트 {len(texts)}개, 문제 {len(bad)}건')
    return not bad

def merge():
    out = ['---', 'tags: [java, spring, database]', '---', '# 소프트웨어 아키텍처 A to Z: 마일리지 정책을 바꾸면 왜 반납 코드까지 고쳐야 할까?', '',
           '> [!abstract] 이 문서는 열여섯 부와 부록을 한 권으로 합친 책이에요',
           '> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `sa_book.py merge`를 실행해 주세요.', '', '## 전체 목차', '']
    bodies = []
    for n in NOTES:
        f = ROOT / (n + '.md')
        if not f.exists(): continue
        t = re.sub(r'\A---\n.*?\n---\n', '', f.read_text(encoding='utf-8'), flags=re.S)
        t = re.sub(r'^(이전: |\[\[SA_학습_로드맵\|학습 로드맵\]\] ·).*?$', '', t, flags=re.M)
        title = re.search(r'^# (.+?)(?: \^[\w-]+)?$', t, re.M)[1]
        top = 'top-' + str(NOTES.index(n))
        out.append(f'- [[#^{top}|{title}]]')
        for m in re.finditer(r'^## (\d\d장\. .+?) \^(sa-\d\d)$', t, re.M): out.append(f'  - [[#^{m[2]}|{m[1]}]]')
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

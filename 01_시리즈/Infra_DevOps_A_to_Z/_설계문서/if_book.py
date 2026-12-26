#!/usr/bin/env python3
"""인프라 & DevOps A to Z 원고 도구.

  python3 -I if_book.py fill    코드와 실행 기록을 본문에 채우고 {{NN}} 링크를 풀어요
  python3 -I if_book.py check   링크, 굵은 글씨, 장 구성, 표, 그림을 검사해요
  python3 -I if_book.py merge   올인원 합본을 만들어요
  python3 -I if_book.py all     셋을 차례로 해요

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
    ('1부', '내 컴퓨터에서 실행 중인 서버', range(0, 4)),
    ('2부', '요청이 사용자에게 돌아오는 길', range(4, 8)),
    ('3부', '코드를 실행 가능한 산출물로 만든다', range(8, 12)),
    ('4부', 'Docker와 실행 환경', range(12, 16)),
    ('5부', 'AWS 네트워크와 클라우드 자원', range(16, 20)),
    ('6부', '클라우드 자원을 코드로 관리한다', range(20, 24)),
    ('7부', 'Kubernetes가 원하는 상태를 유지하는 방식', range(24, 28)),
    ('8부', '트래픽, 설정, 데이터와 상태 검사', range(28, 32)),
    ('9부', '용량, 오토스케일링과 EKS', range(32, 36)),
    ('10부', 'CI와 소프트웨어 공급망', range(36, 40)),
    ('11부', 'GitOps와 Argo CD', range(40, 44)),
    ('12부', '중단을 줄이는 배포와 복구', range(44, 48)),
    ('13부', '사용자가 겪는 문제를 관찰한다', range(48, 52)),
    ('14부', '보안과 데이터 복구', range(52, 56)),
    ('15부', '실제 운영과 사고 대응', range(56, 60)),
    ('16부', '돌멩이 서비스 통합 프로젝트와 기술 면접', range(60, 64)),
]
def part_file(p): return f'IF-{p[0]}_' + p[1].replace(',', '').replace(' ', '_')
CHAPTER_FILE = {n: part_file(p) for p in PARTS for n in p[2]}
FRONT = ['IF_학습_로드맵', 'IF_실습_안내']
BACK = ['IF_연습문제', 'IF_연습문제_해설', 'IF_면접_질문', 'IF_설계_문서', 'IF_설계_결정문', 'IF_통합_프로젝트', 'IF_운영_안내서', 'IF_용량과_비용_계산표', 'IF_용어_사전', 'IF_검증_기록과_참고자료']
MERGED = 'Infra_DevOps_All_in_One'
NOTES = FRONT + [part_file(p) for p in PARTS] + BACK
REQUIRED = ['먼저 답부터', '먼저 예상해 보세요', '일부러 깨 봐요', '무엇을 고를까요', '일곱 질문으로 정리하면', '스스로 확인하기', '출처']
SEVEN = ['왜 필요한가', '푸는 문제', '안에서 하는 일', '없으면 생기는 일', '쓸 때와 안 쓸 때', '대안과 대가', '고장 나면']
LINKS = {'ex': ('IF_연습문제', '연습문제'), 'sol': ('IF_연습문제_해설', '해설'), 'iv': ('IF_면접_질문', '면접 질문')}
BUILD_DIRS = {'build', 'target', '.terraform', '.gradle', 'node_modules', '.runtime'}

_sources = {}
def source(name):
    """이름으로 _실습의 파일을 찾아요. 같은 이름이 여럿이면 'fee-lab/FeePolicy'처럼 경로의 한 조각을 앞에 붙여요."""
    if not _sources:
        for ext in ('tf', 'tpl', 'hcl', 'xml', 'toml', 'service', 'promql', 'conf', 'csv', 'java', 'kt', 'kts', 'sql', 'yaml', 'yml', 'sh', 'js', 'json', 'txt', 'lua', 'properties', 'py', 'http', 'proto'):
            for f in sorted(LAB.rglob(f'*.{ext}')):
                rel = f.relative_to(LAB).parts
                if BUILD_DIRS & set(rel) or rel[0] == '기록': continue
                _sources.setdefault(f.stem if ext in ('java', 'kt') else f.name, []).append(f)
        for f in sorted(LAB.rglob('*ockerfile*')):
            rel = f.relative_to(LAB).parts
            if not BUILD_DIRS & set(rel): _sources.setdefault(f.name, []).append(f)
    *where, last = name.split('/')
    found = [f for f in _sources.get(last, []) if all(w in f.relative_to(LAB).parts for w in where)]
    if len(found) != 1: raise SystemExit(f'소스가 {len(found)}개예요: {name} ' + ' '.join(str(f.relative_to(LAB)) for f in found))
    return found[0]

def excerpt(spec):
    name, _, region = spec.partition('#')
    f = source(name)
    lines = f.read_text(encoding='utf-8').splitlines()
    if region:
        start = [i for i, l in enumerate(lines) if re.search(rf'#region {re.escape(region)}\s*$', l)]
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
    if f.suffix == '.conf':                 # 실습이 채우는 빈 포트 자리는 읽기 쉬운 이름으로 보여 줘요
        for k, v in (('127.0.0.1:@A@', 'r1:8080'), ('127.0.0.1:@B@', 'r2:8080')): text = text.replace(k, v)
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
            if m[3] == 'src': body = textwrap.dedent(body)
        elif m[3] == 'out': body = body.strip('\n')
        whole = f'```{m[2]} {m[3]}={m[4]}{m[5] or ""}\n{body}\n```'
        return re.sub(r'^', '> ', whole, flags=re.M) if m[1] else whole
    text = FENCE.sub(one, text)
    text = re.sub(r'\{\{(\d\d)\}\}', lambda m: f'[[{CHAPTER_FILE[int(m[1])]}#^if-{m[1]}|{m[1]}장]]', text)
    text = re.sub(r'\{\{(ex|sol|iv)-(\d\d)\}\}', lambda m: f'[[{LINKS[m[1]][0]}#^{m[1]}-{m[2]}|{LINKS[m[1]][1]} {m[2]}]]', text)
    text = re.sub(r'\{\{([A-J]\d\d)\}\}', lambda m: f'[[IF_검증_기록과_참고자료#^{m[1].lower()}|{m[1]}]]', text)
    # 표 안의 링크는 |를 \\|로 적어야 칸이 갈라지지 않아요
    return re.sub(r'^\|.*$', lambda m: re.sub(r'\[\[([^\]|\\]*)\|([^\]]*)\]\]', lambda k: f'[[{k[1]}\\|{k[2]}]]', m[0]), text, flags=re.M)

GROUPS = {'A': '같은 JAR에 설정 두 가지', 'B': 'Nginx로 200 → 503 → 200', 'C': 'JAR를 컨테이너에 담기', 'D': '적용하기 전에 거절하기', 'E': 'YAML은 맞는데 요청이 안 갈 때',
          'F': 'Pod를 늘리면 함께 늘어나는 것', 'G': 'CI에서 어디까지 자동화할까', 'H': 'Argo CD와 Git 이력으로 복구', 'I': '서버 정상과 지도 정상', 'J': '앱 롤백과 데이터 복원'}
def cards():
    """_설계문서/카드의 시나리오 카드를 모아 검증 기록 노트를 만들어요. 앞말과 뒷말도 같은 폴더에 있어요."""
    box = Path(__file__).parent / '카드'
    if not (box / 'IF_카드_앞말.md').exists(): return
    out, group = [(box / 'IF_카드_앞말.md').read_text(encoding='utf-8').rstrip()], ''
    for f in sorted(box.glob('IF_카드_[A-J]0*.md')):
        no = f.stem[-3:]
        if no[0] != group: group = no[0]; out.append(f'## 실습 {group} · {GROUPS[group]}')
        title, *rows = f.read_text(encoding='utf-8').strip().split('\n')
        rows = [r.split(': ', 1) for r in rows if r.strip()]
        out.append(f'### {no} · {title} ^{no.lower()}\n\n| 항목 | 내용 |\n|---|---|\n' + '\n'.join(f'| {k} | {v} |' for k, v in rows))
    if (box / 'IF_카드_뒷말.md').exists(): out.append((box / 'IF_카드_뒷말.md').read_text(encoding='utf-8').rstrip())
    f, new = ROOT / 'IF_검증_기록과_참고자료.md', fill_text('\n\n'.join(out) + '\n')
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

PICTURE = re.compile(r'!\[\[([^\]|]+\.(?:svg|png))(?:\|\d+)?\]\]')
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
            if name.endswith('.png'): continue                  # 화면을 찍은 것
            sizes = [float(x) for x in re.findall(r'font-size="([\d.]+)"', f.read_text(encoding='utf-8'))]
            if sizes and min(sizes) * 700 / 720 < 12: bad.append(f'{n}: 그림의 글자가 작아요 {name}')
    for f in (ROOT / 'assets').glob('*.*g'):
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
                    if columns(l) > (122 if k[1] else 84): bad.append(f'{n}: 코드가 화면보다 넓어요({columns(l):.0f}칸): {l.strip()[:60]}')
        body = strip_code(t)
        for m in re.finditer(r'(?<!!)\[\[([^\]|#]*)(?:#(\^?)([^\]|\\]+))?', body):
            target, anchor = m[1].strip('\\') or n, m[3]
            if target in texts:
                if m[2] and anchor not in anchors[target]: (soon.add if (target != n or '검증' in n or n == MERGED) and target in NOTES + [MERGED] else bad.append)(f'{n}: 없는 식별자 {m[0]}')
            elif target.startswith('IF') and not list(ROOT.rglob(target + '.md')): soon.add(f'{target} 노트')
        if '{{' in body: bad.append(f'{n}: 풀리지 않은 링크 {{{{')
        for line in body.splitlines():
            if re.search(r'[^\s*][.,!?)"\'’”%\]`]\*\*[가-힣]', line) and re.search(r'\*\*[^*]+[.,!?)"\'’”%\]`]\*\*[가-힣]', line):
                bad.append(f'{n}: 굵은 글씨가 깨져요: {line.strip()[:70]}')
            if line.count('**') % 2: bad.append(f'{n}: 짝이 안 맞는 별표: {line.strip()[:70]}')
            if len(re.findall(r'(?<!~)~(?!~)', line)) > 1: bad.append(f'{n}: 한 줄에 ~가 둘: {line.strip()[:70]}')
            asked = re.sub(r'^\|[^|]*\|', '|', line) if n in ('IF_면접_질문', MERGED) else line      # 면접관의 물음은 합니다체예요
            if re.search(r'(습니다|합니다|입니다)[.\s]', re.sub(r'"[^"]*"', '', asked)) and not line.lstrip().startswith(('>', '### ', '#### ', '- 꼬리 질문')): bad.append(f'{n}: 해요체 아님: {line.strip()[:70]}')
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
            for q in SEVEN:
                if not re.search(rf'^\| \*\*{q}\*\* \|', c, re.M): bad.append(f'{n} {c[:2]}장: 일곱 질문 표에 "{q}"가 없어요')
            for word in ('핵심 세 문장', '직접 풀어 보기', '면접 질문', '꼬리 질문', '다음 장', '실무에서 만나면', '증거의 수준'):
                if word not in c: bad.append(f'{n} {c[:2]}장: "{word}"가 없어요')
    for f in ('IF_연습문제', 'IF_연습문제_해설', 'IF_면접_질문'):
        if f in texts:
            k = len(re.findall(r'^### ', texts[f], re.M)); print(f'{f}: 문항 {k}개')
            if k < 64: soon.add(f'{f}: 문항이 64개보다 적어요({k})')
    bad = list(dict.fromkeys(bad))
    if soon: print('아직 안 쓴 것:', *sorted(soon), sep='\n  ')
    print('\n'.join(bad) or '검사 통과'); print(f'노트 {len(texts)}개, 문제 {len(bad)}건')
    return not bad

def merge():
    out = ['---', 'tags: [infra, java, spring]', '---', '# 인프라 & DevOps A to Z: 배포는 성공했는데 왜 사용자는 503을 받을까?', '',
           '> [!abstract] 이 문서는 열여섯 부와 부록을 한 권으로 합친 책이에요',
           '> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `if_book.py merge`를 실행해 주세요.', '', '## 전체 목차', '']
    bodies = []
    for n in NOTES:
        f = ROOT / (n + '.md')
        if not f.exists(): continue
        t = re.sub(r'\A---\n.*?\n---\n', '', f.read_text(encoding='utf-8'), flags=re.S)
        t = re.sub(r'^(이전: |\[\[IF_학습_로드맵\|학습 로드맵\]\] ·).*?$', '', t, flags=re.M)
        title = re.search(r'^# (.+?)(?: \^[\w-]+)?$', t, re.M)[1]
        top = 'top-' + str(NOTES.index(n))
        out.append(f'- [[#^{top}|{title}]]')
        for m in re.finditer(r'^## (\d\d장\. .+?) \^(if-\d\d)$', t, re.M): out.append(f'  - [[#^{m[2]}|{m[1]}]]')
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

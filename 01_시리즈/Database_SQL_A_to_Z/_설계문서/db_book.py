#!/usr/bin/env python3
"""Database & SQL A to Z 원고 도구

원고(본문/*.md, 연습문제/*.md) 안의 SQL을 실제 DB에서 실행하고, 그 결과를 원고에 채워요.

  python3 db_book.py run 08 [mysql|pg]   08장의 SQL을 새 실습 DB에서 실행해 _실습/results/에 저장
  python3 db_book.py run all             실행 결과가 없거나 SQL이 바뀐 장만 실행 (--force면 전부)
  python3 db_book.py verify [08 ...]     다시 실행해서 저장된 결과와 같은지 비교 (계획·시간은 제외)
  python3 db_book.py sync                결과·코드·링크를 원고에 채우고 장별 SQL 파일을 뽑음
  python3 db_book.py check               링크, 굵은 글씨, 제목 중복, 표, 결과 누락 검사
  python3 db_book.py build               전체 통합본 생성

SQL 블록의 첫 줄:  -- [08-03] 공통            (MySQL | PostgreSQL | 공통)
  뒤에 붙이는 표시: (오류 예상) (성능 DB) (승인 DB) (연습 DB) (한 문장) (실행 안 함) (계정 이름)
  (연습 DB)는 기본 데이터와 변형 데이터 두 곳에서 실행하고, 블록마다 되돌려요
결과를 넣을 자리에 쓰는 줄 (도구가 표로 바꿈):
  @결과 08-03            두 엔진의 결과가 같으면 표 하나, 다르면 경고
  @결과 08-03 mysql|pg   한 엔진만      @결과 08-03 비교   엔진별로 따로
  뒤에 붙이는 표시: 마지막(마지막 문장만) 세로(한 행을 세로로) 머리=N(앞 N줄만) 변형(변형 데이터의 결과)
  @세션 21-02 mysql|pg   _실습/sessions/21-02.txt 실행 결과 표
링크: [[08장]] 또는 [[8.3]] 이라고 쓰면 실제 제목 링크로 바꿈
"""
import sys, re, json, hashlib, pathlib, threading, unicodedata, collections
ROOT = pathlib.Path(__file__).resolve().parent.parent
LAB = ROOT / '_실습'
RES = LAB / 'results'
PARTS = sorted((ROOT / '본문').glob('DB-*부_*.md'))
def md_files():
    return ([p for p in [ROOT / 'DB-00_로드맵과_시작하기.md'] if p.exists()]
            + sorted((ROOT / '본문').glob('DB-*부_*.md'))
            + [ROOT / p for p in ('연습문제/DB_연습문제.md', '연습문제/DB_연습문제_해설.md', '참고/DB_빠른_참고.md',
                                  '참고/DB_용어_사전.md', '참고/DB_면접_문제집.md', '참고/DB_검증_기록.md', '_실습/실습_안내_DB.md') if (ROOT / p).exists()])

LABEL = re.compile(r'^-- \[((\d\d|W\d)-\d\d[a-z]?)\] (MySQL|PostgreSQL|공통)(.*)$')

# ---------------------------------------------------------------- 원고 읽기
def fences(text):
    """(시작줄, 끝줄, info, 본문줄들)"""
    out, lines, i = [], text.split('\n'), 0
    while i < len(lines):
        m = re.match(r'^(\s*(?:> ?)*)(`{3,})(.*)$', lines[i])
        if m:
            pre, tick, info = m.groups()
            j = i + 1
            while j < len(lines) and not re.match(r'^\s*(?:> ?)*' + tick + r'\s*$', lines[j]):
                j += 1
            body = [re.sub(r'^' + re.escape(pre), '', x) if pre else x for x in lines[i + 1:j]]
            body = [x[1:] if pre.startswith('>') and x == '>' else x for x in body]
            out.append((i, j, info.strip(), body, pre))
            i = j
        i += 1
    return out

def blocks_by_chapter():
    ch = collections.OrderedDict()
    for f in md_files():
        for s, e, info, body, pre in fences(f.read_text()):
            if info.split(' ')[0] != 'sql' or not body: continue
            m = LABEL.match(body[0])
            if not m: continue
            ident, c, eng, rest = m.groups()
            flags = re.findall(r'\(([^)]*)\)', rest)
            ch.setdefault(c, [])
            if any(b['id'] == ident for b in ch[c]): sys.exit(f'라벨 중복 {ident} ({f.name})')
            ch[c].append(dict(id=ident, eng=eng, flags=flags, sql='\n'.join(body[1:]), file=f.name, note=rest.strip()))
    return ch

def split_sql(sql):
    out, cur, i, n = [], '', 0, len(sql)
    while i < n:
        c = sql[i]
        if c in "'\"`":
            j = i + 1
            while j < n:
                if sql[j] == '\\' and c != '`' and False: j += 2; continue
                if sql[j] == c:
                    if j + 1 < n and sql[j + 1] == c: j += 2; continue
                    break
                j += 1
            cur += sql[i:j + 1]; i = j + 1; continue
        if sql.startswith('--', i):
            j = sql.find('\n', i); j = n if j < 0 else j
            i = j; continue
        if sql.startswith('$$', i):
            j = sql.find('$$', i + 2); cur += sql[i:j + 2]; i = j + 2; continue
        if c == ';':
            if cur.strip(): out.append(cur.strip())
            cur = ''; i += 1; continue
        cur += c; i += 1
    if cur.strip(): out.append(cur.strip())
    return out

# ---------------------------------------------------------------- 엔진
sys.path.insert(0, str(LAB / 'tools'))
from engines import MySQL, PG

ENG = {'mysql': MySQL, 'pg': PG}
VER = {}
def versions():
    f = RES / 'versions.json'
    return json.loads(f.read_text()) if f.exists() else {}

def script(eng, name):
    f = LAB / 'sql' / f'{name}.sql'
    if not f.exists(): f = LAB / 'sql' / f'{name}.{"mysql" if eng == "mysql" else "postgres"}.sql'
    return f.read_text()

def reset(eng, db, src):
    if eng == 'mysql':
        c = MySQL(); c.run(f'DROP DATABASE IF EXISTS {db}'); c.run(f'CREATE DATABASE {db}'); c.close()
    else:
        c = PG(); c.run(f'DROP DATABASE IF EXISTS {db} WITH (FORCE)'); c.run(f'CREATE DATABASE {db}'); c.close()
    c = ENG[eng](db)
    for q in split_sql(script(eng, src)):
        r = c.run(q)
        if r['kind'] == 'error': sys.exit(f'{db} 준비 실패({eng}): {r["text"]}\n{q[:200]}')
    return c

DBS = {'실습': ('dblab', 'base_a'), '승인 DB': ('dbbike', 'base_b'), '성능 DB': ('dbperf', 'perf'),
       '연습 DB': ('dbdrill', 'drill_base'), '변형': ('dbdrillv', 'drill_variant')}
def which_db(b):
    for k in ('승인 DB', '성능 DB', '연습 DB'):
        if k in b['flags']: return k
    return '실습'

def run_chapter(c, eng, blocks):
    conns, out = {}, collections.OrderedDict()
    made = set(re.findall(r'(?i)create user (\w+)', ' '.join(b['sql'] for b in blocks if b['eng'] in ('공통', ENG[eng].name))))
    if made:        # 앞서 멈춘 실행이 남긴 계정을 치우고 시작해요 (이 장이 만드는 이름만)
        conns['실습'] = reset(eng, *DBS['실습'])
        for u in made: conns['실습'].run(f'DROP USER IF EXISTS {u}')
    for b in blocks:
        if b['eng'] not in ('공통', ENG[eng].name) or '실행 안 함' in b['flags']: continue
        k = which_db(b)
        if k not in conns:
            db, src = DBS[k]; conns[k] = reset(eng, db, src)
        con = conns[k]
        who = next((f[3:] for f in b['flags'] if f.startswith('계정 ')), None)     # 앞 블록에서 만든 계정으로 접속해요 (비밀번호 lab)
        if who:
            if (k, who) not in conns: conns[k, who] = ENG[eng](DBS[k][0], user=who)
            con = conns[k, who]
        stm = [b['sql'].strip().rstrip(';')] if '한 문장' in b['flags'] else split_sql(b['sql'])
        if k == '연습 DB':       # 두 데이터에서 실행하고 되돌려요
            if '변형' not in conns: conns['변형'] = reset(eng, *DBS['변형'])
            for key, cx in ((b['id'], con), (b['id'] + '~v', conns['변형'])):
                cx.run('BEGIN'); rs = []
                for q in stm:
                    r = cx.run(q); r['sql'] = re.sub(r'\s+', ' ', q)[:200]; rs.append(r)
                    if r['kind'] == 'error' and '오류 예상' not in b['flags']: print(f'  !! {key} {eng}: {r["text"]}\n     {q[:120]}')
                cx.run('ROLLBACK'); out[key] = rs
            VER[eng] = con.version
            continue
        rs = []
        for q in stm:
            r = con.run(q); r['sql'] = re.sub(r'\s+', ' ', q)[:200]; rs.append(r)
            exp = '오류 예상' in b['flags'] or f'{ENG[eng].name} 오류 예상' in b['flags']
            if r['kind'] == 'error' and not exp: print(f'  !! {b["id"]} {eng}: {r["text"]}\n     {q[:120]}')
        if any('오류 예상' in x for x in b['flags']) and ('오류 예상' in b['flags'] or f'{ENG[eng].name} 오류 예상' in b['flags']) and not any(r['kind'] == 'error' for r in rs):
            print(f'  !! {b["id"]} {eng}: 오류를 예상했는데 성공함')
        out[b['id']] = rs
        VER[eng] = con.version
    for x in conns.values(): x.close()
    return out

def sig(blocks):
    return hashlib.sha1(json.dumps([(b['id'], b['eng'], b['flags'], b['sql']) for b in blocks], ensure_ascii=False).encode()).hexdigest()[:16]

def load(c, eng):
    f = RES / f'{c}.{eng}.json'
    return json.loads(f.read_text()) if f.exists() else None

def cmd_run(args):
    RES.mkdir(exist_ok=True)
    force = '--force' in args; args = [a for a in args if a != '--force']
    engs = [a for a in args if a in ENG] or list(ENG)
    want = [a for a in args if a not in ENG]
    ch = blocks_by_chapter()
    for c, bl in ch.items():
        if want != ['all'] and c not in want: continue
        h = sig(bl); jobs = []
        for e in engs:
            old = load(c, e)
            if want == ['all'] and not force and old and old['sig'] == h: continue
            def job(e=e):
                try:
                    r = run_chapter(c, e, bl)
                    (RES / f'{c}.{e}.json').write_text(json.dumps(dict(sig=h, version=VER.get(e), results=r), ensure_ascii=False, indent=1))
                except BaseException as x:
                    print(f'  !! {c} {e}: {type(x).__name__} {x}')
            t = threading.Thread(target=job); t.start(); jobs.append(t)
        for t in jobs: t.join()
        if jobs: print(f'{c}장 실행: 블록 {len(bl)}개 {engs}')
    if VER:
        v = versions(); v.update(VER); (RES / 'versions.json').write_text(json.dumps(v))

VOLATILE = re.compile(r'(?i)^\s*(explain|show|analyze)|(?i:performance_schema|pg_stat|pg_locks|now\(|current_timestamp|connection_id|pg_backend_pid|innodb_|ctid|xmin|pg_current|uuid|random|rand\(|information_schema|pg_relation|pg_total|txid|version\(|버전)')
def cmd_verify(args):
    ch = blocks_by_chapter(); bad = 0
    for c, bl in ch.items():
        if args and c not in args: continue
        for e in ENG:
            old = load(c, e)
            if not old: print(f'{c} {e}: 저장된 결과 없음'); bad += 1; continue
            new = json.loads(json.dumps(run_chapter(c, e, bl)))
            for b in bl:
                if VOLATILE.search(b['sql']) or '변동' in b['flags']: continue
                for key in (b['id'], b['id'] + '~v'):
                    # MySQL이 표를 바꿀 때 쓰는 임시 이름(#sql-1_e7a)은 실행마다 달라요
                    o, n = (re.sub(r'#sql-[0-9a-f_]+', '#sql', json.dumps(x, ensure_ascii=False)) for x in (old['results'].get(key), new.get(key)))
                    if o != n: bad += 1; print(f'  다름 {key} {e}')
        print(f'{c}장 재실행 비교 끝')
    print('다른 곳', bad)

# ---------------------------------------------------------------- 결과 그리기
def width(s): return sum(2 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in s)
def md_table(r):
    esc = lambda v: 'NULL' if v is None else (str(v).replace('|', '\\|').replace('\n', '<br>') or '(빈 문자열)')
    head = '| ' + ' | '.join(esc(c) for c in r['cols']) + ' |'
    sep = '|' + '|'.join('---:' if n else '---' for n in r['num']) + '|'
    body = ['| ' + ' | '.join(esc(v) for v in row) + ' |' for row in r['rows']]
    if not body: return '```text\n(결과 0행)\n```'
    return '\n'.join([head, sep] + body)
def as_text(r, cut=None):
    if len(r['cols']) == 1 or r['cols'][:1] == ['Table'] or r['cols'][:1] == ['View']:
        col = 0 if len(r['cols']) == 1 else 1
        t = '\n'.join(str(row[col]) for row in r['rows'])
        ls = t.split('\n')
        if cut and len(ls) > cut: ls = ls[:cut] + ['… (이하 생략)']
        return '\n'.join(x.rstrip() for x in ls)
def is_text(r):
    return r['kind'] == 'rows' and (r['cols'][0] in ('EXPLAIN', 'QUERY PLAN') or r['cols'][:2] in (['Table', 'Create Table'], ['View', 'Create View']))

def wrap(s, lim=80, pad='    '):
    """긴 오류 글을 빈칸에서 줄바꿈해요. 글자는 그대로예요"""
    out = []
    for L in s.split('\n'):
        cur = ''
        for w in re.split(r'(?<= )', L):
            if cur.strip() and width(cur) + width(w) > lim: out.append(cur.rstrip()); cur = pad + (' ' * (len(L) - len(L.lstrip())))
            cur += w
        out.append(cur.rstrip())
    return '\n'.join(out)

def render(ident, opts):
    c = ident.split('-')[0]; key = ident + ('~v' if '변형' in opts else '')
    v = versions(); my, pg = load(c, 'mysql'), load(c, 'pg')
    R = {e: (d['results'].get(key) if d else None) for e, d in (('mysql', my), ('pg', pg))}
    vn = {'mysql': f'MySQL {v.get("mysql", "8.4")}', 'pg': f'PostgreSQL {v.get("pg", "17")}'}
    only = [o for o in opts if o in ENG]
    engs = only or [e for e in ENG if R[e]]
    if not engs or any(not R[e] for e in engs): return None, f'결과 없음 {ident} {opts}'
    last = '마지막' in opts; cut = next((int(o[3:]) for o in opts if o.startswith('머리=')), None)
    # 준비용으로 성공한 DDL·INSERT는 숨겨요. 다른 결과가 하나도 없으면 그대로 보여 줘요. '전부'를 붙이면 다 보여 줘요.
    quiet = lambda r: re.match(r'(?i)analyze table (?!.*histogram)', r['sql'], re.S) or r['kind'] == 'ok' and not r.get('warnings') and re.match(r'(?i)(create|insert|drop|alter|set|begin|rollback|commit|start|analyze|vacuum|use|grant|comment|reset|flush|prepare|deallocate|checkpoint|do|select\s.*\binto @)', r['sql'], re.S)
    def choose(rs):
        if last: return [r for r in rs if r['kind'] == 'rows'][-1:] or rs[-1:]
        if '전부' in opts: return rs
        return [r for r in rs if not quiet(r)] or rs
    keep = None
    if len(engs) == 2 and '전부' not in opts and not last:
        k = [i for i, (x, y) in enumerate(zip(R['mysql'], R['pg'])) if not (quiet(x) and quiet(y))]
        keep = k or None
    pick = {e: ([R[e][i] for i in keep] if keep else choose(R[e])) for e in engs}
    cols = next((o[2:].split(',') for o in opts if o.startswith('열=')), None)      # 결과의 일부 열만 보여 줘요
    if cols:
        def cut_cols(r):
            if r['kind'] != 'rows' or not all(c in r['cols'] for c in cols): return r
            ix = [r['cols'].index(c) for c in cols]
            return {**r, 'cols': cols, 'num': [r['num'][i] for i in ix], 'rows': [[row[i] for i in ix] for row in r['rows']]}
        pick = {e: [cut_cols(r) for r in rs] for e, rs in pick.items()}
    warnmsg = None
    def short(s):
        if width(s) <= 78: return s
        while width(s) > 75: s = s[:-1]
        return s.rstrip() + ' …'
    show_sql = lambda rs: len([z for z in rs if z['kind'] != 'rows']) > 1
    def one(rs):
        parts, log = [], []
        def flush():
            if log: parts.append('```text\n' + '\n'.join(log) + '\n```'); log.clear()
        for r in rs:
            if r['kind'] == 'rows':
                flush()
                if '세로' in opts and r['rows']:
                    w = max(width(x) for x in r['cols'])
                    parts.append('```text\n' + '\n'.join(' ' * (w - width(k)) + f'{k}: {"NULL" if x is None else x}' for k, x in zip(r['cols'], r['rows'][0])) + '\n```')
                elif is_text(r): parts.append('```text\n' + as_text(r, cut).rstrip() + '\n```')
                else: parts.append(md_table(r))
            else:
                if show_sql(rs):
                    if log: log.append('')
                    log.append('> ' + short(r['sql']))
                log.append(wrap(r['text']))
            for w in r.get('warnings', []): log.append(w if w.startswith(('NOTICE', 'WARNING')) else '경고: ' + w)
        flush()
        return '\n\n'.join(parts)
    # 옵션은 화면에 안 보이는 주석으로 남기고, 읽는 사람에게는 무엇을 줄였는지만 말로 알려 줘요
    keep_o = ' '.join(o for o in opts if o not in ENG and o != '비교')
    say = ', '.join(t for k, t in (('열=', '일부 열만'), ('마지막', '마지막 결과만'), ('변형', '변형 데이터')) if k in keep_o)
    tag = (f' ({say})' if say else '') + (f' <!--옵션 {keep_o}-->' if keep_o else '')
    if len(engs) == 1:
        e = engs[0]
        return f'**실행 결과 {ident}** · {vn[e]}에서 직접 실행{tag}\n\n' + one(pick[e]), None
    a, b = pick['mysql'], pick['pg']
    same = len(a) == len(b) and all(x['kind'] == y['kind'] and (x['kind'] != 'rows' or x['rows'] == y['rows']) for x, y in zip(a, b))
    has_nonrow = any(x['kind'] != 'rows' for x in a)
    if same and not has_nonrow: opts = [o for o in opts if o != '비교']
    if '비교' in opts or not same:
        if '비교' not in opts: warnmsg = f'두 엔진 결과가 다름 {ident}'
        return (f'**실행 결과 {ident}** · 두 엔진에서 직접 실행{tag}\n\n' + f'{vn["mysql"]}\n\n' + one(a) + f'\n\n{vn["pg"]}\n\n' + one(b)), warnmsg
    head = f'**실행 결과 {ident}** · {vn["mysql"]}, {vn["pg"]}에서 직접 실행, 결과 같음{tag}\n\n'
    if not has_nonrow: return head + one(a), None
    parts, log = [], []
    def flush():
        if log: parts.append('```text\n' + '\n'.join(log) + '\n```'); log.clear()
    pad = lambda n, t: f'{n:<11}' + t.replace('\n', '\n' + ' ' * 11)
    for x, y in zip(a, b):
        if x['kind'] == 'rows': flush(); parts.append(md_table(x))
        else:
            if log: log.append('')
            if show_sql(a): log.append('> ' + short(x['sql']))
            log.append(pad('MySQL', wrap(x['text'], 69))); [log.append(pad('', '경고: ' + w)) for w in x.get('warnings', [])]
            log.append(pad('PostgreSQL', wrap(y['text'], 69))); [log.append(pad('', w)) for w in y.get('warnings', [])]
    flush()
    head = head.replace('직접 실행, 결과 같음', '직접 실행')
    return head + '\n\n'.join(parts), None

def render_session(ident, eng):
    f = RES / f'session_{ident}.{eng}.json'
    if not f.exists(): return None, f'세션 결과 없음 {ident} {eng}'
    d = json.loads(f.read_text())
    names = d['sessions']
    out = [f'**두 세션 실행 결과 {ident}** ({eng}) · {d["engine"]}에서 직접 실행 · 격리 수준 {d["isolation"]}', '',
           '| 순서 | ' + ' | '.join(f'세션 {n}' for n in names) + ' |', '|---:|' + '---|' * len(names)]
    for i, st in enumerate(d['steps'], 1):
        cell = {n: '' for n in names}
        q = st['sql'].replace('|', '\\|')
        t = (f'`{q}`<br>' if q else '') + '→ ' + st['result'].replace('|', '\\|')
        cell[st['s']] = t
        out.append(f'| {i} | ' + ' | '.join(cell[n] for n in names) + ' |')
    return '\n'.join(out), None

def region_end(lines, i):
    """캡션 줄 i 다음에 오는, 도구가 만든 표·text 블록·엔진 이름 줄의 끝"""
    j = end = i + 1
    while j < len(lines):
        if lines[j] == '': j += 1; continue
        if lines[j].startswith('|'):
            while j < len(lines) and lines[j].startswith('|'): j += 1
            end = j; continue
        if lines[j] == '```text':
            while lines[j] != '```' or lines[j] == '```text': j += 1
            j += 1; end = j; continue
        if re.match(r'^(MySQL|PostgreSQL) [\d.]+$', lines[j]): j += 1; end = j; continue
        break
    return end

CAP = re.compile(r'^\*\*실행 결과 ((?:\d\d|W\d)-\d\d[a-z]?)\*\*(?: \(([^)]*)\))? · ')
CAPS = re.compile(r'^\*\*두 세션 실행 결과 ((?:\d\d|W\d)-\d\d[a-z]?)\*\* \((\w+)\)')
REGF = LAB / 'results' / 'filled.json'
REG = json.loads(REGF.read_text()) if REGF.exists() else {}
def fill_results(text, name):
    lines, out, i, warns = text.split('\n'), [], 0, []
    while i < len(lines):
        L = lines[i]
        pre = '> ' if L.startswith('> ') else ''
        body = L[len(pre):]
        m = re.match(r'^@결과 (\S+)(.*)$', body); c = CAP.match(body)
        m2 = re.match(r'^@세션 (\S+) (\w+)$', body); c2 = CAPS.match(body)
        if not (m or c or m2 or c2): out.append(L); i += 1; continue
        if pre:
            j = i
            while j < len(lines) and lines[j].startswith('>'): j += 1
            sub = [re.sub(r'^> ?', '', x) for x in lines[i:j]]
        else: sub = lines[i:]
        if m: r, w = render(m[1], m[2].split())
        elif c:
            tail = body[c.end():]; mo = re.search(r'<!--옵션 (.*?)-->', tail); o = (mo[1] if mo else c[2] or '').split()
            if tail.startswith('두 엔진'): o.append('비교')
            elif re.match(r'MySQL [\d.]+에서', tail): o.append('mysql')
            elif re.match(r'PostgreSQL [\d.]+에서', tail): o.append('pg')
            r, w = render(c[1], [x for x in dict.fromkeys(o)])
        elif m2: r, w = render_session(m2[1], m2[2])
        else: r, w = render_session(c2[1], c2[2])
        if w: warns.append(f'{name}:{i + 1} {w}')
        if r is None: out.append(L); i += 1; continue
        prev = REG.get(f'{name}|{sub[0]}') if (c or c2) else None
        if prev and '\n'.join(sub).startswith(prev): n = prev.count('\n') + 1   # 지난번에 채운 만큼만 바꿈. 바로 뒤에 손으로 쓴 표는 지킴
        else: n = region_end(sub, 0) if (c or c2) else 1
        REG[f"{name}|{r.split(chr(10))[0]}"] = r
        out += [(pre + x).rstrip() if pre else x for x in r.split('\n')]
        i += n
    return '\n'.join(out), warns

def fill_counts(text, name):
    """맞는 줄 수: … <!--줄수 W1-04-->  의 숫자를 저장된 결과에서 채움"""
    def f(m):
        c = m[1].split('-')[0]; d = load(c, 'mysql'); d = d if d and m[1] in d['results'] else load(c, 'pg')
        if not d or m[1] not in d['results']: return m[0]
        n = [len([r for r in d['results'][k] if r['kind'] == 'rows'][-1]['rows']) for k in (m[1], m[1] + '~v')]
        return f'**맞는 줄 수** 기본 {n[0]}줄, 변형 {n[1]}줄 <!--줄수 {m[1]}-->'
    return re.sub(r'\*\*맞는 줄 수\*\*[^\n]*?<!--줄수 (\S+?)-->', f, text)

def fill_files(text, name):
    """```java title="java/X.java#region" 블록을 파일 내용으로 채움"""
    warns, lines = [], text.split('\n')
    for s, e, info, body, pre in reversed(fences(text)):
        m = re.search(r'title="_실습/([^"#]+)(?:#([^"]+))?"', info)
        if not m: continue
        f = LAB / m[1]
        if not f.exists(): warns.append(f'{name}: 파일 없음 {f}'); continue
        t = f.read_text().rstrip('\n').split('\n')
        if m[2]:
            a = [k for k, x in enumerate(t) if re.search(r'#region ' + re.escape(m[2]) + r'\s*$', x)]
            if not a: warns.append(f'{name}: 구역 없음 {m[0]}'); continue
            b = next(k for k in range(a[0], len(t)) if '#endregion' in t[k])
            t = t[a[0] + 1:b]
            ind = min((len(x) - len(x.lstrip()) for x in t if x.strip()), default=0); t = [x[ind:] for x in t]
        t = [x for x in t if '#region' not in x and '#endregion' not in x]
        lines[s + 1:e] = [pre + x if pre else x for x in t]
    return '\n'.join(lines), warns

# ---------------------------------------------------------------- 링크
def headings(f):
    text = f.read_text(); inf = set()
    for s, e, *_ in fences(text): inf.update(range(s, e + 1))
    return [(i, len(m[1]), m[2].strip()) for i, L in enumerate(text.split('\n')) if i not in inf and (m := re.match(r'^(#{1,6}) (.*)$', L))]
def target_map():
    t = {}
    for f in md_files():
        for _, lv, h in headings(f):
            m = re.match(r'^(\d\d)장\. ', h) or re.match(r'^(\d{1,2}\.\d{1,2}) ', h) or re.match(r'^(문제 \d\d)', h) or re.match(r'^(풀이 \d\d)', h) or re.match(r'^(면접 \d\d)', h)
            if m: t[m[1]] = (f.stem, h)
    return t
def link_heading(h): return re.sub(r'\s+', ' ', re.sub(r'[|#^\[\]]|%%|:', ' ', h)).strip()
LINK = re.compile(r'\[\[(?:[^\]|]*#[^\]|]*?\\?\|)?((?:\d\d장?|\d{1,2}\.\d{1,2}절?|문제 \d\d|풀이 \d\d|면접 \d\d))\]\]')
def fix_links(text, stem, tm, name):
    warns, out, fence = [], [], False
    for L in text.split('\n'):
        if re.match(r'^\s*(> ?)*```', L): fence = not fence
        if fence or '[[' not in L: out.append(L); continue
        tab = re.match(r'^\s*(> ?)*\|', L)
        def f(m):
            k = m[1].rstrip('장절') if m[1][0].isdigit() else m[1]
            if k not in tm: warns.append(f'{name}: 링크 대상 없음 {m[1]}'); return m[0]
            fs, h = tm[k]; bar = '\\|' if tab else '|'
            txt = m[1] if re.fullmatch(r'\d\d', k) else (m[1] if k[0].isdigit() else k)
            return f'[[{"" if fs == stem else fs}#{link_heading(h)}{bar}{txt}]]'
        out.append(LINK.sub(f, L))
    return '\n'.join(out), warns

def extract():
    d = LAB / 'chapters'; d.mkdir(exist_ok=True)
    for c, bl in blocks_by_chapter().items():
        for e, ext, use in (('mysql', 'mysql', 'USE {};'), ('pg', 'postgres', '\\c {}')):
            cur, o = 'dblab', [f'-- {c}장 실습 SQL ({ENG[e].name}). 본문에서 자동으로 뽑은 파일이에요. 고칠 때는 본문을 고쳐요.',
                               f'-- 실행: ./lab.sh run {ext} {c}   (실습 DB를 처음 상태로 되돌린 뒤 실행해요)', '']
            for b in bl:
                if b['eng'] not in ('공통', ENG[e].name) or '실행 안 함' in b['flags']: continue
                db = DBS[which_db(b)][0]
                if db != cur: o += [use.format(db)]; cur = db
                s = b['sql'].rstrip()
                if '한 문장' in b['flags'] and e == 'mysql': s = 'DELIMITER //\n' + s.rstrip(';') + ' //\nDELIMITER ;'
                elif not s.rstrip().endswith(';'): s += ';'
                if '연습 DB' in b['flags']: s = f'BEGIN;\n{s}\nROLLBACK;'
                who = next((f[3:] for f in b['flags'] if f.startswith('계정 ')), None)
                if who and e == 'pg': s = f'\\connect {db} {who}\n{s}\n\\connect {db} postgres'
                if who and e == 'mysql': s = f'-- 이 블록은 다른 계정으로 접속해서 실행해요: ./lab.sh as {who} mysql {db}\n' + re.sub(r'(?m)^', '-- ', s)
                o += [f'-- [{b["id"]}] {b["eng"]} {b["note"]}'.rstrip(), s, '']
            (d / f'{c}.{ext}.sql').write_text('\n'.join(o))

def cmd_sync(args):
    ws = []
    for f in md_files():
        t0 = t = f.read_text()
        t, w = fill_results(t, f.name); ws += w
        t, w = fill_files(t, f.name); ws += w
        t = fill_counts(t, f.name)
        if t != t0: f.write_text(t)
    tm = target_map()
    for f in md_files():
        t0 = f.read_text(); t, w = fix_links(t0, f.stem, tm, f.name); ws += w
        if t != t0: f.write_text(t)
    REGF.write_text(json.dumps(REG, ensure_ascii=False, indent=0))
    extract()
    miss = sorted({w.split('링크 대상 없음 ')[1] for w in ws if '링크 대상 없음' in w})
    for w in ws:
        if '링크 대상 없음' not in w: print('경고', w)
    print('sync 끝, 경고', len([w for w in ws if '링크 대상 없음' not in w]), '· 아직 없는 링크 대상:', ' '.join(miss) or '없음')

# ---------------------------------------------------------------- 검사
def cmd_check(args):
    bad = []; names = collections.defaultdict(list)
    files = md_files(); allp = ROOT / 'Database_SQL_All_in_One.md'
    if allp.exists(): files = files + [allp]
    PICS = {p.name: p for p in ROOT.rglob('assets/*.svg')}; used = set()
    H = {f.stem: [link_heading(h) for _, _, h in headings(f)] for f in files}
    for f in files:
        t = f.read_text(); lines = t.split('\n'); inf = set()
        for s, e, info, body, pre in fences(t):
            inf.update(range(s, e + 1))
            if not info: bad.append(f'{f.name}:{s + 1} 언어 없는 코드 블록')
            if e >= len(lines): bad.append(f'{f.name}:{s + 1} 닫히지 않은 코드 블록')
            if info.split(' ')[0] == 'sql' and body and not LABEL.match(body[0]) and 'title=' not in info and not re.match(r'^-- \((발췌|의사코드|실행 안 함)', body[0]):
                bad.append(f'{f.name}:{s + 1} 라벨 없는 SQL 블록: {body[0][:40]}')
        dup = [h for h, n in collections.Counter(H[f.stem]).items() if n > 1]
        for h in dup: bad.append(f'{f.name} 제목 중복: {h}')
        for i, L in enumerate(lines):
            if i in inf: continue
            if re.match(r'^(> )?@(결과|세션)', L): bad.append(f'{f.name}:{i + 1} 채우지 않은 결과: {L}')
            x = re.sub(r'`[^`]*`', lambda m: 'x' * len(m[0]), L)
            for m in re.finditer(r'\*\*(?=\S)(.+?)(?<=\S)\*\*', x):
                nxt = x[m.end():m.end() + 1]
                if re.match(r'[\w가-힣]', nxt or ' ') and re.search(r'[^\w\s가-힣]$', L[m.start():m.end() - 2]): bad.append(f'{f.name}:{i + 1} 굵은 글씨 닫힘 문제: {L[m.start():m.end() + 5]}')
                prv = x[m.start() - 1:m.start()] if m.start() else ''
                if re.match(r'[\w가-힣]', prv or ' ') and re.match(r'[^\w\s가-힣]', L[m.start() + 2]): bad.append(f'{f.name}:{i + 1} 굵은 글씨 열림 문제: {L[m.start() - 3:m.end()]}')
            if len(re.findall(r'\*\*', x)) % 2: bad.append(f'{f.name}:{i + 1} 별표 짝 안 맞음: {L[:60]}')
            for m in re.finditer(r'\[\[([^\]|#]*)(?:#([^\]|]*?))?(?:\\?\|([^\]]*))?\]\]', L):
                if x[m.start()] != '[': continue   # 코드 안의 대괄호는 링크가 아니에요
                stem = m[1].rstrip('\\') or f.stem
                if stem.endswith('.svg'):
                    used.add(stem)
                    if stem not in PICS: bad.append(f'{f.name}:{i + 1} 그림 파일 없음: {m[0]}')
                    continue
                if stem not in H:
                    if stem not in KNOWN: bad.append(f'{f.name}:{i + 1} 링크 파일 없음: {m[0]}')
                elif m[2] and m[2] not in H[stem]: bad.append(f'{f.name}:{i + 1} 링크 제목 없음: {m[0]}')
            for m in re.finditer(r'\]\((?!https?://|#|mailto:)([^)]+)\)', x):
                p = (f.parent / m[1].split('#')[0])
                if not p.exists(): bad.append(f'{f.name}:{i + 1} 파일 링크 없음: {m[1]}')
        # 표의 열 개수
        i = 0
        while i < len(lines):
            if i not in inf and re.match(r'^(> ?)*\|', lines[i]) and i + 1 < len(lines) and re.match(r'^(> ?)*\|[\s:|-]+\|?$', lines[i + 1]):
                cnt = lambda s: len(re.findall(r'(?<!\\)\|', re.sub(r'`[^`]*`', lambda m: m[0].replace('\\|', '_'), s)))
                n = cnt(lines[i]); j = i
                while j < len(lines) and re.match(r'^(> ?)*\|', lines[j]):
                    if cnt(lines[j]) != n: bad.append(f'{f.name}:{j + 1} 표 열 개수 {cnt(lines[j])}≠{n}: {lines[j][:60]}')
                    j += 1
                i = j
            i += 1
    for n, p in PICS.items():
        s = p.read_text(); box = float(re.search(r'viewBox="0 0 ([\d.]+)', s)[1]); small = min(float(x) for x in re.findall(r'font-size="([\d.]+)"', s)) * min(1, 700 / box)
        if small < 12: bad.append(f'{n} 화면에서 가장 작은 글자 {small:.1f}px')
        if n not in used: bad.append(f'{n} 어디에도 쓰지 않은 그림')
        if not any(n[:-4] in c.read_text() for c in (ROOT / '_설계문서' / '그림').glob('*.py')): bad.append(f'{n} 그린 코드 없음')
    ch = blocks_by_chapter()
    txt = '\n'.join(f.read_text() for f in md_files())
    for c, bl in ch.items():
        for e in ENG:
            d = load(c, e)
            if any(b['eng'] in ('공통', ENG[e].name) for b in bl) and (not d or d['sig'] != sig(bl)): bad.append(f'{c}장 {e} 실행 결과가 오래됨')
    for b in bad: print(b)
    print('문제', len(bad), '· 파일', len(files), '· SQL 블록', sum(len(b) for b in ch.values()))
def cmd_wide(args):
    """wide 26 [80]: 코드 블록에서 화면(약 80칸)을 넘는 줄"""
    lim = int(args[1]) if len(args) > 1 else 80
    for f in md_files():
        ch = None; lines = f.read_text().split('\n'); inside = {}
        for s, e, info, *_ in fences('\n'.join(lines)):
            for i in range(s + 1, e): inside[i] = info
        for i, L in enumerate(lines):
            m = re.match(r'^#{2,3} (?:(\d\d)장|(?:문제|풀이) (\d\d))', L); ch = (m[1] or 'W' + m[2]) if m else ch
            if (not args or ch == args[0]) and i in inside and width(L) > lim: print(f'{ch}장 {i + 1} ({width(L)}칸) {L[:70]}')
KNOWN = {'Database_SQL_All_in_One', 'Flyway_길라잡이'}   # 통합본과 위키에 원래 있는 노트

# ---------------------------------------------------------------- 통합본
def cmd_build(args):
    files = md_files(); stems = {f.stem for f in files}
    head = ['---', 'title: Database & SQL A to Z 전체 통합본', 'tags: [database]', 'checked: 2026-12-23', '---', '',
            '# Database & SQL A to Z 전체 통합본', '',
            '> [!note] 이 파일은', '> 개별 원고를 순서대로 합친 파일이에요. 내용은 같고, 링크만 이 파일 안을 가리키게 바꿨어요. 고칠 때는 개별 원고를 고치고 통합본을 다시 만들어요.', '',
            '## 통합본 목차', '']
    body = []
    for f in files:
        t = re.sub(r'^---\n.*?\n---\n', '', f.read_text(), count=1, flags=re.S).strip('\n')
        hs = headings(f); h1 = next(h for _, lv, h in hs if lv == 1)
        head.append(f'- [[#{link_heading(h1)}|{h1}]]')
        if f in PARTS:
            for _, lv, h in hs:
                if re.match(r'^\d\d장\. ', h): head.append(f'  - [[#{link_heading(h)}|{h}]]')
        def fx(m):
            fs, anchor, bar, txt = m[1], m[2], m[3], m[4]
            if fs and fs not in stems: return m[0]
            if not anchor:
                f2 = next(x for x in files if x.stem == (fs or f.stem)); a = link_heading(next(h for _, lv, h in headings(f2) if lv == 1))
            else: a = anchor
            return f'[[#{a}{bar or "|"}{txt or fs}]]'
        o, fence = [], False
        for L in t.split('\n'):
            if re.match(r'^\s*(> ?)*```', L): fence = not fence
            if not fence:
                L = re.sub(r'\[\[([^\]|#\\]*)(?:#([^\]|\\]*))?(?:(\\?\|)([^\]]*))?\]\]', fx, L)
                L = re.sub(r'\]\(\.\./', '](', L)
            o.append(L)
        body += ['', '---', ''] + o
    p = ROOT / 'Database_SQL_All_in_One.md'
    p.write_text('\n'.join(head + body) + '\n')
    print('통합본', p.stat().st_size // 1024, 'KB')

if __name__ == '__main__':
    a = sys.argv[1:]
    if not a: print(__doc__); sys.exit()
    {'run': cmd_run, 'verify': cmd_verify, 'sync': cmd_sync, 'check': cmd_check, 'wide': cmd_wide, 'build': cmd_build}[a[0]](a[1:])

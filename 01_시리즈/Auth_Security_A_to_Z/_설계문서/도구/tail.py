"""AS_검증_기록과_참고자료를 만들어요. 카드의 판정과 증거를 모아 표로 만들고, 장마다 출처를 모으고, 다시 돌린 결과를 붙여요.
돌리는 때: 카드, labs.txt, 장의 출처를 고친 뒤.  python3 _설계문서/도구/tail.py  다음에 as_book.py all"""
import re
from collections import Counter
from pathlib import Path

B = Path(__file__).resolve().parents[2]; CARDS = B / '_설계문서/카드'; HERE = Path(__file__).parent
WORDS = ['통과', '일부 확인', '실패', '미실행']
GROUP = dict(A='토큰을 배우기 전에 허용 여부부터', B='회원, 본인확인, 외부 계정', C='스프링 프로젝트와 관찰 지점', D='쿠키 로그인과 Bearer API', E='인가 코드와 PKCE', F='JWT 확인', G='범위와 현재 권한', H='갱신과 로그아웃', I='웹소켓 권한', J='브라우저와 내부 서비스', K='비밀값 없는 조사', L='통합 프로젝트')
# 가장 높이 밟은 계단. 적지 않은 것은 진짜 HTTP
STEP = {'계산과 모형': 'A01 B01 K01', '설정과 보고서': 'C01 C06', '앱 안의 시험': 'C02', '진짜 DB': 'G06 H02 H03 H04', '진짜 Redis': 'J04 J05 K06', '진짜 브라우저': 'C04 D06 J01', '네 프로세스': 'L01 L02 L03 L04 L05 L06'}
level = lambda i: next((k for k, v in STEP.items() if i in v.split()), '진짜 HTTP')

runs = {l.split()[0]: l.split()[2:] for l in (B / '_실습/labs.txt').read_text(encoding='utf-8').splitlines() if l.strip() and not l.startswith('#')}
def proof(i):      # 카드의 기록이 있어야 표에 실어요
    if not (B / f'_실습/기록/cards/{i}.txt').is_file(): raise SystemExit(f'기록이 없어요: {i}')
    return ', '.join(f"`{n.split('#')[0]}`" for n in runs[i])

count, rows = {}, []
for f in sorted(CARDS.glob('AS_[A-L]0?.md')):
    i, text = f.stem[3:], f.read_text(encoding='utf-8')
    verdict = next(w for w in WORDS if re.search(rf'^판정: *\*\*{w}\*\*', text, re.M))
    count.setdefault(i[0], Counter())[verdict] += 1
    rows.append(f"| [[AS_실습_과제와_기록#^{i.lower()}\\|{i}]] | {text.splitlines()[0]} @@{verdict}@@ {level(i)} | {proof(i)} |")
total = Counter(); [total.update(c) for c in count.values()]
judge = ['| ' + ' | '.join(WORDS) + ' | 모두 |', '|' + '---:|' * 5, '| ' + ' | '.join(f'**{total[w]}**' for w in WORDS) + f' | {sum(total.values())} |']
table = []; same = total['통과'] == sum(total.values())      # 모두 통과면 상태 칸을 없애 표를 넓혀요
rows = [re.sub(r'@@(.+?)@@', '|' if same else r'| \1 |', r) for r in rows]
for g in GROUP:
    table += ['', f'**{g} {GROUP[g]}**', '', '| 번호 | 과제 |' + ('' if same else ' 상태 |') + ' 가장 높은 계단 | 돌린 것 |', '|---|---|---|---|' + ('' if same else '---|')] + [r for r in rows if r.startswith(f'| [[AS_실습_과제와_기록#^{g.lower()}')]
levels = Counter(level(f.stem[3:]) for f in sorted(CARDS.glob('AS_[A-L]0?.md')))

KIND = [('rfc-editor|ietf', 'IETF의 RFC와 초안'), ('openid.net|connect2id', 'OpenID'), ('spring.io', 'Spring 공식 문서'), ('owasp|/OWASP/', 'OWASP'), ('nist.gov', 'NIST'), ('developer.mozilla|w3.org|w3c.github|whatwg|developer.chrome', '브라우저와 웹 표준'), ('postgresql|redis.io|nginx.org|h2database|stomp', '저장소와 길목의 문서'),
        ('kakao|developers.google|firebase|developer.apple|apps.apple|developer.android', '로그인과 모바일 제공자'), ('aws.amazon|docs.oracle|docs.github', '클라우드와 도구 문서'), ('law.go.kr|kisa|nepla', '법령과 KISA')]
sites, out, missing, seen = Counter(), [], [], set()
for n in range(1, 19):
    s = next(B.glob(f'AS-{n}부_*.md')).read_text(encoding='utf-8'); body = []
    for m in re.finditer(r'^## (\d\d)장\. .*?\^as-\d\d$(.*?)(?=^## \d\d장|\Z)', s, re.M | re.S):
        items = re.findall(r'^- (.+)$', m[2][m[2].rfind('### 출처'):], re.M)
        did = [l for l in items if l.startswith('실행한 것')]; read = [l for l in items if not l.startswith('실행한 것')]
        if not read or not did: missing.append(m[1])
        for l in read:
            for u in re.findall(r'\]\((https?://[^)#]+)', l):
                if u in seen: continue
                seen.add(u); sites[next((k for p, k in KIND if re.search(p, u)), '그 밖의 글')] += 1
        body += ['>', f'> **{{{{{m[1]}}}}}**', '>'] + [f'> - {l}' for l in read + did]
    out += ['', f"> [!note]- {re.search(r'^# (.+?) \^', s, re.M)[1]}", *body]
if missing: raise SystemExit(f'출처나 실행 기록이 없는 장: {missing}')

text = (HERE / 'AS_tail.md').read_text(encoding='utf-8')
parts = dict(STATE='아래 과제의 상태는 **모두 통과**예요. ' if same else '', JUDGE='\n'.join(judge), LEVELS=', '.join(f'{k} {v}개' for k, v in levels.most_common()), TABLE='\n'.join(table).strip('\n'), SITES=f'모두 {sum(sites.values())}곳이에요. ' + ', '.join(f'{k} {v}' for k, v in sites.most_common()) + '.',
             SOURCES='\n'.join(out).strip('\n'), AGAIN=(HERE / 'AS_again.md').read_text(encoding='utf-8').strip())
for k, v in parts.items(): text = text.replace(f'@@{k}@@', v)
(B / 'AS_검증_기록과_참고자료.md').write_text(text, encoding='utf-8'); print(len(text), dict(sites), dict(levels))

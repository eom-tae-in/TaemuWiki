"""38장: GitHub의 신분증(OIDC 토큰)과 AWS 역할의 신뢰 조건. 서명은 openssl로 진짜로 하고, 조건은 IAM의 StringEquals와 StringLike를 옮겼어요.
진짜 GitHub도 AWS도 부르지 않아요. 저장소 이름과 계정 번호는 지어낸 값이에요."""
import base64, fnmatch, json, subprocess, sys, tempfile, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent.parent)); from table import flush
ISS = 'https://token.actions.githubusercontent.com'; D = Path(tempfile.mkdtemp())
b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b'=').decode(); un = lambda s: base64.urlsafe_b64decode(s + '=' * (-len(s) % 4))
def ssl(*a, data=b''): return subprocess.run(['openssl', *map(str, a)], input=data, capture_output=True)
for n in ('github', 'other'): ssl('genrsa', '-out', D / n, 2048); ssl('rsa', '-in', D / n, '-pubout', '-out', D / f'{n}.pub')

def token(sub, aud='sts.amazonaws.com', age=0, key='github'):
    now = int(time.time()) - age
    head, body = {'alg': 'RS256', 'typ': 'JWT', 'kid': 'lab'}, {'iss': ISS, 'aud': aud, 'sub': sub, 'iat': now, 'exp': now + 300}
    text = b64(json.dumps(head).encode()) + '.' + b64(json.dumps(body).encode())
    return text + '.' + b64(ssl('dgst', '-sha256', '-sign', D / key, data=text.encode()).stdout)

#region check
def why(jwt, conditions):                                   # 역할을 빌려줄까? 막은 까닭을 돌려줘요
    text, sign = jwt.rsplit('.', 1); c = json.loads(un(text.split('.')[1]))
    (D / 's').write_bytes(un(sign))
    if ssl('dgst', '-sha256', '-verify', D / 'github.pub', '-signature', D / 's', data=text.encode()).returncode: return '서명이 다름'
    if c['iss'] != ISS: return '발급한 곳이 다름'
    if c['exp'] < time.time(): return '기한이 지남'
    for how, wants in conditions.items():
        for name, want in wants.items():
            has = c[name.rsplit(':', 1)[1]]                  # …:aud, …:sub
            ok = has == want if how == 'StringEquals' else fnmatch.fnmatchcase(has, want)
            if not ok: return name.rsplit(':', 1)[1] + ' 다름'
    return ''
#endregion check

G = 'token.actions.githubusercontent.com'; R = 'repo:moduta-lab/ride-api'
AUD = {f'{G}:aud': 'sts.amazonaws.com'}
policies = {
    'aud만': {'StringEquals': AUD},
    '저장소까지 (…:*)': {'StringEquals': AUD, 'StringLike': {f'{G}:sub': R + ':*'}},
    'main만': {'StringEquals': {**AUD, f'{G}:sub': R + ':ref:refs/heads/main'}},
    '환경 production만': {'StringEquals': {**AUD, f'{G}:sub': R + ':environment:production'}}}
cases = [('main에 올림', token(R + ':ref:refs/heads/main')), ('main, 환경 production', token(R + ':environment:production')),
         ('기능 브랜치', token(R + ':ref:refs/heads/try')), ('PR', token(R + ':pull_request')),
         ('남의 저장소의 main', token('repo:someone/else:ref:refs/heads/main')),
         ('10분 전에 받은 신분증', token(R + ':ref:refs/heads/main', age=600)), ('다른 열쇠로 서명', token(R + ':ref:refs/heads/main', key='other'))]
print('[신뢰 조건마다 누가 역할을 빌리나]')
flush([['누가', *policies]] + [[n, *(why(t, p) or '빌려줌' for p in policies.values())] for n, t in cases])

print('\n[2026-07-15 뒤에 만든 저장소의 신분증]')
new = 'repo:moduta-lab@1001/ride-api@2002:ref:refs/heads/main'; again = 'repo:moduta-lab@9009/ride-api@9010:ref:refs/heads/main'
old_p, new_p = policies['main만'], {'StringEquals': {**AUD, f'{G}:sub': new}}
flush([['sub', '이름만 적은 조건', '번호까지 적은 조건']] + [[n, why(token(s), old_p) or '빌려줌', why(token(s), new_p) or '빌려줌'] for n, s in (
    ('옛 모양: 이름만', R + ':ref:refs/heads/main'), ('새 모양: 이름@번호', new), ('같은 이름을 다시 차지한 남', again))])
print('\n[신분증 하나에 든 것]'); c = json.loads(un(cases[1][1].split('.')[1]))
for k in ('iss', 'aud', 'sub'): print(f'  {k}  {c[k]}')
print(f'  쓸 수 있는 시간  {(c["exp"] - c["iat"]) // 60}분 (이 실험에서 정한 값)')

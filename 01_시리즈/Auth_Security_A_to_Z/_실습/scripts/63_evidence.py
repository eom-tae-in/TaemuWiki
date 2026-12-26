"""배포의 근거 넷: 무엇이 들어 있나, 지난번과 무엇이 다른가, 비밀값이 섞였나, CI와 설정이 넓지 않나."""
import hashlib, pathlib, re, secrets, shutil, subprocess, sys

ROOT, TMP = pathlib.Path(__file__).resolve().parents[1], pathlib.Path(sys.argv[1])


def pad(s, w): return str(s) + ' ' * max(1, w - sum(2 if ord(c) >= 0x1100 else 1 for c in str(s)))
def row(ws, *cells): print(''.join(pad(c, w) for c, w in zip(cells, ws)).rstrip())


# #region parts
def parts(jars):
    """이름, 버전, 내용의 해시. 이름만으로는 무엇이 돌았는지 몰라요."""
    out = {}
    for jar in jars:
        name, version = jar.parent.parent.name, jar.parent.name
        out[name] = (version, hashlib.sha256(jar.read_bytes()).hexdigest())
    return out


def compare(before, after):
    for name in sorted(before.keys() | after.keys()):
        old, new = before.get(name), after.get(name)
        if old == new:
            continue
        if old is None or new is None:
            yield name, '새로 들어옴' if old is None else '빠짐'
        elif old[0] != new[0]:
            yield name, f'{old[0]} -> {new[0]}'
        else:
            yield name, f'{old[0]} 그대로인데 내용이 다름'
# #endregion


jars = [pathlib.Path(p) for p in (ROOT / 'java/target/run.path').read_text().strip().split(':') if p.endswith('.jar')]
now = parts(jars)
direct = set(re.findall(r'<artifactId>([^<]+)</artifactId>', re.search(r'<dependencies>.*</dependencies>', (ROOT / 'java/pom.xml').read_text(), re.S).group(0)))
print(f'pom.xml에 직접 적은 것 {len(direct)}개, 실제로 들어간 jar {len(now)}개')
for n in ('spring-boot', 'spring-security-core', 'nimbus-jose-jwt'):
    print(f'  {n} {now[n][0]}  sha256 {now[n][1][:12]}…')

# 다음 배포를 흉내 내요: 하나는 버전이 바뀌고, 하나는 같은 버전인데 내용이 바뀌고, 하나는 새로 들어와요
later = []
for jar in jars:
    name, version = jar.parent.parent.name, jar.parent.name
    if name == 'nimbus-jose-jwt': version = '10.9.2-lab'
    to = TMP / 'later' / name / version / jar.name; to.parent.mkdir(parents=True, exist_ok=True); shutil.copy(jar, to)
    if name == 'commons-logging': to.write_bytes(to.read_bytes() + b'\n')
    later.append(to)
extra = TMP / 'later/helper-lab/1.0/helper-lab-1.0.jar'; extra.parent.mkdir(parents=True); extra.write_bytes(b'lab'); later.append(extra)
print('\n다음 배포와 견줌')
for name, what in compare(now, parts(later)): row((28, 40), '  ' + name, what)

# #region secret
SHAPES = {
    '개인 키': re.compile(r'-----BEGIN [A-Z ]*PRIVATE KEY-----'),
    '값이 적힌 비밀': re.compile(r'(?i)(password|secret|api[_-]?key)\s*[=:]\s*'
                          r'(?!\$\{)[^\s"]{12,}'),
}


def look(text):
    return [name for name, shape in SHAPES.items() if shape.search(text)]
# #endregion


repo = TMP / 'repo'; repo.mkdir(); git = lambda *a: subprocess.run(['git', '-c', 'user.name=lab', '-c', 'user.email=lab@example.test', '-c', 'commit.gpgsign=false', *a], cwd=repo, check=True, capture_output=True, text=True).stdout
git('init', '-q'); conf = repo / 'application.properties'
conf.write_text('sms.api-key=' + secrets.token_urlsafe(24) + '\n'); git('add', '.'); git('commit', '-qm', 'add'); conf.write_text('sms.api-key=${SMS_API_KEY}\n'); git('commit', '-qam', 'remove secret')
print('\n비밀값 찾기'); row((28, 20), '  지금 파일', ', '.join(look(conf.read_text())) or '없음'); row((28, 20), '  지난 커밋까지', ', '.join(look(git('log', '-p'))) or '없음')

# #region workflow
def workflow(text):
    """넓은 권한과 바뀔 수 있는 이름을 찾아요. 모두 찾지는 못해요."""
    if not re.search(r'^permissions:', text, re.M):
        yield '권한을 안 적음'
    if 'pull_request_target' in text:
        yield '바깥 사람의 코드에 우리 권한'
    for name in re.findall(r'uses:\s*(\S+)', text):
        if not re.search(r'@[0-9a-f]{40}$', name):
            yield f'바뀔 수 있는 이름 {name}'
    if re.search(r'^env:(\n\s+.*)*secrets\.', text, re.M):
        yield '비밀값을 모든 단계에'
# #endregion


print('\nCI 설정')
for name in ('bad', 'good'):
    found = list(workflow((ROOT / f'scripts/63/{name}.yml').read_text()))
    print(f'  {name}.yml: {len(found)}가지'); [print('    ' + f) for f in found]

# #region config
MUST = {                       # 운영에서 이 값이어야 하는 것
    'server.servlet.session.cookie.secure': 'true',
    'spring.web.error.include-stacktrace': 'never',
    'spring.h2.console.enabled': 'false',
    'logging.level.org.springframework.security': 'INFO',
}


def wrong(*files):
    """뒤의 파일이 앞의 값을 덮어요. 안 적은 것도 알려 줘요."""
    real = {}
    for text in files:
        real |= dict(l.split('=', 1) for l in text.split() if '=' in l)
    return [f'{k} = {real.get(k, "안 적음")}' for k, v in MUST.items()
            if real.get(k) != v]
# #endregion


base = 'server.servlet.session.cookie.secure=true\nspring.web.error.include-stacktrace=never\nspring.h2.console.enabled=false\n'
prod = 'logging.level.org.springframework.security=TRACE\nspring.h2.console.enabled=true\n'
print('\n운영 설정: 공통 파일만 보면'); [print('  ' + w) for w in wrong(base)]
print('운영 설정: 운영 파일까지 합치면'); [print('  ' + w) for w in wrong(base, prod)]

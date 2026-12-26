#!/usr/bin/env bash
# 기준 코드에 적힌 버전과, 시험이 진짜로 쓰는 jar의 버전을 나란히 봐요.
set -e
cd "$(dirname "$0")/.."; export LC_ALL=C.UTF-8
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; cp lab10/pom.xml "$tmp"
( cd "$tmp" && mvn -q -B -ntp dependency:build-classpath -Dmdep.outputFile=path.txt -Dmdep.includeScope=test > log.txt 2>&1 ) || { tail -5 "$tmp/log.txt"; exit 1; }
jar() { tr ':' '\n' < "$tmp/path.txt" | sed -nE "s#.*/$1-([0-9][^/]*)\.jar#\1#p" | sort -u | paste -sd, ; }
${PY:-python3} - "$tmp/pom.xml" "$tmp/path.txt" "$(java -version 2>&1 | grep -v ^Picked | sed -nE 's/.*version "([^"]+)".*/\1/p')" "$(mvn -v 2>/dev/null | sed -nE 's/.*Apache Maven ([0-9.]+).*/\1/p')" <<'PYTHON'
import re, sys
pom, path = open(sys.argv[1], encoding='utf-8').read(), open(sys.argv[2]).read().replace(':', '\n')
pad = lambda s, w: str(s) + ' ' * max(0, w - sum(2 if ord(c) >= 0x1100 else 1 for c in str(s)))
row = lambda *c: print(''.join(pad(x, w) for x, w in zip(c, (36, 20, 20))).rstrip())
def used(name): return ', '.join(sorted(set(re.findall(rf'/{name}-(\d[^/\n]*)\.jar', path)))) or '없음'
def said(name):
    m = re.search(rf'<artifactId>{name}</artifactId>\s*<version>([^<]+)', pom); return m.group(1) if m else '안 적음'
prop = re.search(r'<(?:java\.version|release|maven\.compiler\.release)>([^<]+)', pom)
row('무엇', 'pom.xml에 적은 것', '진짜로 쓰는 것'); row('JDK', prop.group(1) if prop else '안 적음', sys.argv[3]); row('Maven', '안 적음', sys.argv[4])
row('spring-boot-starter-parent', said('spring-boot-starter-parent'), used('spring-boot'))
for n in ('spring-core', 'spring-security-config', 'spring-security-oauth2-authorization-server', 'spring-security-test', 'nimbus-jose-jwt', 'h2', 'tomcat-embed-core'): row(n.replace('spring-security-oauth2-', 'oauth2-'), said(n), used(n))
print(); print('시험이 쓰는 jar', len([p for p in path.split() if p.endswith('.jar')]), '개')
PYTHON

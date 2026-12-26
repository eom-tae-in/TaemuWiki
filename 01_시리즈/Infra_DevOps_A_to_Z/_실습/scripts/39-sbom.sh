# 39장: 이미지에 든 부품 목록, 알려진 약점, 서명. 셋은 저마다 다른 질문에 답해요
. "$(dirname "$0")/../common.sh"; img=$(image ride); s=store-$$; docker run -d --name $s -p 127.0.0.1::5000 registry:2 > /dev/null; undo "docker rm -f -v $s"; R=127.0.0.1:$(docker port $s 5000 | cut -d: -f2); until_ok 60 "curl -sf http://$R/v2/"; undo "docker rmi $R/ride-api:1 $R/ride-api:2"
put() { docker buildx build -q --push --provenance=false -t "$R/ride-api:$1" "$2" > /dev/null; docker buildx imagetools inspect "$R/ride-api:$1" --format '{{.Manifest.Digest}}'; }
mkdir "$TMP/a"; cp "$LAB08/demo/Dockerfile" "$TMP/a/"; jar > /dev/null; mkdir "$TMP/a/target"; cp "$LAB08/demo/target/ride-api.jar" "$TMP/a/target/"; good=$(put 1 "$TMP/a")
export SYFT_CHECK_FOR_APP_UPDATE=false COSIGN_PASSWORD=lab-only TRIVY_DISABLE_VEX_NOTICE=true
head_ "부품 목록 (SBOM)"; syft -q "registry:$R/ride-api@$good" -o spdx-json="$TMP/sbom.json" -o syft-json="$TMP/syft.json"
$PY - "$TMP/syft.json" <<'P'
import collections, json, sys
A = json.load(open(sys.argv[1]))['artifacts']; n = collections.Counter(a['type'] for a in A)
print('  ' + ', '.join(f'{k} {v}개' for k, v in n.most_common()))
for name in ('spring-boot', 'tomcat-embed-core', 'jackson-databind'): print('  ' + next((f"{a['name']} {a['version']}" for a in A if a['name'] == name), name + ' 없음'))
print('  log4j-core ' + ('있음' if any(a['name'] == 'log4j-core' for a in A) else '없음'))
P
head_ "알려진 약점"; mkdir -p "$RUN/trivy"; T() { trivy --cache-dir "$RUN/trivy" "$@" -q --scanners vuln --skip-version-check -f json 2>> "$TMP/err"; }
[ -s "$RUN/trivy/db/metadata.json" ] || trivy --cache-dir "$RUN/trivy" image -q --download-db-only
(mkdir "$TMP/b"; cp -r "$LAB08/demo/"{Dockerfile,pom.xml,src} "$TMP/b/"; cd "$TMP/b"; mvn -q -B -ntp clean verify -Dtomcat.version=11.0.29 > "$TMP/mvn" 2>&1) &
T sbom --skip-db-update "$TMP/sbom.json" > "$TMP/1" & T image --skip-db-update --pkg-types os "$img" > "$TMP/2" & wait
fixed=$(put 2 "$TMP/b"); syft -q "registry:$R/ride-api@$fixed" -o spdx-json="$TMP/sbom2.json"; T sbom --skip-db-update "$TMP/sbom2.json" > "$TMP/3"
$PY - "$TMP" "$RUN/trivy/db/metadata.json" <<'P' | table
import json, sys
D, order = sys.argv[1], ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')
def count(n, kind):
    V = [v for r in json.load(open(f'{D}/{n}')).get('Results') or [] if kind(r) for v in r.get('Vulnerabilities') or []]
    return f'{len(V)}개' + (' (' + ', '.join(f'{k} {c}' for k in order if (c := sum(v['Severity'] == k for v in V))) + ')' if V else '')
system, java = (lambda r: r['Class'] == 'os-pkgs'), (lambda r: r['Type'] == 'jar')
print('무엇을 봤나\t운영체제의 꾸러미\t자바 부품')
print('부품 목록(SPDX)만 보고', count(1, system), count(1, java), sep='\t')
print('이미지를 직접 열어서', count(2, system), '-', sep='\t')
print('Tomcat만 11.0.29로 올린 뒤, 부품 목록으로', count(3, system), count(3, java), sep='\t')
w = next(v for r in json.load(open(f'{D}/1'))['Results'] if java(r) for v in r.get('Vulnerabilities') or [])
print(f"\n자바에서 나온 것: {w['VulnerabilityID']} {w['PkgName'].split(':')[-1]} {w['InstalledVersion']} → {w['FixedVersion'].split(',')[0]}")
print('약점 목록의 날짜: ' + json.load(open(sys.argv[2]))['UpdatedAt'][:10])
P
head_ "서명"; (cd "$TMP"; cosign generate-key-pair > /dev/null 2>&1; cosign signing-config create > none.json 2> /dev/null)
#region sign
cosign sign --yes --key "$TMP/cosign.key" --signing-config "$TMP/none.json" \
  --allow-insecure-registry "$R/ride-api@$good" > "$TMP/sign" 2>&1 || tail -3 "$TMP/sign"
#endregion sign
check() { cosign verify --key "$TMP/cosign.pub" --insecure-ignore-tlog=true --allow-insecure-registry "$R/ride-api@$1" > "$TMP/o" 2>&1 && echo "맞음" || echo "막음: $(grep -oE 'no signatures found|no matching signatures|no matching attestations' "$TMP/o" | head -1)"; }
echo '# 누군가 몰래 바꿈' >> "$TMP/a/Dockerfile"; echo 'LABEL changed=yes' >> "$TMP/a/Dockerfile"; bad=$(put 1 "$TMP/a")
{ printf '무엇\tdigest\t서명 확인\n'; printf 'CI가 올린 이미지\t%s\t%s\n' "${good:7:12}" "$(check $good)"; printf '같은 태그로 바꿔치기한 이미지\t%s\t%s\n' "${bad:7:12}" "$(check $bad)"; } | table

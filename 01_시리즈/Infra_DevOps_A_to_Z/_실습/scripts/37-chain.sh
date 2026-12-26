# 37장: 커밋에서 도는 Pod까지 이어진 표식들. 무엇이 무엇을 가리키나
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_registry; ns=chain-$$; new_ns $ns
mkdir "$TMP/r"; cp -r "$LAB08/demo/"{Dockerfile,pom.xml,src} "$TMP/r/"; cd "$TMP/r"; printf 'target/\n' > .gitignore; lgit init -q; lgit add .; lgit commit -qm "지도 API"; C=$(git rev-parse HEAD); undo "docker rmi $REG/ride-api:$C"
mvn -q -B -ntp clean verify > "$TMP/mvn" 2>&1 || { tail -5 "$TMP/mvn"; exit 1; }
#region build
docker buildx build -q --push --provenance=mode=max \
  --label org.opencontainers.image.revision="$C" \
  -t "$REG/ride-api:$C" . > /dev/null
#endregion build
raw() { docker buildx imagetools inspect --raw "$REG/ride-api@$1"; }
index=$(docker buildx imagetools inspect "$REG/ride-api:$C" --format '{{.Manifest.Digest}}')
arch=$(docker version -f '{{.Server.Arch}}')
one=$(raw "$index" | $PY -c "import json,sys; print(next(m['digest'] for m in json.load(sys.stdin)['manifests'] if m['platform']['architecture'] == '$arch'))")
config=$(raw "$one" | $PY -c "import json,sys; print(json.load(sys.stdin)['config']['digest'])")
k run ride --image="if-registry:5000/ride-api@$index" > /dev/null; k wait pod/ride --for=condition=Ready --timeout=90s > /dev/null
jar=$(sha256sum target/ride-api.jar | cut -d' ' -f1); inside=$(k exec ride -- sha256sum /app/ride-api.jar | cut -d' ' -f1)
tests=$($PY -c "import glob,re; T=[open(f).read() for f in glob.glob('target/surefire-reports/TEST-*.xml')]; n=lambda k: sum(int(re.search(r'<testsuite[^>]* '+k+r'=\"(\d+)\"', t, re.S).group(1)) for t in T); print(f\"{n('tests')}개 통과, {n('failures') + n('errors')}개 실패\")")
s() { cut -c1-12 <<< "${1#sha256:}"; }
{ printf '표식\t값\t무엇을 가리키나\n'
  printf '커밋\t%s\t소스\n' "$(s "$C")"
  printf '테스트 보고서\t%s\t이 커밋의 시험 결과\n' "$tests"
  printf 'JAR의 SHA-256\t%s\t빌드한 파일\n' "$(s "$jar")"
  printf '  이미지 안의 JAR\t%s\t%s\n' "$(s "$inside")" "$([ "$jar" = "$inside" ] && echo '위와 같아요' || echo '달라요')"
  printf '이미지 인덱스\t%s\tCPU마다 다른 이미지의 목록\n' "$(s "$index")"
  printf '%s 이미지\t%s\t이 CPU에서 켤 층과 설정\n' "$arch" "$(s "$one")"
  printf '이미지 설정\t%s\t환경 변수, 명령, 라벨(커밋)\n' "$(s "$config")"
  printf '배포에 적은 것\t%s\tPod의 image\n' "$(k get pod ride -o jsonpath='{.spec.containers[0].image}' | cut -d@ -f2 | cut -c8-19)"
  printf '도는 Pod의 imageID\t%s\t노드가 진짜로 받은 것\n' "$(k get pod ride -o jsonpath='{.status.containerStatuses[0].imageID}' | cut -d@ -f2 | cut -c8-19)"; } | table
say; say "거꾸로 찾기: 도는 이미지의 라벨에 적힌 커밋 = $(raw "$one" > /dev/null; docker buildx imagetools inspect "$REG/ride-api@$index" --format "{{json .Image}}" | $PY -c "import json,sys; d=json.load(sys.stdin); print((d.get('linux/$arch') or d)['config']['Labels']['org.opencontainers.image.revision'][:12])")"

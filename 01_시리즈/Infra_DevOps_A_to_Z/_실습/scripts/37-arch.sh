# 37장: 태그 하나에 CPU마다 다른 이미지. 목록의 digest와 저마다의 digest
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_registry; mkdir "$TMP/a"; jar > /dev/null; cp -r "$LAB08/demo/Dockerfile" "$TMP/a/"; mkdir "$TMP/a/target"; cp "$LAB08/demo/target/ride-api.jar" "$TMP/a/target/"; undo "docker rmi $REG/ride-api:two-$$"
#region arch
docker buildx build -q --push --platform linux/amd64,linux/arm64 \
  --provenance=mode=max -t "$REG/ride-api:two-$$" "$TMP/a" > /dev/null
#endregion arch
I=$REG/ride-api:two-$$; top=$(docker buildx imagetools inspect "$I" --format '{{.Manifest.Digest}}'); say "태그가 가리키는 목록(인덱스): ${top:7:12}"; say
docker buildx imagetools inspect --raw "$I" | $PY -c "
import json, sys
print('CPU\tdigest\t무엇')
for m in json.load(sys.stdin)['manifests']:
    a, p = m.get('annotations', {}), m['platform']; proof = a.get('vnd.docker.reference.type')
    print(p['architecture'] if not proof else '-', m['digest'][7:19], '켤 수 있는 이미지' if not proof else '어떻게 만들었는지 적은 기록 (→ ' + a['vnd.docker.reference.digest'][7:19] + ')', sep='\t')" | table

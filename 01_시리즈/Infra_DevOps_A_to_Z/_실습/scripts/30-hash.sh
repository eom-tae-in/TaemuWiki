# 30장: 이름이 고정된 ConfigMap과 내용으로 이름이 바뀌는 ConfigMap. 고치면 Pod가 바뀌나, 되돌려지나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=hash-$$; new_ns $ns; k run client --image=busybox:1.37 -- sleep 3600 > /dev/null
cp -r "$LAB08/deploy" "$TMP/deploy"; here=$TMP/deploy/overlays/lab; sed -i "s/infra08-lab/$ns/" "$here/kustomization.yaml"
put() { kubectl kustomize "$here" | k apply -f - > "$TMP/said"; k rollout status deploy/ride-api --timeout=120s > /dev/null; }
call() { local a; a=$(k exec client -- wget -qO- -T 3 http://ride-api/api/bikes/B17 2>/dev/null) && echo "200 ${a%% *}" || echo "503 r2"; }
rev() { k get deploy ride-api -o jsonpath='{.metadata.annotations.deployment\.kubernetes\.io/revision}'; }
maps() { k get cm --no-headers | grep -c ride-options; }
try() { rm -f "$TMP/rows"; k delete deploy,svc --all > /dev/null; k delete cm -l '!x' > /dev/null 2>&1; sed -i 's/MAP_ENABLED=.*/MAP_ENABLED=true/; s/RELEASE_ID=.*/RELEASE_ID=r1/' "$here/kustomization.yaml"; put; sleep 2
  a="$(rev)번째, $(call)"; sed -i 's/MAP_ENABLED=.*/MAP_ENABLED=false/; s/RELEASE_ID=.*/RELEASE_ID=r2/' "$here/kustomization.yaml"; put; sleep 7; b="$(rev)번째, $(call)"; m=$(maps)
  if [ "$(rev)" != 1 ]; then k rollout undo deploy/ride-api > /dev/null; k rollout status deploy/ride-api --timeout=120s > /dev/null; sleep 7; c="$(rev)번째, $(call)"; else c="되돌릴 버전이 없음"; fi
  printf '%s\t%s\t%s\t%s\t%s개\n' "$1" "$a" "$b" "$c" "$m"; }
{ printf 'ConfigMap의 이름\t처음\t지도를 끄고 apply\trollout undo\t남은 ConfigMap\n'
  try "내용으로 만든 접미사"
  printf 'generatorOptions:\n  disableNameSuffixHash: true\n' >> "$here/kustomization.yaml"; try "고정된 이름"; } | table

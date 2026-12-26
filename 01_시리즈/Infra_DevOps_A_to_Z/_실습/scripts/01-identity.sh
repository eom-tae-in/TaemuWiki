# 01장: 컨테이너 재시작, Pod 교체, 노드 교체에서 무엇이 남고 무엇이 바뀌나
. "$(dirname "$0")/../common.sh"; use_cluster "${CLUSTER:-lab}"; "$LAB/cluster" load busybox:1.37; new_ns id
k apply -f "$LAB/k8s/ch01/two-in-one.yaml" > /dev/null; k rollout status deploy/ride --timeout=90s > /dev/null || exit 1
pod() { k get pod -l app=ride --field-selector=status.phase=Running --sort-by=.metadata.creationTimestamp -o jsonpath='{.items[-1:].metadata.name}'; }
at()  { k get pod "$1" -o jsonpath="$2"; }
snap() { local q; q=$(pod)
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$1" "${q##*-}" "$(at "$q" '{.metadata.uid}' | cut -c1-8)" "$(at "$q" '{.status.podIP}')" \
    "$(at "$q" '{.status.containerStatuses[?(@.name=="app")].containerID}' | sed 's#containerd://##' | cut -c1-8)" "$(at "$q" '{.status.containerStatuses[?(@.name=="app")].restartCount}')" \
    "$(at "$q" '{.spec.nodeName}' | sed "s/if-$CLUSTER-//")" "$(k exec "$q" -c app -- sh -c 'cat /tmp/note 2>/dev/null || echo 사라짐')" "$(k exec "$q" -c app -- sh -c 'cat /shared/note 2>/dev/null || echo 사라짐')" >> "$TMP/rows"; }
note() { k exec "$(pod)" -c app -- sh -c 'echo 남음 > /tmp/note; echo 남음 > /shared/note'; }
say "[포개진 네 겹. 노드 이름은 if-$CLUSTER- 뒤만 적었어요]"
P=$(pod); until_ok 100 'k exec "$P" -c helper -- wget -qO- http://127.0.0.1:8080/readyz'; N=$(at "$P" '{.spec.nodeName}')
say "노드    $N (이 실습에서는 도커 컨테이너가 노드 노릇을 해요)"
say "Pod     $P, IP $(at "$P" '{.status.podIP}'), 컨테이너 $(at "$P" '{.spec.containers[*].name}')"
say "보조 컨테이너에서 localhost로 앱을 부르면: $(k exec "$P" -c helper -- wget -qO- http://127.0.0.1:8080/api/bikes/B17)"
say "앱 컨테이너 안에서 본 앱의 PID:  $(k exec "$P" -c app -- sh -c 'for d in /proc/[0-9]*; do tr "\0" " " < $d/cmdline 2>/dev/null | grep -q "^java" && basename $d; done; true')"
say "노드에서 본 같은 앱의 PID:       $(docker exec "$N" sh -c 'for d in /proc/[0-9]*; do tr "\0" " " < $d/cmdline 2>/dev/null | grep -q "^java .*ride-api" && basename $d; done' | tail -1)"
say; say "[하나씩 망가뜨리며 견주기. Pod 이름은 끝 다섯 글자만]"; printf '한 일\tPod\tUID\tIP\t컨테이너\t재시작\t노드\t/tmp 파일\t볼륨 파일\n' > "$TMP/rows"
note; snap "처음"
{ k exec "$(pod)" -c app -- sh -c 'kill 1'; } > /dev/null 2>&1; sleep 2; until_ok 100 '[ "$(at "$(pod)" "{.status.containerStatuses[?(@.name==\"app\")].restartCount}")" = 1 ] && [ "$(at "$(pod)" "{.status.containerStatuses[?(@.name==\"app\")].ready}")" = true ]'; snap "컨테이너가 재시작"
note; k delete pod "$(pod)" > /dev/null; until_ok 100 'k rollout status deploy/ride --timeout=30s'; snap "Pod를 지움"
note; OLD=$(at "$(pod)" '{.spec.nodeName}'); undo "docker start $OLD"; docker stop -t 1 "$OLD" > /dev/null; T0=$(date +%s)
until_ok 400 'NEW=$(k get pod -l app=ride -o jsonpath="{range .items[*]}{.metadata.name} {.spec.nodeName}{\"\\n\"}{end}" | grep -vw "$OLD" | cut -d" " -f1); [ -n "$NEW" ] && k wait pod/$NEW --for=condition=Ready --timeout=1s'; pod() { echo "$NEW"; }
snap "노드가 꺼짐"; table < "$TMP/rows"; say "  노드를 끄고 새 Pod가 준비될 때까지 $(( $(date +%s) - T0 ))초"

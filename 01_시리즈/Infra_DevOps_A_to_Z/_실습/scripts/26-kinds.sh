# 26장: 같은 컨테이너를 네 종류로 돌리면 이름, 자리, 순서, 끝이 어떻게 다를까
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=kind-$$; new_ns $ns
make() { cat <<EOF
apiVersion: apps/v1
kind: $1
metadata: { name: $2 }
spec:
  $3
  selector: { matchLabels: { app: $2 } }
  template:
    metadata: { labels: { app: $2 } }
    spec: { terminationGracePeriodSeconds: 1, containers: [ { name: a, image: "busybox:1.37", command: [sleep, "900"] } ] }
EOF
}
{ make Deployment web "replicas: 3"; echo ---; make StatefulSet db "{ replicas: 3, serviceName: db }" | sed 's/^  { replicas: 3, serviceName: db }/  replicas: 3\n  serviceName: db/'; echo ---; make DaemonSet agent "minReadySeconds: 0"; } | k apply -f - > /dev/null
k create deploy ends --image=busybox:1.37 -- date > /dev/null; ends=$(date +%s)
k create job once --image=busybox:1.37 -- sh -c 'exit 0' > /dev/null
for x in deploy/web sts/db ds/agent; do k rollout status $x --timeout=60s > /dev/null; done; k wait job/once --for=condition=Complete --timeout=60s > /dev/null
names() { k get pod -l "$1" --sort-by=.metadata.creationTimestamp -o jsonpath='{range .items[*]}{.metadata.name}{" "}{end}' | awk '{ print $1 (NF > 1 ? ", " $2 : "") (NF > 2 ? ", …" : "") }'; }
order() { k get pod -l "$1" -o jsonpath='{range .items[*]}{.status.startTime}{"\n"}{end}' | sort -u | wc -l; }
nodes() { k get pod -l "$1" -o jsonpath='{range .items[*]}{.spec.nodeName}{"\n"}{end}' | sort | uniq -c | awk '{print $1}' | paste -sd'+'; }
again() { local p; p=$(k get pod -l "$1" -o jsonpath='{.items[1].metadata.name}'); k delete pod $p > /dev/null; sleep 4; k get pod $p > /dev/null 2>&1 && echo "같은 이름 $p" || echo "다른 이름"; }
{ printf '종류\tPod의 이름\t노드마다\t하나를 지우면\n'
  for x in Deployment:web StatefulSet:db DaemonSet:agent; do l=app=${x#*:}; printf '%s\t%s\t%s\t%s\n' "${x%:*}" "$(names $l)" "$(nodes $l)" "$(again $l)"; done
  printf 'Job\t%s\t%s\t%s\n' "$(names job-name=once)" "$(nodes job-name=once)" "끝났으니 $(p=$(k get pod -l job-name=once -o name); k delete $p > /dev/null; sleep 3; k get pod -l job-name=once --no-headers 2> /dev/null | wc -l)개"; } | table
sleep $(( 45 - $(date +%s) + ends > 0 ? 45 - $(date +%s) + ends : 0 ))
head_ "날짜만 찍고 끝나는 일을 Deployment로 돌리면"
k get pod -l app=ends -o json | $PY -c "
import json, sys; s = json.load(sys.stdin)['items'][0]['status']['containerStatuses'][0]; t = s.get('lastState', {}).get('terminated') or s['state'].get('terminated')
print('상태', next(iter(s['state'].values())).get('reason', 'Running') + ', 다시 켜짐', str(s['restartCount']) + '번, 종료 코드', t['exitCode'], '(' + t['reason'] + ')')"

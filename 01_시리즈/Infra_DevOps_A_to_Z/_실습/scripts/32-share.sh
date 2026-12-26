# 32장: 한 노드의 CPU를 둘이 다툴 때. 요청은 나누는 비율, 한도는 천장
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=share-$$; new_ns $ns; node=if-$CLUSTER-worker
pod() { cat <<EOF
apiVersion: v1
kind: Pod
metadata: { name: $1 }
spec:
  nodeName: $node
  terminationGracePeriodSeconds: 0
  containers: [ { name: app, image: busybox:1.37, command: [ sh, -c, "for i in 1 2 3 4 5 6; do (while :; do :; done) & done; wait" ], resources: $2 } ]
---
EOF
}
used() { docker exec $node sh -c "cat \$(find /sys/fs/cgroup -path '*$(k get pod $1 -o jsonpath='{.metadata.uid}' | tr - _)*' -name '$2' | awk '{print length, \$0}' | sort -n | head -1 | cut -d' ' -f2)" 2>/dev/null; }
usec() { local v; v=$(used $1 cpuacct.usage); [ -n "$v" ] && echo $((v / 1000)) || used $1 cpu.stat | awk '/usage_usec/{print $2}'; }      # cgroup v1이면 앞의 것, v2면 뒤의 것
round() { local a b; k wait pod/a pod/b --for=condition=Ready > /dev/null; sleep 3; a=$(usec a); b=$(usec b); sleep 10; a=$(( $(usec a) - a )); b=$(( $(usec b) - b ))
  printf '%s\t%s\t%s\t%s\n' "$1" "$(awk "BEGIN{printf \"%.2f개\", $a / 1e7}")" "$(awk "BEGIN{printf \"%.2f개\", $b / 1e7}")" "$(awk "BEGIN{printf \"1 : %.1f\", $b / $a}")"; k delete pod a b --grace-period=0 --force > /dev/null 2>&1; }
{ printf '적은 것\tA가 쓴 CPU\tB가 쓴 CPU\tA : B\n'
#region share
  { pod a '{ requests: { cpu: 100m } }'; pod b '{ requests: { cpu: 400m } }'; } | k apply -f - > /dev/null
  round "요청만: A 100m, B 400m"
  { pod a '{ requests: { cpu: 100m } }'; pod b '{ requests: { cpu: 400m }, limits: { cpu: 500m } }'; } | k apply -f - > /dev/null
  round "B에 한도 500m을 더함"
#endregion share
} | table

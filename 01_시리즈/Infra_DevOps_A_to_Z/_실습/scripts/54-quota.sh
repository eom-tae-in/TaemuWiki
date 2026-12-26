# 54장: 옆 서비스가 Pod를 60개로 늘리면 우리 Pod 하나가 뜰 자리가 남나. 할당량이 없을 때와 있을 때
. "$(dirname "$0")/../common.sh"; use_cluster lab; "$LAB/cluster" load busybox:1.37; ns=ride-$$; new_ns $ns; ai=ai-$$; new_ns $ai
cat > "$TMP/quota.yaml" <<'EOF'
#region quota
apiVersion: v1
kind: ResourceQuota
metadata: { name: share }              # 이 네임스페이스가 모두 합쳐 쓸 수 있는 양
spec: { hard: { requests.cpu: "2", requests.memory: 1Gi, pods: "10" } }
---
apiVersion: v1
kind: LimitRange
metadata: { name: usual }              # 안 적은 컨테이너에 채워 줄 값
spec: { limits: [ { type: Container, defaultRequest: { cpu: 100m, memory: 64Mi }, default: { memory: 128Mi } } ] }
#endregion quota
EOF
dep() { printf 'apiVersion: apps/v1\nkind: Deployment\nmetadata: { name: %s, namespace: %s }\nspec: { replicas: %s, selector: { matchLabels: { a: x } }, template: { metadata: { labels: { a: x } }, spec: { terminationGracePeriodSeconds: 0, containers: [ { name: c, image: "busybox:1.37", command: [ sleep, "3600" ], resources: { requests: { cpu: %s } } } ] } } }\n' "$@"; }
count() { k -n $1 get pods --no-headers 2>/dev/null | awk -v s="$2" '$3 == s' | wc -l; }
round() { dep burst $ai 60 250m | k apply -f - > /dev/null; sleep 12; dep ride $ns 1 250m | k apply -f - > /dev/null; sleep 5
  printf '%s\t%s개\t%s개\t%s\n' "$1" "$(k -n $ai get pods --no-headers 2>/dev/null | wc -l)" "$(count $ai Running)" "$([ "$(count $ns Running)" = 1 ] && echo '떴어요' || echo "못 떴어요: $(k -n $ns get events --field-selector reason=FailedScheduling -o jsonpath='{.items[0].message}' | grep -oE 'Insufficient cpu' | head -1)")"
  k -n $ai delete deploy burst > /dev/null; k -n $ns delete deploy ride > /dev/null; until_ok 200 "[ \$(kubectl get pods -n $ai --no-headers 2>/dev/null | wc -l) = 0 ]"; }
{ printf '옆 네임스페이스\t만들어진 Pod\t도는 Pod\t우리 Pod 하나\n'; round "할당량 없음"; k -n $ai apply -f "$TMP/quota.yaml" > /dev/null; round "할당량 있음"; } | table
dep burst $ai 60 250m | k apply -f - > /dev/null; sleep 3; head_ "더 못 만든 까닭"; k -n $ai get events --field-selector reason=FailedCreate -o jsonpath='{.items[0].message}' | grep -oE 'exceeded quota: share, requested: [^,]*, used: [^,]*, limited: .*' | head -1 | sed 's/share, /share\n  /; s/^/  /'
k -n $ai delete deploy burst > /dev/null; until_ok 200 "[ \$(kubectl get pods -n $ai --no-headers 2>/dev/null | wc -l) = 0 ]"; k -n $ai run plain --image=busybox:1.37 -- sleep 60 > /dev/null 2>&1; head_ "아무것도 안 적은 Pod에 채워진 값"; k -n $ai get pod plain -o jsonpath='{.spec.containers[0].resources}' 2>/dev/null | sed 's/^/  /'; echo

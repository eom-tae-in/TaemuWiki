# 42장: 잘못마다 Sync와 Health, 이용자의 답이 따로 움직여요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=signal-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$; B=$CFG/deploy/base
sed -i 's/progressDeadlineSeconds: 240/progressDeadlineSeconds: 30/' "$B/workload.yaml"; push "기다리는 시간을 30초로"
app $A deploy/overlays/lab '{ automated: { prune: true, selfHeal: true } }'; settled $A 400
say_() { get $A '{range .status.conditions[*]}{.message}{"\n"}{end}{.status.operationState.message}' | grep -oE 'accumulating resources|unable to decode|expected (integer|replicas)[^,"]{0,30}|ValidationError|invalid type for [^ ,]*|got "string", expected "integer"|successfully synced' | head -1; }
try() { push "$1"; refresh $A; local r=$REV; until_ok "${3:-100}" "$2"; sleep 2; printf '%s\t%s\t%s\t%s\n' "$1" "$(st $A)" "$(ask $MAP)" "$4"; back; refresh $A; at_rev $A $REV; settled $A 300; }
is() { echo "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.$1}')\" = $2 ]"; }
{ printf '넣은 잘못\t같은가 / 건강한가\t이용자\t어디서 알 수 있나\n'
  sed -i 's/ride-api:build-001/ride-api:no-such/' "$B/workload.yaml"; try "없는 이미지" "$(is health.status Degraded)" 300 "Health. 옛 Pod가 버텨요"
  sed -i 's/^    app.kubernetes.io\/name: ride-api/    app.kubernetes.io\/name: other/' "$B/service.yaml"; try "Service의 라벨이 틀림" 'sleep 6; [ -z "$(kubectl get endpointslice -l kubernetes.io/service-name=ride-api -o jsonpath="{.items[*].endpoints[*].addresses}")" ]' 30 "이용자만 알아요"
  sed -i 's/service.yaml/servise.yaml/' "$B/kustomization.yaml"; try "파일 이름이 틀림" "$(is sync.status Unknown)" 100 "Sync. 완성본을 못 만들어요"
  sed -i 's/replicas: 2/replicas: "two"/' "$B/workload.yaml"; try "개수에 글자" "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.sync.status}')\" != Synced ]" 100 "Sync. API 서버가 거절해요"; } | table

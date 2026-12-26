# 43장: 차례가 있는 배포. 이행(PreSync) → 설정 → 앱 → 확인(PostSync). 이행이 실패하면 앱은 안 바뀌어요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=hook-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
undo 'for j in $(kubectl get job -o name); do kubectl patch $j --type merge -p "{\"metadata\":{\"finalizers\":null}}"; done'      # Argo CD가 붙인 꼬리표를 떼야 이름공간이 지워져요
cat > "$CFG/deploy/base/jobs.yaml" <<'EOF'
#region hook
apiVersion: batch/v1
kind: Job
metadata:
  name: migrate
  annotations:
    argocd.argoproj.io/hook: PreSync                    # 앱을 바꾸기 전에
    argocd.argoproj.io/hook-delete-policy: BeforeHookCreation
spec:
  backoffLimit: 0
  template:
    spec: { restartPolicy: Never, containers: [ { name: sql, image: busybox:1.37, command: [ sh, -c, "sleep 2; exit 0" ] } ] }
#endregion hook
---
apiVersion: batch/v1
kind: Job
metadata: { name: smoke, annotations: { argocd.argoproj.io/hook: PostSync, argocd.argoproj.io/hook-delete-policy: BeforeHookCreation } }
spec:
  backoffLimit: 0
  template:
    spec: { restartPolicy: Never, containers: [ { name: ask, image: busybox:1.37, command: [ sh, -c, "wget -qO- http://ride-api/api/bikes/B17" ] } ] }
EOF
echo '  - jobs.yaml' >> "$CFG/deploy/base/kustomization.yaml"; push "이행과 확인을 더함"
app $A deploy/overlays/lab '{ automated: { prune: true }, retry: { limit: 1, backoff: { duration: 3s } } }'; until_ok 400 "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.operationState.phase}')\" = Succeeded ]"
at() { date -d "$1" +%s; }; t0=$(at "$(get $A '{.status.operationState.startedAt}')")
{ printf '동기화를 시작한 뒤\t일어난 일\n'
  for r in "job migrate .metadata.creationTimestamp 이행(PreSync)을 켬" "job migrate .status.completionTime 이행이 끝남" "deploy ride-api .metadata.creationTimestamp 앱을 만듦" "job smoke .metadata.creationTimestamp 앱이 건강해져서 확인(PostSync)을 켬" "job smoke .status.completionTime 확인이 끝남"; do read -r kind name path text <<< "$r"; printf '%s초\t%s\n' $(( $(at "$(k get $kind $name -o jsonpath="{$path}")") - t0 )) "$text"; done; } | table
head_ "이행이 실패하는 r2를 올리면"
sed -i 's/exit 0/exit 1/' "$CFG/deploy/base/jobs.yaml"; setting r2 true; push "r2: 틀린 이행"; refresh $A; until_ok 300 "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.operationState.phase}')\" = Failed ]"; sleep 2
say "이행을 다시 해 본 횟수 $(get $A '{.status.operationState.retryCount}')번 (안 적으면 5번), 동기화 $(get $A '{.status.operationState.phase}')"
say "Argo CD $(st $A), 이용자 $(ask $MAP)"

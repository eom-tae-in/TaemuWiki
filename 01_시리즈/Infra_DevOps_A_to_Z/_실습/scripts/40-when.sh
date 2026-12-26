# 40장: 설정 저장소에 올린 때부터 이용자가 새 버전을 받을 때까지. 물어보기를 기다릴 때와 웹훅으로 알려 줄 때 (H05)
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=when-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
app $A deploy/overlays/lab '{ automated: { prune: true, selfHeal: true } }'; settled $A 400
now() { date +%s.%N; }
follow() { local seen=0 done=0 ready=0 user=0 t; for _ in $(seq 900); do t=$($PY -c "print(f'{$(now)-$T0:.0f}')")
  [ $seen = 0 ] && [ "$(get $A '{.status.sync.revision}')" = $REV ] && seen=$t
  [ $done = 0 ] && [ "$(get $A '{.status.operationState.phase}{.status.operationState.syncResult.revision}')" = Succeeded$REV ] && done=$t
  [ $done != 0 ] && [ $user = 0 ] && [[ "$(ask $MAP)" == "200 $1 "* ]] && user=$t
  [ $done != 0 ] && [ $ready = 0 ] && k rollout status deploy/ride-api --timeout=1s > /dev/null 2>&1 && ready=$t && break
  sleep 0.3; done; echo "$seen $done $user $ready"; }
#region hook
hook() {      # GitHub이 보내는 것과 같은 모양의 알림을 Argo CD에 보내요
  curl -sk --noproxy '*' "https://127.0.0.1:$PORT/api/webhook" \
    -H 'X-GitHub-Event: push' -H 'Content-Type: application/json' -d @- <<EOF
{ "ref": "refs/heads/main", "after": "$REV",
  "repository": { "html_url": "http://if-git/$NAME", "default_branch": "main" },
  "commits": [ { "modified": [ "deploy/overlays/lab/kustomization.yaml" ] } ] }
EOF
}
#endregion hook
PORT=$(free_port); k -n argocd port-forward svc/argocd-server $PORT:443 > /dev/null 2>&1 & undo "kill $!"; until_ok 60 "curl -sk --noproxy '*' https://127.0.0.1:$PORT/healthz"
setting r2 true; push "r2"; T0=$(now); poll=($(follow r2)); sleep 5
setting r3 true; push "r3"; T0=$(now); hook > /dev/null; web=($(follow r3))
{ printf '올린 뒤 일어난 일\t물어볼 때까지 기다림\t웹훅으로 알림\n'; i=0
  for w in "Argo CD가 새 커밋을 앎" "클러스터에 적음" "이용자가 새 버전을 처음 받음" "새 Pod로 모두 바뀜"; do printf '%s\t%s초\t%s초\n' "$w" "${poll[$i]}" "${web[$i]}"; i=$((i + 1)); done; } | table

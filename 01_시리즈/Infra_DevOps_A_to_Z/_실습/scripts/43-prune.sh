# 43장: git에서 사라진 것은 언제 지워지나. 이름에 해시가 붙는 ConfigMap으로 봐요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=prune-$$; new_ns $ns; use_argo
cms() { k get cm --no-headers | grep -c '^ride-options'; }
deployed() { refresh $A; until_ok 300 "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.operationState.phase}{.status.operationState.syncResult.revision}')\" = Succeeded$REV ]"; until_ok 300 "kubectl rollout status deploy/ride-api --timeout=1s"; sleep 3; }
one() { repo cfg$1-$$; A=ride$1-$$; app $A deploy/overlays/lab "{ automated: { prune: $2 }, syncOptions: [ $3 ] }"; settled $A 400; setting r2 true; push r2; deployed; setting r3 true; push r3; deployed; }
undo_() { k rollout undo deploy/ride-api > /dev/null; sleep 6; k get pod -l app.kubernetes.io/name=ride-api -o jsonpath='{range .items[*]}{.status.containerStatuses[0].state.waiting.reason}{"\n"}{end}' | grep . | head -1 | grep . || echo "켜지는 중이거나 켜짐"; }
clean() { k -n argocd delete application $A > /dev/null; k delete deploy,svc,rs,pod --all > /dev/null; k get cm -o name | grep ride-options | xargs -r kubectl delete > /dev/null; }
{ printf 'prune\t설정을 두 번 바꾼 뒤 남은 ConfigMap\tArgo CD\tkubectl rollout undo를 하면\n'
  one 1 false ""; printf '끔\t%s개\t%s\t%s\n' "$(cms)" "$(st $A)" "$(undo_)"; clean
  one 2 true "PruneLast=true"; printf '켬\t%s개\t%s\t%s\n' "$(cms)" "$(st $A)" "$(undo_)"; clean; } | table

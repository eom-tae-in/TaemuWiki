# 40장: 배포하는 쪽이 멈추면 이용자도 멈추나. git 서버, 컨트롤러를 하나씩 꺼 봐요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=down-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
app $A deploy/overlays/lab '{ automated: { prune: true, selfHeal: true } }'; settled $A 400
{ printf '멈춘 것\t이용자\tArgo CD가 보여 주는 것\t새 커밋을 올리면\n'
  printf '없음\t%s\t%s\t반영돼요\n' "$(ask $MAP)" "$(st $A)"
  docker stop -t 1 if-git > /dev/null; undo "docker start if-git"; refresh $A; until_ok 200 "[ \"\$(kubectl -n argocd get application $A -o jsonpath='{.status.sync.status}')\" = Unknown ]"
  printf 'git 서버\t%s\t%s\t올릴 곳이 없어요\n' "$(ask $MAP)" "$(st $A)"
  docker start if-git > /dev/null; git_at; lgit -C "$CFG" remote set-url origin "$GIT/$NAME.git"; refresh $A; settled $A
  k -n argocd scale statefulset argocd-application-controller --replicas=0 > /dev/null; until_ok 200 "! kubectl -n argocd get pod argocd-application-controller-0"
  setting r2 true; push r2; refresh $A; sleep 15
  printf '컨트롤러\t%s\t%s (옛 답)\t15초 뒤에도 그대로\n' "$(ask $MAP)" "$(st $A)"
  k -n argocd scale statefulset argocd-application-controller --replicas=1 > /dev/null; t=$(date +%s); at_rev $A $REV 600; settled $A 400
  printf '다시 켬\t%s\t%s\t%s\n' "$(ask $MAP)" "$(st $A)" "밀린 것을 $(( $(date +%s) - t ))초 만에 따라잡아요"; } | table

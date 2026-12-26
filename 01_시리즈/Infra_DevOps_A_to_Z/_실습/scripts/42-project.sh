# 42장: AppProject가 막는 것. Application의 형식이 맞는 것과 허락되는 것은 달라요 (H01)
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=proj-$$; new_ns $ns; use_argo; repo other-$$; repo cfg-$$; P=team-$$; undo "kubectl -n argocd delete appproject $P"
k apply -f - > /dev/null <<EOF
#region project
apiVersion: argoproj.io/v1alpha1
kind: AppProject
metadata: { name: $P, namespace: argocd }
spec:
  sourceRepos: [ "http://if-git/$NAME.git" ]     # 이 저장소에서만 읽고
  destinations:                                  # 이 이름공간에만 적어요
    - { server: https://kubernetes.default.svc, namespace: $ns }
  clusterResourceWhitelist: []                   # 이름공간 밖의 자원은 못 만들어요
#endregion project
EOF
said() { until_ok 60 "[ -n \"\$(kubectl -n argocd get application $1 -o jsonpath='{.status.conditions[*].message}{.status.operationState.message}')\" ]"; sleep 3; get $1 '{.status.conditions[*].message} {.status.operationState.message} {.status.operationState.syncResult.resources[*].message}' | grep -oE 'not permitted in project|does not match any of the allowed destinations|resource :?[A-Za-z.:/]+ is not permitted|which does not exist|successfully synced|do not match any of the allowed destinations' | head -1; }
head_ "지시서의 application.yaml을 그대로"
say "형식 검사 (server dry-run): $(k apply --dry-run=server -f "$LAB08/application.yaml" 2>&1 | grep -oE '(created|configured) \(server dry run\)')"
sed "s/name: ride-api-lab/name: spec-$$/" "$LAB08/application.yaml" | k apply -f - > /dev/null; undo "kubectl -n argocd delete application spec-$$ --wait=false"; say "진짜로 올리면: $(said spec-$$)"
head_ "프로젝트가 허락한 것과 막은 것"
{ printf 'Application이 하려는 일\tArgo CD의 답\n'; auto='{ automated: { prune: true } }'
  app ok-$$ deploy/overlays/lab "$auto" $P; printf '허락한 저장소, 허락한 이름공간\t%s\n' "$(said ok-$$)"
  n=$NAME; NAME=other-$$; app repo-$$ deploy/overlays/lab "$auto" $P; NAME=$n; printf '다른 저장소에서 읽기\t%s\n' "$(said repo-$$)"
  real=$ns; ns=kube-system; app place-$$ deploy/overlays/lab "$auto" $P; ns=$real; printf 'kube-system에 적기\t%s\n' "$(said place-$$)"
  printf 'apiVersion: rbac.authorization.k8s.io/v1\nkind: ClusterRole\nmetadata: { name: all-%s }\nrules: [ { apiGroups: ["*"], resources: ["*"], verbs: ["*"] } ]\n' $$ > "$CFG/deploy/base/role.yaml"; echo '  - role.yaml' >> "$CFG/deploy/base/kustomization.yaml"; push "모든 권한"; refresh ok-$$; at_rev ok-$$ $REV; sleep 5
  printf '모든 권한을 가진 역할 만들기\t%s\n' "$(said ok-$$)"; } | table

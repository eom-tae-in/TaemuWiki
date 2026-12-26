# 52장: 사람, CI, Argo CD, 앱, 노드가 저마다 무엇을 할 수 있나. 진짜 API 서버에게 물어요
. "$(dirname "$0")/../common.sh"; use_cluster lab; new_ns other-$$; ns=ride-$$; new_ns $ns; image ride > /dev/null
k apply -f "$LAB/k8s/who.yaml" > /dev/null; k create secret generic db --from-literal=password=lab-only > /dev/null; k create deployment ride --image=lab/ride-api:build-001 > /dev/null
SA=system:serviceaccount:$ns
who() { case $1 in 개발자) echo "--as=kim --as-group=moduta:dev";; 당직) echo "--as=lee --as-group=moduta:oncall";; CI) echo "--as=ci-runner";; "Argo CD") echo "--as=$SA:deployer";; 앱) echo "--as=$SA:ride-api";; esac; }
can() { k auth can-i $(who "$1") "${@:2}" > /dev/null 2>&1 && printf '네' || printf '아니요'; }
{ printf '누가\tPod 보기\t로그\tSecret 읽기\tPod 안에서 명령\t배포 고치기\tPod 지우기\t옆 네임스페이스\t역할 주기\n'
  for w in 개발자 당직 CI "Argo CD" 앱; do printf '%s' "$w"; for q in "get pods" "get pods --subresource=log" "get secrets" "create pods --subresource=exec" "patch deployments" "delete pods" "get pods -n other-$$" "create rolebindings"; do printf '\t%s' "$(can "$w" $q)"; done; echo; done; } | table
head_ "당직이 진짜로 해 보면"
try() { printf '%s\t%s\n' "$1" "$(k $(who 당직) "${@:2}" 2>&1 | tail -1 | grep -oE 'scaled|forbidden|attempting to grant RBAC permissions|created' | head -1)"; }
cat > "$TMP/more.yaml" <<EOF
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata: { name: more }
rules: [ { apiGroups: [ "" ], resources: [ secrets ], verbs: [ get ] } ]
EOF
{ try "배포의 개수를 2로" scale deploy/ride --replicas=2; try "비밀번호 읽기" get secret db; try "비밀을 읽는 역할 만들기" apply -f "$TMP/more.yaml"
  k create role maker --verb=create,get,patch --resource=roles.rbac.authorization.k8s.io > /dev/null; k create rolebinding maker --role=maker --group=moduta:oncall > /dev/null
  printf '%s\t%s\n' "역할 만들 권한을 받은 뒤 다시" "$(k $(who 당직) create -f "$TMP/more.yaml" 2>&1 | grep -oE 'attempting to grant RBAC permissions|created' | head -1)"; } | table
head_ "노드는 자기에게 온 Pod의 Secret만 읽어요"
node() { k auth can-i get secret/db --as="system:node:if-lab-$1" --as-group=system:nodes 2>/dev/null | head -1 | sed 's/^yes.*/네/; s/^no.*/아니요/'; }
{ printf '때\tworker\tworker2\n'; printf 'Pod가 없을 때\t%s\t%s\n' "$(node worker)" "$(node worker2)"
  k run user --image=lab/ride-api:build-001 --overrides='{"spec":{"nodeName":"if-lab-worker","volumes":[{"name":"s","secret":{"secretName":"db"}}]}}' > /dev/null; until_ok 100 "[ \"\$(kubectl auth can-i get secret/db --as=system:node:if-lab-worker --as-group=system:nodes 2>/dev/null)\" = yes ]"
  printf '그 Secret을 쓰는 Pod가 worker에\t%s\t%s\n' "$(node worker)" "$(node worker2)"; } | table

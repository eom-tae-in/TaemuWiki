# 30장: Secret의 값은 얼마나 숨겨지나. 볼 수 있는 곳을 하나씩 열어 봐요 (비밀번호는 실습용 가짜예요)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=sec-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev; pw=not-a-real-password
k create secret generic db --from-literal=password=$pw > /dev/null
k create serviceaccount dev > /dev/null; k create rolebinding dev --clusterrole=view --serviceaccount=$ns:dev > /dev/null; k create rolebinding edit --clusterrole=edit --serviceaccount=$ns:editor > /dev/null; k create serviceaccount editor > /dev/null
k apply -f - > /dev/null <<'EOF'
{ apiVersion: v1, kind: Pod, metadata: { name: app }, spec: { containers: [ { name: app, image: "busybox:1.37", command: [ sleep, "3600" ], env: [ { name: DB_PASSWORD, valueFrom: { secretKeyRef: { name: db, key: password } } } ] } ] } }
EOF
k wait pod/app --for=condition=Ready > /dev/null
#region peek
head_ "kubectl get secret -o yaml"; k get secret db -o jsonpath='{.data.password}{"\n"}'
head_ "거기에 base64 -d"; k get secret db -o jsonpath='{.data.password}' | base64 -d; echo
#endregion peek
found() { grep -q "$pw" && echo "그대로 보임" || echo "안 보임"; }
can() { [ "$(k auth can-i "$1" "$2" --as=system:serviceaccount:$ns:$3 2>/dev/null)" = yes ] && echo 됨 || echo "안 됨"; }
k create role maker --verb=create,get --resource=pods,pods/log > /dev/null; k create rolebinding maker --role=maker --serviceaccount=$ns:maker > /dev/null
#region leak
leak() {                      # Secret을 붙인 Pod를 만들고, 그 로그를 읽어요
  as="--as=system:serviceaccount:$ns:maker"
  k $as get secret db > /dev/null 2>&1 && return 1      # 직접 읽기는 거절돼요
  k $as create -f - > /dev/null <<'EOF'
apiVersion: v1
kind: Pod
metadata: { name: leak }
spec:
  restartPolicy: Never
  containers:
    - name: leak
      image: busybox:1.37
      command: [ printenv, P ]
      env: [ { name: P, valueFrom: { secretKeyRef: { name: db, key: password } } } ]
EOF
  until_ok 60 "k $as get pod leak -o jsonpath='{.status.phase}' | grep -q Succeeded"
  k $as logs leak | found
}
#endregion leak
{ printf '\n들여다본 곳\t비밀번호\n'
  printf 'kubectl describe secret\t%s\n' "$(k describe secret db | found)"
  printf 'kubectl describe pod\t%s\n' "$(k describe pod app | found)"
  printf '컨테이너 안의 env\t%s\n' "$(k exec app -- env | found)"
  printf 'etcd에 저장된 바이트\t%s\n' "$(k -n kube-system exec etcd-if-$CLUSTER-control-plane -- etcdctl --endpoints=https://127.0.0.1:2379 --cacert=/etc/kubernetes/pki/etcd/ca.crt --cert=/etc/kubernetes/pki/etcd/server.crt --key=/etc/kubernetes/pki/etcd/server.key get /registry/secrets/$ns/db 2>/dev/null | tr -d '\0' | found)"
  printf 'view 권한으로 get secret\t%s\n' "$(can get secrets dev)"
  printf 'edit 권한으로 get secret\t%s\n' "$(can get secrets editor)"
  printf 'get secret은 막고 Pod 만들기만 준 계정\t%s\n' "$(leak)"; } | table

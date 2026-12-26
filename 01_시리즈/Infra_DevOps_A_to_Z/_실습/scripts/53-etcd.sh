# 53장: etcd에 적힐 때 잠가요. 켜기 전에 적은 것은 어떻게 되나, 잠가도 못 막는 것은 무엇인가. 전용 클러스터를 새로 만들고 지워요
. "$(dirname "$0")/../common.sh"; CLUSTER=enc
undo "$LAB/cluster down enc"; "$LAB/cluster" up enc k8s/kind-one.yaml > /dev/null || exit 1; use_cluster enc; N=if-enc-control-plane
etcd() { docker exec $N sh -c "crictl exec \$(crictl ps -q --name etcd | head -1) etcdctl --cacert /etc/kubernetes/pki/etcd/ca.crt --cert /etc/kubernetes/pki/etcd/server.crt --key /etc/kubernetes/pki/etcd/server.key get --print-value-only /registry/secrets/default/$1" 2>/dev/null | tr -c '[:print:]' '.' ; }
seen() { local v; v=$(etcd "$1"); case $v in *lab-only*) echo "그대로 보임";; k8s:enc:*) echo "잠김 (${v:0:17}…)";; *) echo "?";; esac; }
k create secret generic old --from-literal=password=lab-only > /dev/null; say "켜기 전: old $(seen old)"
cat > "$TMP/enc.yaml" <<EOF
#region enc
apiVersion: apiserver.config.k8s.io/v1
kind: EncryptionConfiguration
resources:
  - resources: [ secrets ]
    providers:
      - secretbox:                 # 앞에 적은 것으로 잠가요
          keys: [ { name: key1, secret: $(head -c 32 /dev/urandom | base64) } ]
      - identity: {}               # 아직 안 잠긴 옛것도 읽게
#endregion enc
EOF
docker cp -q "$TMP/enc.yaml" $N:/etc/kubernetes/pki/enc.yaml; docker exec $N chmod 600 /etc/kubernetes/pki/enc.yaml
old=$(docker exec $N crictl ps -q --name kube-apiserver); docker exec $N sed -i 's#^    - kube-apiserver$#    - kube-apiserver\n    - --encryption-provider-config=/etc/kubernetes/pki/enc.yaml#' /etc/kubernetes/manifests/kube-apiserver.yaml
until_ok 300 "[ \"\$(docker exec $N crictl ps -q --name kube-apiserver)\" != \"$old\" ] && kubectl get --raw /readyz"; k create secret generic new --from-literal=password=lab-only > /dev/null
{ printf '때\told (켜기 전에 적음)\tnew (켠 뒤에 적음)\n'; printf '켠 직후\t%s\t%s\n' "$(seen old)" "$(seen new)"
#region rewrite
kubectl get secrets -A -o json | kubectl replace -f - > /dev/null      # 읽어서 그대로 다시 적으면 잠겨요
#endregion rewrite
printf '모두 다시 적은 뒤\t%s\t%s\n' "$(seen old)" "$(seen new)"; } | table
say; say "권한이 있는 사람이 get secret으로 읽으면: $(k get secret old -o jsonpath='{.data.password}' | base64 -d)"
say "열쇠가 있는 곳: 같은 노드의 $(docker exec $N ls /etc/kubernetes/pki/enc.yaml)"

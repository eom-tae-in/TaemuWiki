# 34장: Pending의 까닭 다섯. 똑노드를 더하면 풀리나 (F04)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=why-$$; new_ns $ns
undo "kubectl delete pv zone-c-$ns --wait=false"
k apply -f - > /dev/null <<EOF
apiVersion: v1
kind: PersistentVolume
metadata: { name: zone-c-$ns }
spec:
  capacity: { storage: 1Gi }
  accessModes: [ ReadWriteOnce ]
  storageClassName: manual
  claimRef: { name: data, namespace: $ns }
  hostPath: { path: /tmp/none }
  nodeAffinity: { required: { nodeSelectorTerms: [ { matchExpressions: [ { key: topology.kubernetes.io/zone, operator: In, values: [ zone-c ] } ] } ] } }
---
apiVersion: v1
kind: PersistentVolumeClaim
metadata: { name: data }
spec: { storageClassName: manual, volumeName: zone-c-$ns, accessModes: [ ReadWriteOnce ], resources: { requests: { storage: 1Gi } } }
---
apiVersion: v1
kind: ResourceQuota
metadata: { name: team }
spec: { hard: { requests.memory: 30Gi } }
EOF
pod() { cat <<EOF
apiVersion: v1
kind: Pod
metadata: { name: $1, labels: { app: $1 } }
spec:
$3
  containers: [ { name: app, image: busybox:1.37, command: [ sleep, "600" ], resources: { requests: { cpu: $2, memory: 32Mi } } } ]
---
EOF
}
for i in 1 2 3; do pod full-$i 3 "  tolerations: []"; done > "$TMP/fill.yaml"          # 노드마다 CPU 3개씩 먼저 차지해요
{ cat "$TMP/fill.yaml"
#region why
  pod busy 2000m "  tolerations: []"                              # 자리가 모자라요
  pod huge 64 "  tolerations: []"                                 # 어느 노드보다도 커요
  pod gpu 100m "  nodeSelector: { accelerator: gpu }"             # 그런 노드가 없어요
  pod disk 100m "  volumes: [ { name: d, persistentVolumeClaim: { claimName: data } } ]"   # 디스크는 zone-c에
#endregion why
} | k apply -f - > /dev/null
sleep 8; k run quota --image=busybox:1.37 --overrides='{"spec":{"containers":[{"name":"q","image":"busybox:1.37","resources":{"requests":{"cpu":"100m","memory":"40Gi"}}}]}}' 2>&1 | grep -oE 'exceeded quota' > "$TMP/quota"
msg() { k get pod $1 -o jsonpath='{.status.conditions[?(@.type=="PodScheduled")].message}' | grep -oE "Insufficient cpu|didn't match Pod's node affinity/selector|didn't match PersistentVolume's node affinity" | head -1; }
until_ok 100 "kubectl get pod disk -o jsonpath='{.status.conditions[?(@.type==\"PodScheduled\")].message}' | grep -q PersistentVolume.s.node"
{ printf 'Pod\t상태\t이벤트의 말\t노드를 더하면\n'
  for r in "busy:풀려요" "huge:안 풀려요 (더 큰 기종)" "gpu:안 풀려요 (라벨)" "disk:zone-c면 풀려요"; do p=${r%%:*}; printf '%s\t%s\t%s\t%s\n' $p "$(k get pod $p -o jsonpath='{.status.phase}')" "$(msg $p)" "${r#*:}"; done
  printf 'quota\t%s\t%s\t%s\n' "안 만들어짐" "$(cat "$TMP/quota")" "안 풀려요 (할당량)"; } | table

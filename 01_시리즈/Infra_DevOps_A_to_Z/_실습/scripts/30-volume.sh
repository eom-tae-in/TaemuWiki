# 30장: 파일을 어디에 쓰면 무엇을 견디나. 컨테이너, Pod, PVC를 차례로 없애 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=vol-$$; new_ns $ns; undo "kubectl delete sc keep-$ns"; undo "kubectl delete pv -l lab=$ns"
k get sc -o custom-columns=NAME:.metadata.name,PROVISIONER:.provisioner,RECLAIM:.reclaimPolicy,BINDING:.volumeBindingMode | table 2>/dev/null
k apply -f - > /dev/null <<EOF
{ apiVersion: storage.k8s.io/v1, kind: StorageClass, metadata: { name: keep-$ns }, provisioner: rancher.io/local-path, reclaimPolicy: Retain, volumeBindingMode: WaitForFirstConsumer }
EOF
cat > "$TMP/pod.yaml" <<'EOF'
#region disk
apiVersion: v1
kind: PersistentVolumeClaim
metadata: { name: disk }
spec:
  storageClassName: standard            # 어떤 디스크를 만들어 달라고 할지
  accessModes: [ ReadWriteOnce ]        # 노드 하나에서만 붙여요
  resources: { requests: { storage: 100Mi } }
---
apiVersion: v1
kind: Pod
metadata: { name: writer }
spec:
  terminationGracePeriodSeconds: 1
  containers:
    - name: app
      image: busybox:1.37
      command: [sh, -c, 'trap "exit 1" TERM; sleep 3600 & wait']
      volumeMounts: [ { name: temp, mountPath: /temp }, { name: disk, mountPath: /disk } ]
  volumes:
    - { name: temp, emptyDir: { sizeLimit: 64Mi } }
    - { name: disk, persistentVolumeClaim: { claimName: disk } }
#endregion disk
EOF
up() { k wait pod/writer --for=condition=Ready --timeout=60s > /dev/null; }
x() { k exec writer -- sh -c "$1"; }
has() { x 'for d in /layer /temp /disk; do [ -f $d/note ] && echo 있음 || echo 사라짐; done' | paste -sd'\t'; }
sed -n '/PersistentVolumeClaim/,/^---/p' "$TMP/pod.yaml" | sed '1i apiVersion: v1' | sed '$d' | k apply -f - > /dev/null; sleep 4
head_ "PVC만 만들었을 때"; say "  $(k get pvc disk --no-headers | awk '{print $2}'): $(k get events --field-selector involvedObject.name=disk -o jsonpath='{.items[0].reason} {.items[0].message}')"
k apply -f "$TMP/pod.yaml" > /dev/null; up; x 'mkdir -p /layer; for d in /layer /temp /disk; do echo hi > $d/note; done'
say "  Pod를 만든 뒤: $(k get pvc disk --no-headers | awk '{print $2}')"; pv=$(k get pvc disk -o jsonpath='{.spec.volumeName}')
head_ "없앤 것마다"
{ printf '없앤 것\t컨테이너 안\temptyDir\tPVC\n'
  x 'kill -9 -1' > /dev/null 2>&1; k exec writer -- kill 1 > /dev/null 2>&1; until_ok 60 "k get pod writer -o jsonpath='{.status.containerStatuses[0].restartCount}' | grep -q '[1-9]'"; sleep 2; up; printf '컨테이너 (다시 켜짐)\t%s\n' "$(has)"
  k delete pod writer > /dev/null; k apply -f "$TMP/pod.yaml" > /dev/null; up; printf 'Pod\t%s\n' "$(has)"
  k delete pod writer > /dev/null; k delete pvc disk > /dev/null; k apply -f "$TMP/pod.yaml" > /dev/null; up; printf 'PVC (reclaimPolicy: Delete)\t%s\n' "$(has)"
} | table
sleep 8; say "  옛 PV: $(k get pv "$pv" --no-headers 2>/dev/null | awk '{print $5}' | grep . || echo '함께 사라짐')"
k delete pod writer > /dev/null; k delete pvc disk > /dev/null; sed "s/standard /keep-$ns /" "$TMP/pod.yaml" | k apply -f - > /dev/null; up; x 'echo hi > /disk/note'; pv=$(k get pvc disk -o jsonpath='{.spec.volumeName}'); k label pv "$pv" lab=$ns > /dev/null
path=$(k get pv "$pv" -o jsonpath='{.spec.hostPath.path}{.spec.local.path}'); node=$(k get pod writer -o jsonpath='{.spec.nodeName}'); k delete pod writer > /dev/null; k delete pvc disk > /dev/null; sleep 5
say "  reclaimPolicy: Retain이었다면: PV는 $(k get pv "$pv" --no-headers | awk '{print $5}'), 파일은 $(docker exec "$node" test -f "$path/note" && echo '노드에 남아 있음' || echo 사라짐)"; docker exec "$node" rm -rf "$path"

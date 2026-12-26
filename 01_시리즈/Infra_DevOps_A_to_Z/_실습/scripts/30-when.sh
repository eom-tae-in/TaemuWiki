# 30장: ConfigMap을 고친 뒤, 읽는 방법마다 언제 새 값이 보이나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=when-$$; new_ns $ns
k create configmap options --from-literal=MAP_ENABLED=true > /dev/null
k apply -f - > /dev/null <<'EOF'
#region ways
apiVersion: v1
kind: Pod
metadata: { name: reader }
spec:
  containers:
    - name: app
      image: busybox:1.37
      command: [sleep, "3600"]
      env:                                                 # 켜질 때 한 번 받아 적어요
        - name: MAP_ENABLED
          valueFrom: { configMapKeyRef: { name: options, key: MAP_ENABLED } }
      volumeMounts:
        - { name: options, mountPath: /etc/options }       # 폴더째 붙여요
        - { name: options, mountPath: /etc/one, subPath: MAP_ENABLED }  # 하나만
  volumes:
    - { name: options, configMap: { name: options } }
#endregion ways
EOF
k wait pod/reader --for=condition=Ready > /dev/null
see() { k exec reader -- sh -c 'echo "$(printenv MAP_ENABLED) $(cat /etc/options/MAP_ENABLED) $(cat /etc/one)"'; }
{ printf '몇 번째\t폴더째 붙인 파일이 바뀌기까지\n'; v=true
for i in 1 2 3 4 5; do [ $v = true ] && v=false || v=true
  k create configmap options --from-literal=MAP_ENABLED=$v --dry-run=client -o yaml | k apply -f - > /dev/null 2>&1; t0=$(date +%s%N); until_ok 400 "see | grep -q '^true $v'"; printf '%s\t%s초\n' $i $(( ($(date +%s%N) - t0) / 1000000000 )); sleep $((i * 7)); done; } | table
read -r a b c <<< "$(see)"; head_ "지금 ConfigMap은 $(k get cm options -o jsonpath='{.data.MAP_ENABLED}')"
{ printf '읽는 방법\t보이는 값\t다시 켠 뒤\n'; k get pod reader -o json | $PY -c "
import json, sys; p = json.load(sys.stdin); p['metadata'] = {'name': 'reader'}; p.pop('status'); p['spec'].pop('nodeName'); print(json.dumps(p))" > "$TMP/p.json"; k delete pod reader --grace-period=1 > /dev/null; k apply -f "$TMP/p.json" > /dev/null; k wait pod/reader --for=condition=Ready > /dev/null; read -r x y z <<< "$(see)"
printf '환경 변수\t%s\t%s\n폴더째 붙인 파일\t%s\t%s\nsubPath로 붙인 파일 하나\t%s\t%s\n' $a $x $b $y $c $z; } | table

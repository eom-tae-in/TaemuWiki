# 25장: 답 없는 API가 하나 있으면 이름공간이 안 지워져요
. "$(dirname "$0")/../common.sh"; use_cluster lab; new_ns stuck-$$; api=v1.nobody.lab.example
k create namespace old > /dev/null || exit 1; undo "kubectl delete namespace old --wait=false"; k -n old create configmap map > /dev/null
undo "kubectl delete apiservice $api"
#region broken
kubectl apply -f - > /dev/null <<EOF
apiVersion: apiregistration.k8s.io/v1
kind: APIService                     # "이 종류는 저 앱에 물어보세요"
metadata: { name: v1.nobody.lab.example }
spec:
  group: nobody.lab.example
  version: v1
  groupPriorityMinimum: 100
  versionPriority: 10
  insecureSkipTLSVerify: true        # 실습이라서. 운영은 caBundle을 넣어요
  service: { name: nobody, namespace: $(k config view --minify -o jsonpath='{..namespace}') }
EOF
#endregion broken
until_ok 60 "kubectl get apiservice $api | grep -q False"
#region look
kubectl delete namespace old --timeout=8s 2>&1 | tail -1
bad='.status.conditions[?(@.status=="True")]'
kubectl get namespace old -o jsonpath="{$bad.type}: {$bad.message}{'\n'}" |
  fold -sw 78
kubectl get apiservice | grep -E 'NAME|False' | tr -s ' '
#endregion look
T=$(date +%s%N); k delete apiservice $api > /dev/null; until_ok 200 "! kubectl get namespace old"
say "답 없는 등록을 지우자 $(( ($(date +%s%N) - T) / 1000000000 + 1 ))초 안에 이름공간도 사라졌어요"

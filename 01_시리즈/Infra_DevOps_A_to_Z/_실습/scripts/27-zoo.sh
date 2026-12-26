# 27장: 망가진 Pod 아홉. 화면에 보이는 말, 마지막 이벤트, 종료 코드, 이전 로그를 한 표로 모아요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=zoo-$$; new_ns $ns
k apply -f "$LAB/k8s/zoo.yaml" > /dev/null; sleep 55
head_ "kubectl get pods"; k get pods | awk '{print $1"\t"$2"\t"$3"\t"$4}' | table
head_ "까닭이 적힌 자리"
{ printf 'Pod\t어디서\t적힌 말\n'
  for p in $(k get pods -o jsonpath='{.items[*].metadata.name}'); do
    ev=$(k get events --field-selector involvedObject.name=$p,type=Warning --sort-by=.lastTimestamp -o jsonpath='{range .items[*]}{.reason}: {.message}{"\n"}{end}')
    st=$(k get pod $p -o jsonpath='{.status.containerStatuses[0].lastState.terminated.reason} {.status.containerStatuses[0].lastState.terminated.exitCode}')
    case $p in
      f-*) printf '%s\t로그\t%s (종료 코드 %s)\n' $p "$(k logs $p 2>&1 | tail -1)" "${st#* }";;
      g-*) printf '%s\t마지막 종료\t%s\n' $p "$st";;
      a-*|b-*) printf '%s\t이벤트\t%s\n' $p "$(grep -vE '^BackOff|Error: (ErrImage|ImagePull)' <<< "$ev" | head -1 | grep -oE 'Failed to pull image "[^"]+"|configmap "[^"]+" not found' | head -1)";;
      *) printf '%s\t이벤트\t%s\n' $p "$(grep -vE '^BackOff' <<< "$ev" | tail -1 | sed "s/$ns/lab/g" | grep -oE 'Insufficient [a-z]+|didn.t match Pod.s node affinity/selector|persistentvolumeclaim "[^"]+" not found|Liveness probe failed|connection refused|Readiness probe failed|statuscode: [0-9]+' | paste -sd' ' )";;
    esac; done; } | table

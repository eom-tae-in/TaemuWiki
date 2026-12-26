# 26장: 매분 시작하는데 한 번에 100초가 걸리는 작업. 겹칠 때의 규칙 셋을 4분 동안 견줘요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=cron-$$; new_ns $ns
for p in Allow Forbid Replace; do cat <<EOF
#region cron
apiVersion: batch/v1
kind: CronJob
metadata: { name: ${p,,} }
spec:
  schedule: "* * * * *"             # 매분
  concurrencyPolicy: $p             # Allow, Forbid, Replace를 하나씩
  jobTemplate:
    spec:
      template:
        spec:
          restartPolicy: Never
          terminationGracePeriodSeconds: 1
          containers:
            - { name: a, image: busybox:1.37, command: [sleep, "100"] }
#endregion cron
---
EOF
done | k apply -f - > /dev/null
declare -A most; for p in allow forbid replace; do most[$p]=0; done
sleep $(( 61 - 10#$(date +%S) )); start=$(date +%s)
while [ $(( $(date +%s) - start )) -lt 235 ]; do
  for p in allow forbid replace; do n=$(k get pods --field-selector=status.phase=Running --no-headers 2> /dev/null | grep -c "^$p-"); [ "$n" -gt "${most[$p]}" ] && most[$p]=$n; done; sleep 3; done
jobs() { k get jobs --no-headers 2> /dev/null | grep "^$1-"; }
{ printf '겹치면\t4분 동안 만든 Job\t함께 돈 최대\t마친 것\t남은 이벤트\n'
  for p in Allow Forbid Replace; do l=${p,,}
    printf '%s\t%s개\t%s개\t%s개\t%s\n' $p "$(k get events --field-selector involvedObject.name=$l,reason=SuccessfulCreate -o json | $PY -c 'import json,sys; print(sum(e.get("count") or 1 for e in json.load(sys.stdin)["items"]))')" "${most[$l]}" "$(jobs $l | grep -c Complete)" "$(k get events --field-selector involvedObject.name=$l -o jsonpath='{range .items[*]}{.reason}{"\n"}{end}' | sort -u | grep -v Completed | paste -sd' ')"; done; } | table

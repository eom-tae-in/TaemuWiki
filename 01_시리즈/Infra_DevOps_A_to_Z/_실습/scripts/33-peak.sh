# 33장: 배포하는 동안 DB 연결이 가장 많을 때는 몇 개인가. 평시, 추가, 종료 중을 모두 세요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/moduta-lab.sh"; use_cluster lab; ns=peak-$$; new_ns $ns; "$LAB/cluster" load python:3.12-alpine
mod_db 2 200
k create service clusterip api --tcp=80:8080 > /dev/null; k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp scripts/inside/steady.py client:/steady.py > /dev/null
count() { sql "select count(*) from pg_stat_activity where backend_type='client backend' and pid <> pg_backend_pid()"; }
pods() { k get pod -l app=api --no-headers | grep -c .; }
three() { until_ok 300 '[ "$(kubectl get pod -l app=api --no-headers | wc -l)" = 3 ]'; }
{ printf '끝나는 시간\t평시\t배포 중 최대\t그때 Pod\t셈: (평시 + 추가 + 종료 중) × 4\n'
  for s in 2 25; do      # 앱은 첫 요청이 와야 DB에 연결해요. 그래서 배포하는 동안에도 요청을 조금씩 보내요
    mod_deploy api api 3 '            - { name: DB_POOL, value: "4" }' '{}' '      terminationGracePeriodSeconds: 60' "          lifecycle: { preStop: { sleep: { seconds: $s } } }"; k rollout status deploy/api --timeout=120s > /dev/null; three
    k exec client -- python /steady.py http://api/api/bikes/B17 40 150 > /dev/null 2>&1 & c=$!; sleep 5; a=$(count); most=0; at=0
    k rollout restart deploy/api > /dev/null; ( k rollout status deploy/api --timeout=120s; sleep 3 ) > /dev/null & r=$!
    while kill -0 $r 2> /dev/null; do n=$(count); p=$(pods); [ "$n" -gt $most ] && { most=$n; at=$p; }; sleep 0.3; done; kill $c 2> /dev/null
    printf '%s초쯤\t%s\t%s\t%s개\t(3 + 1 + %s) × 4 = %s\n' $s "$a" "$most" "$at" $((at - 4)) $((at * 4)); done; } | table

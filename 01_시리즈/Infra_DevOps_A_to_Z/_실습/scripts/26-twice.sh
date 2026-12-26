# 26장: 적립 작업이 커밋한 뒤 죽으면 Job이 다시 돌려요. 1,000점이 얼마가 될까. DB는 진짜 PostgreSQL이에요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=twice-$$; new_ns $ns; "$LAB/cluster" load postgres:17
k run db --image=postgres:17 --env=POSTGRES_HOST_AUTH_METHOD=trust --port=5432 --expose > /dev/null; k wait pod/db --for=condition=Ready --timeout=90s > /dev/null
sql() { k exec db -- psql -U postgres -qAt -c "$1"; }; until_ok 60 "sql 'select 1'"; sleep 2; until_ok 60 "sql 'select 1'"
sql "create table wallet(who text primary key, points int); create table ledger(event text primary key, points int); insert into wallet values ('U1', 1000), ('U2', 1000)"
#region plain
plain="update wallet set points = points + 200 where who = 'U1'"
#endregion plain
#region once
once="with new as (
        insert into ledger values ('E1', 200)      -- 지급 번호를 먼저 적어요
        on conflict do nothing returning points)   -- 이미 있으면 아무것도 안 나와요
      update wallet set points = wallet.points + new.points
      from new where who = 'U2'"
#endregion once
job() { cat <<EOF | k apply -f - > /dev/null
apiVersion: batch/v1
kind: Job
metadata: { name: $1 }
spec:
  backoffLimit: 4
  template:
    spec:
      restartPolicy: Never
      containers:
        - name: a
          image: postgres:17
          env: [ { name: SQL, value: "$(sed 's/ *--.*//' <<< "$2" | tr '\n' ' ')" } ]
          command: [bash, -c, "psql -h db -U postgres -qc \"\$SQL\" && n=\$(psql -h db -U postgres -qAtc \"insert into ledger values ('try-$1-' || gen_random_uuid(), 0); select count(*) from ledger where event like 'try-$1-%'\") && [ \$n -ge 3 ]"]
EOF
k wait job/$1 --for=condition=Complete --timeout=110s > /dev/null || k get pods; }
job plain "$plain" & job once "$once" & wait
{ printf '작업\t시작한 Pod\t실패한 Pod\t남은 점수\n'; for x in plain:U1:'그냥 더하기' once:U2:'지급 번호를 먼저 적기'; do IFS=: read -r j w t <<< "$x"; printf '%s\t%s\t%s\t%s\n' "$t" "$(k get pod -l job-name=$j --no-headers | wc -l)" "$(k get job $j -o jsonpath='{.status.failed}')" "$(sql "select points from wallet where who='$w'")"; done; } | table

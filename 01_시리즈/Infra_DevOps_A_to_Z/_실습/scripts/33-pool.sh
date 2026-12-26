# 33장: 앱의 Pod를 늘리면 DB도 빨라지나. DB가 온 힘을 다하게 해 두고 앱만 늘려요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/moduta-lab.sh"; use_cluster lab; ns=pool-$$; new_ns $ns; "$LAB/cluster" load python:3.12-alpine
mod_db 500m 60                      # DB는 CPU 0.5개, 연결은 60개까지
#region noindex
sql "insert into bikes select 'Z', 'N' || g, 'AVAILABLE', 1 from generate_series(1, 100000) g;
     alter table bikes drop constraint bikes_pkey cascade; analyze bikes" > /dev/null 2>&1      # 찾아보기(인덱스)를 지웠어요. 자전거 한 대를 찾으려고 10만 줄을 다 읽어요
#endregion noindex
mod_deploy api api 1 '            - { name: DB_POOL, value: "12" }' '{ requests: { cpu: 50m }, limits: { cpu: "1" } }'; k expose deploy api --port=80 --target-port=8080 > /dev/null
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k rollout status deploy/api --timeout=120s > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp scripts/inside/closed.py client:/closed.py > /dev/null
ask() { k exec client -- python /closed.py http://api/api/bikes/B17 "$1" "$2"; }; ask 16 8 > /dev/null
conn() { sql "select count(*) from pg_stat_activity where backend_type='client backend' and pid <> pg_backend_pid()"; }
row() { r=$(ask 24 10); printf '%s\t%s\t%s\t%s번\t%sms\n' "$1" $(( ${1%개*} * 12 )) "$(conn)" "$(cut -f1 <<< "$r")" "$(cut -f2 <<< "$r")"; }
scale() { k scale deploy api --replicas=$1 > /dev/null; k rollout status deploy/api --timeout=120s > /dev/null; ask 24 4 > /dev/null; }
{ printf '앱 Pod\t적어 둔 연결 (Pod × 12)\t열린 연결\t1초에 처리\t95%%가 받은 시간\n'; row 1개; for n in 2 4; do scale $n; row ${n}개; done; } | table
k scale deploy api --replicas=6 > /dev/null; k rollout status deploy/api --timeout=120s > /dev/null; r=$(ask 24 12)
head_ "6개로 늘리면 연결 72개가 필요한데 DB는 60개까지예요"
say "준비된 Pod $(k get deploy api -o jsonpath='{.status.readyReplicas}')개, 열린 연결 $(conn 2> /dev/null || echo 60)개, 1초에 처리 $(cut -f1 <<< "$r")번, 실패 $(cut -f3 <<< "$r")번"
say "DB의 말: $(k logs db | grep -oE 'FATAL: +(sorry, too many clients already|remaining connection slots.*)' | sort | uniq -c | sort -rn | head -1 | sed -E 's/^ *([0-9]+) /\1번 /')"
scale 1; sql 'alter table bikes add primary key (region, id)' > /dev/null
head_ "앱은 다시 1개로 줄이고 DB에 인덱스를 만들었어요"
{ printf '앱 Pod\t적어 둔 연결 (Pod × 12)\t열린 연결\t1초에 처리\t95%%가 받은 시간\n'; row 1개; } | table

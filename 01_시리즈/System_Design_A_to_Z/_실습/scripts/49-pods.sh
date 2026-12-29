# F06. DB의 CPU를 두 개로 묶고, 서버 수와 풀 크기를 따로 바꿔요. 끝에 중간 풀(PgBouncer)을 세워 봐요. 먼저 ./box up pg
. ".runtime/${BOX:-box}.env"; docker update --cpus 2 "$PG_BOX" > /dev/null
RUN_BUILT=1 ./run ch49.Pods
echo; echo "[서버와 DB 사이에 중간 풀을 세움. DB로는 16개만]"; BOUNCER_POOL=16 ./box up bouncer > /dev/null
RUN_BUILT=1 ./run ch49.Pods mid | grep -v '^DB의'

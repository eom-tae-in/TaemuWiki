# 원본 하나, 10ms 떨어진 복제본 하나, 일부러 300ms 늦춘 복제본 하나. Docker만 있으면 돼요
. ./cluster.sh; trap cluster_down EXIT; cluster_down; nets_up; primary_up pg0; far_up far pg0 10; replica_up r1 far; replica_up r2 pg0 -c recovery_min_apply_delay=300ms
soon test "$(sq pg0 "select count(*) from pg_stat_replication where state = 'streaming'")" = 2
RUN_BUILT=1 ./run ch21.OwnWrite "$(url pg0)" "$(url r1)" "$(url r2)"

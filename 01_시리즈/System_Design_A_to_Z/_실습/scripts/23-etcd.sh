# etcd 세 대. 리더를 뒤쪽 길에서 끊고, 소수파와 다수파에 저장해 봐요
. ./cluster.sh; trap cluster_down EXIT; cluster_down; nets_up; IMG=gcr.io/etcd-development/etcd:v3.6.14
for n in e1 e2 e3; do
  docker create --label sd-lab=cluster --name $n --network sd-db --entrypoint etcd $IMG --name $n --listen-peer-urls http://0.0.0.0:2380 --initial-advertise-peer-urls http://$n:2380 --listen-client-urls http://0.0.0.0:2379 \
    --advertise-client-urls http://$n:2379 --initial-cluster e1=http://e1:2380,e2=http://e2:2380,e3=http://e3:2380 --log-level error > /dev/null; done; docker start e1 e2 e3 > /dev/null
ctl() { local n=$1; shift; docker exec "$n" etcdctl --endpoints=http://127.0.0.1:2379 --command-timeout=2s "$@" 2>&1; }
who() { ctl "$1" endpoint status -w fields | awk -F' : ' '/"MemberID"/{m=$2} /"Leader"/{l=$2} /"RaftTerm"/{t=$2} END {print (m == l ? "리더" : (l == 0 ? "리더를 모름" : "따르는 쪽")) ", 임기 " t}'; }
soon docker exec e1 etcdctl put bike/B18 free; sleep 0.5; OLD=; for n in e1 e2 e3; do case "$(who $n)" in 리더,*) OLD=$n;; esac; done; REST=$(echo e1 e2 e3 | sed "s/$OLD//"); set -- $REST
echo "[평소]"; echo "  리더 한 대: $(who "$OLD")"; echo "  저장: $(ctl "$OLD" put bike/B18 U1)"
docker network disconnect sd-db "$OLD"; T=$(date +%s%N); until ctl "$1" put bike/B18 U2 2>/dev/null | grep -q OK; do sleep 0.05; done; echo "[리더의 길이 끊긴 뒤]"; echo "  두 대 쪽에 다시 저장되기까지 $(( ($(date +%s%N) - T) / 100000000 ))00ms쯤"
for n in "$@"; do who "$n"; done | sort | sed 's/^/  두 대 쪽: /'; echo "  한 대 쪽: $(who "$OLD")"
echo "  한 대 쪽에 저장: $(ctl "$OLD" put bike/B18 U9 | grep -o 'context deadline exceeded\|OK\|no leader' | head -1)"
echo "  한 대 쪽에서 그냥 읽기: $(ctl "$OLD" get bike/B18 --print-value-only | grep -o 'context deadline exceeded\|U.' | head -1)"; echo "  한 대 쪽에서 옛값도 좋다며 읽기: $(ctl "$OLD" get bike/B18 --consistency=s --print-value-only | tail -1)"
docker network connect sd-db "$OLD"; soon bash -c "docker exec $OLD etcdctl --command-timeout=1s get bike/B18 --print-value-only | grep -q U2"; echo "[다시 이은 뒤]"; echo "  돌아온 서버: $(who "$OLD"), B18 = $(ctl "$OLD" get bike/B18 --print-value-only)"

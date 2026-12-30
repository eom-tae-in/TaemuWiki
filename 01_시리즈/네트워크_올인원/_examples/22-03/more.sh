# 22-03에서 더 쓰는 짧은 이름들.  22-01/lib.sh 다음에 . ../22-03/more.sh
# split point bike pay   point 상자와 나머지 사이를 끊어요.  join point  다시 이어요
split() { local one=$1; shift; { echo 'table ip split { chain in { type filter hook input priority 0;'; for h; do echo "ip saddr $h drop;"; done
  echo '}; chain out { type filter hook output priority 0;'; for h; do echo "ip daddr $h drop;"; done; echo '}; }'; } | on "$one" nft -f -; }
join()  { on "$1" nft delete table ip split; }
branches() { start bike 22-03/Branch.java 서울 pay "$@"; start pay 22-03/Branch.java 부산 bike "$@"; }   # branches ap 40   서울은 bike, 부산은 pay 상자예요
# etcd_on   세 상자(bike, pay, point)에 etcd를 하나씩 켜요
etcd_on() { local h ip all=bike=http://172.28.86.30:2380,pay=http://172.28.86.40:2380,point=http://172.28.86.50:2380
  for h in bike pay point; do docker rm -f net2201-etcd-$h >/dev/null 2>&1; ip=$(on $h hostname -i | tr -d '\r ')
    docker run -d --name net2201-etcd-$h --network "container:$($DC ps -q $h)" gcr.io/etcd-development/etcd:v3.6.5 etcd --name $h \
      --initial-advertise-peer-urls http://$ip:2380 --listen-peer-urls http://$ip:2380 --listen-client-urls http://$ip:2379,http://127.0.0.1:2379 \
      --advertise-client-urls http://$ip:2379 --initial-cluster $all --log-level error >/dev/null; done
  until etcd bike endpoint health --cluster >/dev/null 2>&1; do sleep 0.5; done; }
etcd() { local h=$1; shift; docker exec net2201-etcd-$h etcdctl --command-timeout=2s "$@"; }        # etcd point get stock   그 상자의 etcd에 물어요
# put_if point stock 1 9   stock이 아직 1일 때만 9로 바꿔요
put_if() { printf 'value("%s") = "%s"\n\nput %s %s\n\n\n' "$2" "$3" "$2" "$4" | timeout 6 docker exec -i net2201-etcd-$1 etcdctl --command-timeout=2s txn 2>&1 | tail -1; }
clean() { get bike/who -X DELETE -o /dev/null >/dev/null; get pay/who -X DELETE -o /dev/null >/dev/null; }       # 두 지점의 장부를 비워요

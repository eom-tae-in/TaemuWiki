# 22-12 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh와 22-06/more.sh를 먼저 읽어요
E12=envoyproxy/envoy:v1.40.2
certs() { docker volume rm -f net2201-certs >/dev/null 2>&1; docker run --rm --entrypoint sh -v net2201-certs:/certs -v "$L/../22-12:/c:ro" $E12 /c/certs.sh; }   # 신분증을 만들어요
# mesh rental   그 상자의 네트워크 안에 엔보이를 함께 넣고, 8080의 연결을 엔보이로 돌려요. 앱은 그대로예요
mesh() { local h=$1 f=out; [ "$h" = point ] && f=in; docker rm -f "net2201-side-$h" >/dev/null 2>&1
  docker run -d --name "net2201-side-$h" --network "container:net2201-$h-1" --entrypoint sh -v net2201-certs:/certs:ro -v "$L/../22-12:/c:ro" $E12 \
    -c "sed s/SERVICE/$h/g /c/$f.yaml > /tmp/e.yaml; chmod 644 /tmp/e.yaml; exec /docker-entrypoint.sh envoy -c /tmp/e.yaml -l warn --concurrency 1" >/dev/null
  until on "$h" curl -s localhost:15000/ready | grep -q LIVE; do sleep 0.3; done
  on "$h" sh -c 'nft delete table ip mesh 2>/dev/null; nft add table ip mesh'
  if [ $f = in ]; then on "$h" nft 'table ip mesh { chain in { type nat hook prerouting priority -100; tcp dport 8080 redirect to :15006; }; }'
  else on "$h" nft 'table ip mesh { chain out { type nat hook output priority -100; meta skuid != 101 ip daddr != 127.0.0.0/8 tcp dport 8080 redirect to :15001; }; }'; fi; }
unmesh() { local h; for h; do on "$h" nft delete table ip mesh; docker rm -f "net2201-side-$h" >/dev/null; done; }   # 메시에서 빼요
# wire   rental이 point를 한 번 부르는 동안 point의 선을 엿들어, 읽을 수 있는 글자만 보여 줘요
wire() { on point sh -c 'timeout 3 tcpdump -i eth0 -A -s 0 "tcp port 8080" 2>/dev/null > /tmp/wire' & sleep 1; on rental curl -s -o /dev/null http://point:8080/?user=mina; wait
  echo "선에서 읽힌 요청: $(on point grep -ao 'GET /[^ ]*' /tmp/wire | head -1)"; }
# codes rental 200   그 상자의 앱 자리에서 point를 200번 불러 상태 코드를 세요
codes() { on "$1" sh -c 'i=0; while [ $i -lt $1 ]; do echo "url=\"http://point:8080/\""; echo "output=/dev/null"; i=$((i+1)); done > /tmp/u; curl -s -w "%{http_code}\n" -K /tmp/u' - "$2" | sort | uniq -c; }
# slow rental 500   500번 불러 걸린 시간의 가운데 값과 99번째 백분위를 봐요
slow() { on "$1" sh -c 'i=0; while [ $i -lt $1 ]; do echo "url=\"http://point:8080/\""; echo "output=/dev/null"; i=$((i+1)); done > /tmp/u; curl -s -w "%{time_total}\n" -K /tmp/u' - "$2" \
  | sort -n | awk '{a[NR]=$1*1000} END {printf "중앙값 %.1fms, 99번째 백분위 %.1fms\n", a[int(NR/2)+1], a[int(NR*0.99)]}'; }
peek() { on "$1" curl -s localhost:8080/stats; echo; }                                # peek point   그 상자 안에서 센 수를 봐요(메시 밖에서는 못 물어요)

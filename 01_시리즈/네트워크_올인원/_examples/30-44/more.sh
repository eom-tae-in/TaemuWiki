# 30-44에서 더 쓰는 짧은 이름들.  cd _examples/30-44 && . ./more.sh && up && shop && sms
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../27-01/lib.sh"
# sms        바깥에 문자 회사(sms.example.net)를 두고, app-a와 같은 서브넷에 배치 서버를 켜요. NAT Gateway의 포트는 100개로 줄여요
sms()   { on pay ip addr add 192.0.2.81/32 dev eth0; on world ip route add 192.0.2.81 dev pay; server batch 10.0.10.99 app-a; names app-a; ports 100; clear_logs; }
names() { on world sh -c 'mkdir -p "/etc/netns/$1"; printf "127.0.0.1 localhost\n192.0.2.80 pay.example.net\n192.0.2.81 sms.example.net\n" > "/etc/netns/$1/hosts"' sh "$1"; }      # 그 서버가 문자 회사의 이름을 알게 해요
# server batch 10.0.10.99 app-a    그 서브넷에 app-sg가 붙은 서버를 켜요
server() { local ami; ami=$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)
  aws ec2 run-instances --image-id "$ami" --instance-type t4g.small --subnet-id "$(of "$3")" --private-ip-address "$2" --security-group-ids "$(of app-sg)" $(tagged instance "$1") > /dev/null; cloud build; names "$1"; sleep 1; }
ports()  { local n; for n in nat-a nat-c; do on "$n" nft "flush chain ip nat post; add rule ip nat post meta l4proto tcp masquerade to :20001-$((20000 + $1))"; done; }      # ports 100    NAT Gateway가 목적지마다 쓸 수 있는 포트의 수
batch()  { on "${FROM:-batch}" python3 /ex/30-44/flood.py sms.example.net "$1" "${2:-12}"; }       # batch 150 12    문자 150개를 연결 150개로 보내고 12초 붙잡아요.  FROM=batch2 batch 150 6
# ten        본 서비스(app-a)가 문자 회사와 결제사를 열 번씩 불러요
ten()    { local h i n t; for h in sms pay; do n=0; for i in 1 2 3 4 5 6 7 8 9 10; do on app-a curl -s -m 0.5 -o /dev/null "http://$h.example.net:443/" && n=$((n + 1)); done; echo "본 서비스 > $h.example.net:443   10번 가운데 $n번 됨"; done; }
# who44 192.0.2.81    NAT Gateway의 흐름 로그에서, 그 목적지로 나간 연결을 보낸 서버마다 세요
who44()  { flows nat-a | awk -v d="$1" '$5 == d && $4 ~ /^10\./ && $4 != "10.0.0.4" {n[$4]++} END {for (k in n) print n[k], k}' | sort -rn; }

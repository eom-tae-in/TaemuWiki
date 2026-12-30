# 27-14 관리형 데이터 서비스의 이름과 장애 조치.   . _examples/27-01/lib.sh 뒤에 . _examples/27-14/more.sh
DB=shop-db.c1a2b3.ap-northeast-2.rds.amazonaws.com                       # RDS가 주는 이름의 모양이에요
primary() {                                                              # primary db          지금의 주 서버를 정하고, 이름이 그 주소를 가리키게 해요(RDS가 하는 일)
  docker exec net27 sh -c "echo $1 > /run/rds.primary; grep ' $1\$' /run/vpc-shop.hosts | head -1 | sed 's/ .*/ $DB/' > /run/vpc-shop.rds
    cat /run/vpc-shop.rds /run/vpc-shop.ro 2>/dev/null > /run/vpc-shop.extra; grep -v amazonaws.com /run/vpc-shop.hosts > /tmp/h; cat /tmp/h /run/vpc-shop.extra > /run/vpc-shop.hosts; kill -HUP \$(cat /run/vpc-shop.dns)"
}
gone() { docker exec net27 ip -n vpc-shop link set "$1" down; }          # gone db             서버가 아무 말 없이 사라져요(전원이 나간 것과 같아요)
back() { docker exec net27 ip -n vpc-shop link set "$1" up; }
failover() { sleep 2; gone "$1"; sleep "$3"; primary "$2"; }             # failover db db-2 6   2초 뒤 db가 사라지고, 6초 만에 db-2가 주 서버가 돼요
use() { on app-a python3 /ex/27-14/client.py "$@"; }                     # use 이름표 $DB:3306 30 5 1     30초 동안 써요. 이름은 5초 기억하고, 답은 1초까지 기다려요
rds_proxy() {                                                            # rds_proxy           앱 서브넷에 RDS Proxy 흉내를 하나 세워요
  aws ec2 create-network-interface --subnet-id "$(of data-a)" --private-ip-address 10.0.20.60 --groups "$(of data-sg)" --query 'NetworkInterface.PrivateIpAddress' --output text \
    --tag-specifications 'ResourceType=network-interface,Tags=[{Key=Name,Value=proxy}]'
  aws ec2 authorize-security-group-ingress --group-id "$(of data-sg)" --protocol tcp --port 3306 --source-group "$(of data-sg)" --query Return
  docker exec -d net27 ip netns exec proxy python3 /ex/27-14/proxy.py 3306; sleep 0.5
}
RO=shop-ro.c1a2b3.ng.0001.apn2.cache.amazonaws.com                       # ElastiCache가 주는 읽기용 이름의 모양이에요
replicas() {                                                             # replicas            Redis 복제본 둘과, 둘을 번갈아 답하는 읽기용 이름을 만들어요
  local i; for i in 1:data-a:10.0.20.31 2:data-c:10.0.21.31; do
    aws ec2 create-network-interface --subnet-id "$(of "$(echo "$i" | cut -d: -f2)")" --private-ip-address "${i##*:}" --groups "$(of data-sg)" --query 'NetworkInterface.PrivateIpAddress' --output text \
      --tag-specifications "ResourceType=network-interface,Tags=[{Key=Name,Value=redis-r${i%%:*}},{Key=Serve,Value=6379}]"; done
  docker exec net27 sh -c "printf '10.0.20.31 $RO\n10.0.21.31 $RO\n' > /run/vpc-shop.ro"; primary "$(docker exec net27 cat /run/rds.primary)"
}
MSK=shopkafka.a1b2c3.c2.kafka.ap-northeast-2.amazonaws.com               # MSK가 주는 브로커 이름의 뒷부분 모양이에요
brokers() {                                                              # brokers             AZ마다 브로커 하나. 이름도 하나씩이에요. 피어링한 stats VPC에서도 같은 이름을 찾게 해요
  aws ec2 authorize-security-group-ingress --group-id "$(of data-sg)" --protocol tcp --port 9092 --cidr 10.0.0.0/8 --query Return
  local i; for i in 1:data-a:10.0.20.51 2:data-c:10.0.21.51; do
    aws ec2 create-network-interface --subnet-id "$(of "$(echo "$i" | cut -d: -f2)")" --private-ip-address "${i##*:}" --groups "$(of data-sg)" --query 'NetworkInterface.PrivateIpAddress' --output text \
      --tag-specifications "ResourceType=network-interface,Tags=[{Key=Name,Value=b-${i%%:*}}]"
    docker exec -d net27 ip netns exec "b-${i%%:*}" python3 /ex/27-14/broker.py serve "b-${i%%:*}"; done
  docker exec net27 sh -c "echo b-1.$MSK b-2.$MSK > /run/msk.list; printf '10.0.20.51 b-1.$MSK\n10.0.21.51 b-2.$MSK\n' | tee /run/vpc-stats.extra >> /run/vpc-shop.ro"
  primary "$(docker exec net27 cat /run/rds.primary)"; docker exec net27 sh -c 'cat /run/vpc-stats.extra >> /run/vpc-stats.hosts; kill -HUP $(cat /run/vpc-stats.dns)'; sleep 0.5
}
peer() {                                                                 # peer                shop과 stats를 피어링하고, 데이터 서브넷에서 stats로 돌아가는 길을 적어요. 가는 길은 손으로 적어요
  P=$(aws ec2 create-vpc-peering-connection --vpc-id "$(of shop)" --peer-vpc-id "$(of stats)" --query VpcPeeringConnection.VpcPeeringConnectionId --output text)
  aws ec2 accept-vpc-peering-connection --vpc-peering-connection-id "$P" --query VpcPeeringConnection.Status.Code
  aws ec2 create-route --route-table-id "$(of data-rt)" --destination-cidr-block 10.1.0.0/16 --vpc-peering-connection-id "$P" --query Return
}

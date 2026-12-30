# 27-13 EC2, ECS, EKS의 앱을 한 대씩 흉내 내요.   . _examples/27-01/lib.sh 뒤에 . _examples/27-13/more.sh
vm() {                                                                   # vm node-a 10.0.10.21     앱 서브넷에 EC2 한 대. 보안 그룹은 app-sg
  aws ec2 run-instances --image-id "$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)" --instance-type m5.large --private-ip-address "$2" \
    --subnet-id "$(of app-a)" --security-group-ids "$(of app-sg)" $(tagged instance "$1") --output text --query 'Instances[].InstanceId'
  on "$1" sysctl -qw net.ipv4.ip_forward=1
}
inside() {                                                               # inside 앱 노드 주소 [노드쪽 주소]     노드 안에 앱의 네트워크 공간을 만들고 veth로 이어요
  docker exec -i net27 sh -c "ip netns add $1 && ip -n $1 link set lo up && ip link add eth0 netns $1 type veth peer name $1 netns $2 && ip -n $2 link set $1 up \
    && ip -n $2 addr add 169.254.1.1/32 dev $1 && ip -n $2 route add $3/32 dev $1 && ip -n $1 addr add $3/32 dev eth0 && ip -n $1 link set eth0 up && ip -n $1 route add 169.254.1.1 dev eth0 && ip -n $1 route add default via 169.254.1.1 \
    && mkdir -p /etc/netns/$1 && cp /etc/netns/$2/resolv.conf /etc/netns/$1/"
  docker exec -d net27 ip netns exec "$1" python3 /ex/27-01/serve.py "$1" 8080
}
pod()  {                                                                 # pod shop-1 node-a 10.0.10.101     EKS: 노드의 카드에 보조 주소를 붙여 Pod에게 줘요
  aws ec2 assign-private-ip-addresses --network-interface-id "$(of "$2")" --private-ip-addresses "$3" --query 'AssignedPrivateIpAddresses[].PrivateIpAddress' --output text
  inside "$1" "$2" "$3"
}
snat() {                                                                 # snat node-a 10.0.0.0/16   VPC 밖으로 나갈 때만 노드의 주소로 바꿔요(VPC CNI의 기본). snat node-a off
  on "$1" nft "add table ip cni; delete table ip cni"
  [ "$2" = off ] || printf 'table ip cni {\n chain post { type nat hook postrouting priority 100; oifname "eth0" ip daddr != %s masquerade; }\n}\n' "$2" | on "$1" nft -f -
}
bridge() {                                                               # bridge task-b node-b 172.17.0.2 32768     ECS의 bridge 모드: 앱은 노드 안의 주소를 쓰고, 노드의 포트를 이어 줘요
  inside "$1" "$2" "$3"
  printf 'table ip docker {\n chain pre { type nat hook prerouting priority -100; iifname "eth0" tcp dport %s dnat to %s:8080; }\n chain post { type nat hook postrouting priority 100; oifname "eth0" ip saddr %s masquerade; }\n}\n' "$4" "$3" "$3" | on "$2" nft -f -
}
task() {                                                                 # task task-a 10.0.10.60 sg-…       ECS의 awsvpc 모드(Fargate도 같아요): 태스크마다 카드 하나, 보안 그룹도 따로
  aws ec2 create-network-interface --subnet-id "$(of app-a)" --private-ip-address "$2" --groups "$3" --query 'NetworkInterface.PrivateIpAddress' --output text \
    --tag-specifications "ResourceType=network-interface,Tags=[{Key=Name,Value=$1},{Key=Serve,Value=8080}]"
}

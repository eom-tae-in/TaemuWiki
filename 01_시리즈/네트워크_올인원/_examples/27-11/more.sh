# PART 27의 작은 AWS에 워커 노드와 손님의 부하를 더해요.   . _examples/27-01/lib.sh 뒤에 . _examples/27-11/more.sh
load() { on guest python3 /ex/27-11/load.py "$@"; }                       # load $DNS 100 0.1   100번 물어보고 누가 답했는지 세요
node() {                                                                 # node node-a app-a 10.0.10.21 30080 10.0.10.87:8080 10.0.11.87:8080
  local name=$1 sub=$2 ip=$3 port=$4; shift 4                            #   EC2 한 대를 만들고, 그 NodePort로 온 연결을 Pod들에 번갈아 넘겨요(kube-proxy가 하는 일)
  local n=0 map=""; for pod in "$@"; do map="$map${map:+, }$n : ${pod%:*} . ${pod#*:}"; n=$((n+1)); done
  aws ec2 run-instances --image-id "$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)" --instance-type t4g.small --private-ip-address "$ip" \
    --subnet-id "$(of "$sub")" --security-group-ids "$(of app-sg)" $(tagged instance "$name") --output text --query 'Instances[].InstanceId'
  on "$name" sysctl -qw net.ipv4.ip_forward=1
  printf 'table ip kube {\n chain nodeports { type nat hook prerouting priority -100; tcp dport %s dnat ip to numgen inc mod %s map { %s }; }\n chain back { type nat hook postrouting priority 100; ct status dnat masquerade; }\n}\n' "$port" "$n" "$map" | on "$name" nft -f -
}
arn() {                                                                  # arn group shop-tg   arn lb shop-alb   arn listener shop-alb     이름으로 긴 아이디(ARN)를 찾아요
  case $1 in
    group) aws elbv2 describe-target-groups --names "$2" --output text --query 'TargetGroups[].TargetGroupArn';;
    lb) aws elbv2 describe-load-balancers --names "$2" --output text --query 'LoadBalancers[].LoadBalancerArn';;
    listener) aws elbv2 describe-listeners --load-balancer-arn "$(arn lb "$2")" --output text --query 'Listeners[].ListenerArn';;
  esac
}
dns() { aws elbv2 describe-load-balancers --names "$1" --output text --query 'LoadBalancers[].DNSName'; }     # dns shop-alb   로드밸런서의 이름

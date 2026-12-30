# 27-16 AZ 하나가 멈췄을 때.   . _examples/27-01/lib.sh; . _examples/27-11/more.sh; . _examples/27-14/more.sh; . _examples/27-16/more.sh
seat() {                                                                 # seat app-a 10 0.2       그 서버에 일꾼 10명, 한 번에 0.2초(1초에 50번까지).   seat app-a 10 0.2 10   줄은 10명까지
  docker exec net27 pkill -f "worker.py $1 9000"; local name=$1; shift
  docker exec -d net27 ip netns exec "$name" python3 /ex/27-16/worker.py "$name" 9000 "$@"; sleep 0.3
}
more_app() {                                                             # more_app app-a2 app-a 10.0.10.88    서버를 한 대 더
  aws ec2 create-network-interface --subnet-id "$(of "$2")" --private-ip-address "$3" --groups "$(of app-sg)" --query 'NetworkInterface.PrivateIpAddress' --output text \
    --tag-specifications "ResourceType=network-interface,Tags=[{Key=Name,Value=$1}]"
}
alb() {                                                                  # alb 10.0.10.87 10.0.11.87    서버들을 뒤에 둔 ALB. 상태 확인은 5초마다 두 번
  aws elbv2 create-load-balancer --name shop-alb --subnets "$(of pub-a)" "$(of pub-c)" --security-groups "$(of lb-sg)" --query 'LoadBalancers[].Type' --output text
  aws elbv2 create-target-group --name shop-tg --target-type ip --protocol HTTP --port 9000 --vpc-id "$(of shop)" --health-check-path /health --health-check-interval-seconds 5 \
    --health-check-timeout-seconds 2 --healthy-threshold-count 2 --unhealthy-threshold-count 2 --query 'TargetGroups[].TargetType' --output text
  aws ec2 authorize-security-group-ingress --group-id "$(of app-sg)" --protocol tcp --port 9000 --source-group "$(of lb-sg)" --query Return
  local ids="" ip; for ip in "$@"; do ids="$ids Id=$ip"; done
  aws elbv2 register-targets --target-group-arn "$(arn group shop-tg)" --targets $(echo "$ids")
  aws elbv2 create-listener --load-balancer-arn "$(arn lb shop-alb)" --protocol HTTP --port 80 --default-actions Type=forward,TargetGroupArn="$(arn group shop-tg)" --query 'Listeners[].Port' --output text
  sleep 2; ALB=$(dns shop-alb)
}
zone_id() { echo "$(aws ec2 describe-subnets --subnet-ids "$(of "$1")" --query 'Subnets[].AvailabilityZoneId' --output text)"; }     # zone_id app-a     그 서브넷이 있는 AZ의 아이디(apne2-az1)
crowd() { on guest python3 /ex/27-16/crowd.py "$ALB" "$@"; }              # crowd 70 40         1초에 70번씩 40초

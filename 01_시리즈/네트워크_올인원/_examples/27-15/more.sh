# 27-15 같은 고장을 흐름 로그와 ALB의 지표로 함께 봐요.   . _examples/27-01/lib.sh; . _examples/27-11/more.sh; . _examples/27-15/more.sh
alb() {                                                                  # alb                 app-a 하나를 뒤에 둔 ALB
  aws elbv2 create-load-balancer --name shop-alb --subnets "$(of pub-a)" "$(of pub-c)" --security-groups "$(of lb-sg)" --query 'LoadBalancers[].Type' --output text
  aws elbv2 create-target-group --name shop-tg --target-type ip --protocol HTTP --port 8080 --vpc-id "$(of shop)" --health-check-path /health --health-check-interval-seconds 5 --query 'TargetGroups[].TargetType' --output text
  aws elbv2 register-targets --target-group-arn "$(arn group shop-tg)" --targets Id=10.0.10.87
  aws elbv2 create-listener --load-balancer-arn "$(arn lb shop-alb)" --protocol HTTP --port 80 --default-actions Type=forward,TargetGroupArn="$(arn group shop-tg)" --query 'Listeners[].Port' --output text
  sleep 1; ALB=$(dns shop-alb)
}
send() { docker exec -i net27 ip netns exec guest sh -c "for i in \$(seq $2); do curl -s -o /dev/null -m 15 $ALB$1 & done; wait"; }     # send /status/500 20    한꺼번에 20번
look() {                                                                 # look /status/500 20  보내고, 앱 카드의 흐름 로그와 ALB의 지표를 함께 봐요
  clear_logs; docker exec net27 sh -c 'rm -f /run/lb/shop-alb-?.log'; send "$1" "$2"
  echo "흐름 로그  $(flows app-a | awk '{n[$13]++} END {printf "ACCEPT %d줄, REJECT %d줄", n["ACCEPT"], n["REJECT"]}')"
  echo "ALB 지표   $(alb_log shop-alb | docker exec -i net27 python3 /ex/27-15/metrics.py)"
}

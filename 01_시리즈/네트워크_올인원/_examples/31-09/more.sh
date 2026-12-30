# 31-09 오류가 딱 절반인 장애를 지표, 접근 기록, 흐름 로그로 좁혀요.   . _examples/27-01/lib.sh; . _examples/27-11/more.sh; . _examples/31-09/more.sh
two() {                                                                  # two                 DB에 묻는 앱 둘과, 그 앞의 ALB
  for a in app-a app-c; do docker exec net27 pkill -f "serve.py $a "; docker exec -d net27 ip netns exec "$a" python3 /ex/31-09/app.py "$a" 10.0.20.40; done
  aws elbv2 create-load-balancer --name shop-alb --subnets "$(of pub-a)" "$(of pub-c)" --security-groups "$(of lb-sg)" --query 'LoadBalancers[].Type' --output text
  aws elbv2 create-target-group --name shop-tg --target-type ip --protocol HTTP --port 8080 --vpc-id "$(of shop)" --health-check-path /health --health-check-interval-seconds 5 --query 'TargetGroups[].TargetType' --output text
  aws elbv2 register-targets --target-group-arn "$(arn group shop-tg)" --targets Id=10.0.10.87 Id=10.0.11.87
  aws elbv2 create-listener --load-balancer-arn "$(arn lb shop-alb)" --protocol HTTP --port 80 --default-actions Type=forward,TargetGroupArn="$(arn group shop-tg)" --query 'Listeners[].Port' --output text
  sleep 1; ALB=$(dns shop-alb); }
tighten() {                                                              # tighten             데이터 서브넷의 문(NACL)을 새로 달면서 A의 앱만 적어요
  local acl; aws ec2 create-network-acl --vpc-id "$(of shop)" $(tagged network-acl data-acl) --query NetworkAcl.NetworkAclId --output text; acl=$(of data-acl)
  open_to 100 10.0.10.0/24
  aws ec2 create-network-acl-entry --network-acl-id "$acl" --egress --rule-number 100 --protocol tcp --port-range From=1024,To=65535 --cidr-block 10.0.0.0/16 --rule-action allow
  aws ec2 replace-network-acl-association --network-acl-id "$acl" --query NewAssociationId --output text --association-id \
    "$(aws ec2 describe-network-acls --output text --query "NetworkAcls[].Associations[?SubnetId=='$(of data-a)'][].NetworkAclAssociationId")"; }
open_to() { aws ec2 create-network-acl-entry --network-acl-id "$(of data-acl)" --ingress --rule-number "$1" --protocol tcp --port-range From=3306,To=3306 --cidr-block "$2" --rule-action allow; }     # open_to 110 10.0.11.0/24
fresh() { clear_logs; docker exec net27 sh -c 'rm -f /run/lb/shop-alb-?.log /run/app-?.app.log'; }      # 기록을 비워요
send() { docker exec -i net27 ip netns exec guest sh -c "for i in \$(seq $1); do curl -s -o /dev/null -m 15 $ALB/bikes/\$i & done; wait"; }     # send 40    한꺼번에 40번
metric() { alb_log shop-alb | docker exec -i net27 python3 /ex/27-15/metrics.py; }                       # 지표처럼 세기
by_target() { alb_log shop-alb | docker exec -i net27 python3 /ex/31-09/insights.py; }                  # 접근 기록을 대상마다 묶기

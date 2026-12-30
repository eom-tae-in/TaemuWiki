# 27-18 급하게 만든 설계를 검사하고 고친 뒤, AZ를 멈춰서 확인해요.   . _examples/27-01/lib.sh; . _examples/27-11/more.sh; . _examples/27-18/more.sh
rush() {                                                                 # rush      빠르게 만든 첫 설계: 앱 한 곳, NAT 한 곳, 열어 둔 DB
  up; shop
  aws ec2 replace-route --route-table-id "$(of app-c-rt)" --destination-cidr-block 0.0.0.0/0 --nat-gateway-id "$(of nat-a)"
  aws ec2 delete-nat-gateway --nat-gateway-id "$(of nat-c)" --query NatGatewayId --output text >/dev/null
  aws ec2 authorize-security-group-ingress --group-id "$(of data-sg)" --protocol tcp --port 3306 --cidr 0.0.0.0/0 --query Return --output text >/dev/null
  aws elbv2 create-load-balancer --name shop-alb --subnets "$(of pub-a)" "$(of pub-c)" --security-groups "$(of lb-sg)" >/dev/null
  aws elbv2 create-target-group --name shop-tg --target-type ip --protocol HTTP --port 8080 --vpc-id "$(of shop)" --health-check-path /health --health-check-interval-seconds 5 \
    --health-check-timeout-seconds 2 --healthy-threshold-count 2 --unhealthy-threshold-count 2 >/dev/null
  aws elbv2 register-targets --target-group-arn "$(arn group shop-tg)" --targets Id=10.0.10.87
  aws elbv2 create-listener --load-balancer-arn "$(arn lb shop-alb)" --protocol HTTP --port 80 --default-actions Type=forward,TargetGroupArn="$(arn group shop-tg)" >/dev/null
  sleep 2; ALB=$(dns shop-alb)
}
audit() { docker exec -i net27 python3 /ex/27-18/audit.py shop; }         # audit     설계의 약속 여섯 가지를 검사해요
works() {                                                                # works     손님이 가게에, app-c가 결제사에 닿는지 세요
  echo "손님 → 가게    $(docker exec -i net27 ip netns exec guest sh -c "for i in \$(seq 20); do curl -s -m 2 -o /dev/null -w '%{http_code}\n' $ALB; done" | grep -c 200)/20"
  echo "app-c → 결제사 $(for i in 1 2 3 4 5; do on app-c curl -s -m 1 -o /dev/null -w '%{http_code}\n' pay.example.net; done | grep -c 200)/5"
}
drill() { az a down; sleep 30; works; az a up; }                         # drill     AZ a를 멈추고 30초 뒤에 같은 것을 세요

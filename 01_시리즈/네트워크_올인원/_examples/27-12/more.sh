# 27-12 WAF 실습.   . _examples/27-01/lib.sh, . _examples/27-11/more.sh 뒤에 . _examples/27-12/more.sh
alb()  {                                                                 # alb                ALB와 대상 그룹 하나(27-11에서 만든 것과 같아요)
  aws elbv2 create-load-balancer --name shop-alb --subnets $(of pub-a) $(of pub-c) --security-groups "$(of lb-sg)" --query 'LoadBalancers[].Type' --output text
  aws elbv2 create-target-group --name shop-tg --protocol HTTP --port 8080 --target-type ip --vpc-id "$(of shop)" --health-check-path /health --query 'TargetGroups[].TargetType' --output text
  aws elbv2 register-targets --target-group-arn "$(arn group shop-tg)" --targets Id=10.0.10.87 Id=10.0.11.87
  aws elbv2 create-listener --load-balancer-arn "$(arn lb shop-alb)" --protocol HTTP --port 80 --default-actions "Type=forward,TargetGroupArn=$(arn group shop-tg)" --query 'Listeners[].Port' --output text; sleep 1
}
VIEW=SampledRequestsEnabled=true,CloudWatchMetricsEnabled=true,MetricName=shop
rules() {                                                                # rules rate.json    shop-acl의 규칙을 이 파일의 것으로 바꿔요(고칠 때마다 새 자물쇠 표가 필요해요)
  aws wafv2 update-web-acl --name shop-acl --scope REGIONAL --default-action Allow={} --visibility-config $VIEW --rules "file:///ex/27-12/$1" \
    --id "$(aws wafv2 list-web-acls --scope REGIONAL --output text --query 'WebACLs[0].Id')" \
    --lock-token "$(aws wafv2 list-web-acls --scope REGIONAL --output text --query 'WebACLs[0].LockToken')" --query NextLockToken >/dev/null; sleep 0.5
}
send() {                                                                 # send 10000 [9000]  본문을 그 크기로 보내요. 둘째 값이 있으면 그 자리에 BAD-WORD를 넣어요
  on guest python3 -c 'import sys, http.client as h
n, at = int(sys.argv[2]), sys.argv[3:]; b = b"a" * n if not at else (b"a" * int(at[0]) + b"BAD-WORD").ljust(n, b"a")
c = h.HTTPConnection(sys.argv[1], timeout=5); c.request("POST", "/reviews", b, {"User-Agent": "app"}); print(c.getresponse().status)' "$(dns shop-alb)" "$@"
}

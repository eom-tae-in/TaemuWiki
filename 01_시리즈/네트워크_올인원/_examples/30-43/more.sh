# 30-43에서 더 쓰는 짧은 이름들.  cd _examples/30-43 && . ./more.sh && up && shop
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../27-01/lib.sh"
# grown      시작 템플릿으로 앱 서버를 하나 늘려요(app-d). 템플릿에는 app-sg가 아니라 app-base-sg가 적혀 있어요
grown() { local b ami; ami=$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)
  b=$(aws ec2 create-security-group --group-name app-base-sg --description "app 8080" --vpc-id "$(of shop)" --query GroupId --output text)
  aws ec2 authorize-security-group-ingress --group-id "$b" --protocol tcp --port 8080 --source-group "$(of lb-sg)" > /dev/null
  aws ec2 create-launch-template --launch-template-name app --launch-template-data "{\"ImageId\":\"$ami\",\"InstanceType\":\"t4g.small\",\"SecurityGroupIds\":[\"$b\"]}" > /dev/null
  aws ec2 run-instances --launch-template LaunchTemplateName=app --subnet-id "$(of app-a)" --private-ip-address 10.0.10.88 $(tagged instance app-d) > /dev/null
  aws ec2 create-tags --resources "$(of app-d)" --tags Key=Serve,Value=8080 > /dev/null; cloud build; sleep 1; clear_logs; }
# each       로드밸런서의 검사와, 앱 서버마다 DB에 붙어 보기
each()  { local h ip; for h in app-a:10.0.10.87 app-c:10.0.11.87 app-d:10.0.10.88; do ip=${h#*:}; h=${h%%:*}
  echo "$h   검사 $(on lb-a curl -s -m 1 -o /dev/null -w '%{http_code}' "$ip:8080/health")   DB $(on "$h" curl -s -m 1 -o /dev/null db:3306 && echo 됨 || echo '시간 초과')"; done; }
# wear app-d app-base-sg app-sg    그 서버의 카드에 붙은 그룹을 적은 것으로 바꿔요
wear()  { local h=$1 g l=""; shift; for g in "$@"; do l="$l $(of "$g")"; done; aws ec2 modify-network-interface-attribute --network-interface-id "$(of "$h")" --groups $l; }
# short      흐름 로그에서 카드의 이름, 보낸 곳, 받는 곳, 포트, 결과만 봐요
short() { local h; for h in "$@"; do flows "$h" | awk -v h="$h" '$8 != "3306" {print h "의 카드   " $4 " > " $5 ":" $7 "   " $13}' | sort -u; done; }

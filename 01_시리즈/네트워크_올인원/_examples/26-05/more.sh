# 26-05에서 더 쓰는 짧은 이름들.  cd _examples/26-05 && . ./more.sh && up /ex/26-01/bikes.yaml /ex/26-05/services.yaml
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
ask()  { k exec -i pay -- python3 - "$@" < "$Q/../26-05/ask.py"; }        # ask bikes 30 new     정산 Pod에서 30번 불러 어느 Pod이 답했는지 세요
look() { k exec pay -- nslookup "$1.default.svc.cluster.local" | sed -n '4,$p' | grep -v '^$'; }      # look bikes    그 이름의 DNS 답
slice() { k get endpointslices -l "kubernetes.io/service-name=$1"; }      # slice bikes          서비스 뒤에 있는 주소의 목록
office() { guest sh -c 'mkdir -p /tmp/o; echo "회사 서버예요" > /tmp/o/index.html; cd /tmp/o; nohup python3 -m http.server 8000 > /dev/null 2>&1 &'; }      # 손님 컴퓨터에 서버를 하나 켜요

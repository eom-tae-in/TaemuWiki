# 26-08에서 더 쓰는 짧은 이름들.  cd _examples/26-08 && . ./more.sh && front
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-07/more.sh"
export OFF=traefik,metrics-server,servicelb,local-storage      # Gateway API의 종류(CRD)는 k3s가 넣어 줘요
W=/ex/26-08
# front    클러스터를 켜고 프록시와 앱을 올려요. 규칙은 아직 없어요
front() { up /ex/26-01/bikes.yaml $W/apps.yaml; until k get crd httproutes.gateway.networking.k8s.io > /dev/null 2>&1; do sleep 1; done
  k label namespace default shop=yes > /dev/null; k apply -f $W/controller.yaml > /dev/null; k -n front rollout status deploy/traefik > /dev/null
  until [ "$(web api.example.com/)" != 000 ]; do sleep 1; done; }
# web api.example.com/bikes [curl 옵션]    클러스터 밖의 컴퓨터가 그 이름으로 불러요
web() { guest curl -s -m 5 -w '%{http_code}\n' "${@:2}" --connect-to "::172.28.89.11:30080" "http://$1"; }
# count 횟수 주소 [curl 옵션]    여러 번 불러 누가 답했는지 세요
count() { local n=$1; shift; for _ in $(seq "$n"); do web "$@"; done | grep -o '"bikes[^"]*"' | sort | uniq -c; }
# why shop    그 HTTPRoute를 프록시가 받아들였는지
why() { k get httproute "$1" -o json | node 1 jq -r '.status.parents[]?.conditions[] | "\(.type)=\(.status) \(.reason)"'; }
# cert    *.example.com의 연습용 인증서를 만들어 Gateway가 있는 이름 공간(front)에 넣어요
cert() { node 1 sh -c 'cd /tmp; openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 7 -keyout k.pem -out c.pem -subj "/CN=*.example.com" -addext "subjectAltName=DNS:*.example.com" 2> /dev/null; cat c.pem' > /tmp/c26.pem; node 1 cat /tmp/k.pem > /tmp/k26.pem
  python3 -c 'import base64,json; r=lambda f: base64.b64encode(open(f,"rb").read()).decode(); print(json.dumps({"apiVersion":"v1","kind":"Secret","type":"kubernetes.io/tls","metadata":{"name":"example-com","namespace":"front"},"data":{"tls.crt":r("/tmp/c26.pem"),"tls.key":r("/tmp/k26.pem")}}))' | k apply -f - > /dev/null; rm -f /tmp/k26.pem; }
# once 9 shop.example.com/bikes    연결 하나로 여러 번 불러 누가 답했는지 세요
once() { guest sh -c 'n=$1; u=$2; curl -s -m 5 --connect-to ::172.28.89.11:30080 $(for _ in $(seq $n); do echo http://$u; done)' sh "$@" | grep -o '"bikes[^"]*"' | sort | uniq -c; }

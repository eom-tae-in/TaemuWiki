# 25-05에서 더 쓰는 짧은 이름들.  cd _examples/25-05 && . ./more.sh && up && shop up -d
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../25-01/lib.sh"
# nginx     바깥 Docker의 nginx 이미지를 상자 안으로 옮겨요(처음 한 번)
nginx() { docker image inspect nginx:1.29 > /dev/null 2>&1 || docker pull -q nginx:1.29 > /dev/null; docker save nginx:1.29 | docker exec -i net2501 docker load -q > /dev/null; }
# shop up -d         compose.yaml로 docker compose를 돌려요.  CONF=./nginx-resolver.conf shop up -d   nginx의 설정을 바꿔서
shop() { docker exec -i -e CONF="${CONF:-./nginx.conf}" net2501 docker compose --progress quiet -f /ex/25-05/compose.yaml "$@"; }
# ask shop-api-1 db api.example.com    그 컨테이너의 자리에서 이름을 물어봐요
ask() { local p n; p=$(server docker inspect -f '{{.State.Pid}}' "$1"); shift
  for n in "$@"; do echo "$n -> $(server nsenter -n -t "$p" dig @127.0.0.11 "$n" | awk '/status:/{sub(",","",$6); s=$6} /IN\tA\t/ && !/^;/{a=a" "$5} END{print s a}')"; done; }

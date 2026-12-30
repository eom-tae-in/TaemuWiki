# HTTP 실습에서 함께 쓰는 짧은 이름들.  . ./lib.sh
DC="docker compose"
U=http://api.example.com
pc() { $DC exec -T pc "$@"; }        # 내 컴퓨터(pc)에서 실행

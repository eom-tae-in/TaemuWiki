# . ../13-05/far.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-05/far.yaml"
at() { $DC exec -T pc bash -c ". /w5/look.sh; $*"; }        # 내 컴퓨터(pc)에서 look.sh의 이름들로 실행

# 한계를 하나씩만 아주 낮춰 놓고 100명이 와요. 어디가 찼는지에 따라 손님이 보는 오류가 달라요.  bash limits.sh
cd "$(dirname "$0")/../17-01" && . ./lib.sh
try() { local name=$1 mode=$2 server=$3 client=$4; two; docker rm -f soclab socmate >/dev/null
  docker run -d --init --name soclab --network socnet --ip 172.28.75.10 $server -v "$PWD/..:/ex:ro" netlab-c:1 java /ex/17-10/Gate.java $mode >/dev/null; sleep 2
  echo "== $name"
  eval docker run --rm --init --name socmate --network socnet --ip 172.28.75.20 $client -v "$PWD/..:/ex:ro" netlab-c:1 java /ex/17-10/Knock.java 172.28.75.10 100
  docker logs soclab 2>&1 | grep 서버: ; }
try "넉넉함"            quick   ""                                   ""
try "받는 줄 16칸"      asleep  "--sysctl net.core.somaxconn=16"     ""
try "서버의 FD 64개"    quick   "--ulimit nofile=64:64"              ""
try "서버의 스레드 64개" threads "--pids-limit 64"                    ""
try "손님의 포트 64개"  quick   ""   "--sysctl net.ipv4.ip_local_port_range='40000 40063'"
try "손님의 FD 64개"    quick   ""                                   "--ulimit nofile=64:64"
down

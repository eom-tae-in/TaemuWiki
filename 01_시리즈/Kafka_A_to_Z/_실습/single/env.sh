# 지금 켜져 있는 실습 브로커에 붙을 준비를 해요.   source single/env.sh
_lab="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")/.." && pwd)"
export KAFKA_HOME="${KAFKA_HOME:-$_lab/.runtime/kafka_2.13-4.2.2}"
case ":$PATH:" in *":$KAFKA_HOME/bin:"*) ;; *) export PATH="$KAFKA_HOME/bin:$PATH";; esac
export KAFKA_JVM_PERFORMANCE_OPTS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1"    # 명령줄 도구가 빨리 켜지게
export LC_ALL="${LC_ALL:-C.UTF-8}"
if [ -r "$_lab/.runtime/${KF_NAME:-single}.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}.env"; BROKER_PID=$PID; export BS CTRL RUN CID BROKER_PID PROXY_IN PROXY_BS
else echo "켜진 실습 브로커가 없어요. 먼저 ./single/start.sh"; fi
[ -z "${RUN:-}" ] || export LOG_DIR=$RUN/tool-logs      # 명령줄 도구의 로그도 브로커의 폴더에 두고, 끌 때 함께 지워요
if [ -r "$_lab/.runtime/${KF_NAME:-single}-pg.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-pg.env"; export PG PG_PORT PG_NAME; fi    # db/start.sh로 켠 PostgreSQL
if [ -r "$_lab/.runtime/${KF_NAME:-single}-connect.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-connect.env"; export CONNECT CONNECT_PID; fi    # connect/start.sh로 켠 Connect
if [ -r "$_lab/.runtime/${KF_NAME:-single}-connect2.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-connect2.env"; export CONNECT2 CONNECT2_PID; fi    # 두 번째 일꾼
if [ -r "$_lab/.runtime/${KF_NAME:-single}-registry.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-registry.env"; export REGISTRY; fi    # registry/start.sh로 켠 스키마 레지스트리
if [ -r "$_lab/.runtime/${KF_NAME:-single}-redis.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-redis.env"; export REDIS REDIS_NAME; fi    # db/redis.sh로 켠 Redis (51장)
if [ -r "$_lab/.runtime/${KF_NAME:-single}-mirror.env" ]; then . "$_lab/.runtime/${KF_NAME:-single}-mirror.env"; export BS_DR DR_PID DR_RUN MIRROR_PID; fi    # mirror/start.sh로 켠 두 번째 클러스터와 MirrorMaker 2
unset _lab

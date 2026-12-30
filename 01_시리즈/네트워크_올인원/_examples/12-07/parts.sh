# . ../12-07/parts.sh   (12-01/lib.sh와 12-03/bikes.sh 다음에)
DC="$DC -f ../12-07/parts.yaml"
# head_of [curl 옵션...]: 받은 헤더에서 크기와 조각에 관한 것만 보여 줘요
head_of() { pc curl -s -o /dev/null -D - "$@" | grep -iE '^(HTTP|content-|transfer-|accept-r|etag|vary)'; }
# when_got 주소: 줄마다 요청하고 몇 초 뒤에 닿았는지 붙여요
when_got() { pc sh -c 't=$(date +%s%N); curl -sN --compressed "$0" | while IFS= read -r l; do
  n=$((($(date +%s%N)-t)/100000000)); echo "$((n/10)).$((n%10))초 $l"; done' "$1"; }
# resume 주소 파일 [끊을 곳]: 이어받기 프로그램을 실습망 안에서 돌려요. 파일은 /tmp/12-07에 남아요
resume() { mkdir -p /tmp/12-07; docker run --rm --network weblab_web --add-host api.example.com:172.28.64.20 \
  -v "$PWD/../12-07:/src:ro" -v /tmp/12-07:/out -w /out eclipse-temurin:25-jdk java /src/Resume.java "$@"; }

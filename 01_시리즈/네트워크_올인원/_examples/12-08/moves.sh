# . ../12-08/moves.sh   (12-01/lib.sh와 12-03/bikes.sh 다음에)
DC="$DC -f ../12-08/moves.yaml"
# trail [curl 옵션...]: 옮겨 다니며 받은 상태 코드와 주소, 마지막 답을 보여 줘요
trail() { pc curl -sL --max-redirs 10 -D - "$@" | tr -d '\r' | grep -E '^(HTTP|[Ll]ocation|GET|POST|PUT|DELETE)'; }
# follow: 자바의 HttpClient로 따라가 봐요
follow() { docker run --rm --network weblab_web --add-host api.example.com:172.28.64.20 \
  --add-host shop.example.com:172.28.64.20 -v "$PWD/../12-08:/src:ro" eclipse-temurin:25-jdk java /src/Follow.java; }

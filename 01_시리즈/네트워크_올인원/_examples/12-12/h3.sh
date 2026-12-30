# . ../12-12/h3.sh   (12-01/lib.sh 다음에)
. ../12-11/h2.sh                                            # certs를 함께 써요
DC="docker compose -f compose.yaml -f ../12-12/h3.yaml"
# h3 hello|wait: 손으로 만든 HTTP/3 요청을 보내요
h3() { docker run --rm --network weblab_web -v "$PWD/../12-12:/w:ro" debian:13-slim /w/h3 "$1" 172.28.64.20:443; }

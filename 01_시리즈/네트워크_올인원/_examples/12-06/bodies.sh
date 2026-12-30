# . ../12-06/bodies.sh   (12-01/lib.sh와 12-03/bikes.sh 다음에)
DC="$DC -f ../12-06/bodies.yaml"
# send 경로 [curl 옵션...]: 본문을 보내고 답과 상태 코드를 한 줄로 보여 줘요
send() { p="$1"; shift; pc curl -s "$@" -w ' [%{http_code}]\n' "$U$p"; }
# wire [curl 옵션...]: 보낸 요청의 본문을 글자 그대로 보여 줘요. pc 안에서 받아 적기만 해요
wire() { pc sh -c 'nc -l -p 9000 > /tmp/wire & sleep 0.3; curl -s -m 1 http://127.0.0.1:9000/ "$@"; tr -d "\r" < /tmp/wire' - "$@"; }

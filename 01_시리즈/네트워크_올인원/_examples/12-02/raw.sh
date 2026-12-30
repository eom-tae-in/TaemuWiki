# . ../12-02/raw.sh   (12-01/lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../12-02/raw.yaml"
# say '글자': \r\n까지 직접 쓴 요청을 프록시에 보내고, 2초 동안 받은 것을 그대로 보여 줘요
say() { { printf "$1"; sleep 2; } | pc timeout 2 nc api.example.com 80; true; }

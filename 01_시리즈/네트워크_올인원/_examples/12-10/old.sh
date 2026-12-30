# . ../12-10/old.sh   (12-01/lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../12-10/old.yaml"
# say '글자': \r\n까지 직접 쓴 요청을 보내고, 서버가 닫거나 2초가 지날 때까지 받은 것을 보여 줘요
say() { pc bash -c "exec 3<>/dev/tcp/api.example.com/80; printf '$1' >&3
  timeout 2 cat <&3 && echo '(서버가 닫음)' || echo '(2초 뒤에도 열려 있음)'"; }

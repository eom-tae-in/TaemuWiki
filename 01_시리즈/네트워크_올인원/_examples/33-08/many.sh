# 휴대전화 하나가 자기 /64 안에서 주소를 바꿔 가며(RFC 8981의 임시 주소처럼) 불러요
for i in $(seq "$1"); do a=2001:db8:1:1::$(printf %x $((4096 + i))); ip addr add $a/64 dev wan nodad 2> /dev/null
  curl -s -m 5 -o /dev/null -w '%{http_code}\n' --interface $a "http://api.example.com/limit?[1-$2]"; done > /run/many
echo "주소 $1개로 $(($1 * $2))번 부름: 통과 $(grep -c 200 /run/many), 막힘 $(grep -c 429 /run/many)"

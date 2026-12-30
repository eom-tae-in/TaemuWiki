# . ../11-06/safe.sh 로 읽어요 (_examples/11-02에서)
DC="docker compose -f compose.yaml -f slow.yaml -f ../11-06/safe.yaml"
# message udp 172.28.62.53 api.example.com: 자바로 만든 질문을 보내요
message() {
  docker run --rm --network dnslab_dns -v "$PWD/../11-06:/w:ro" \
    eclipse-temurin:25-jdk java $TRUST /w/Message.java "$@"
}
# tap 3 tls: 암호화된 리졸버의 패킷을 3초 동안 적어요.  tapped tls: 크기를 보여 줘요
tap() { $DC exec -d tap sh -c "timeout $1 tcpdump -ni eth0 -U -w /tmp/$2 host 172.28.62.100 2> /dev/null"; sleep 1; }
tapped() { $DC exec -T tap tcpdump -r "/tmp/$1" -ne ip 2> /dev/null |
  awk '{ for (i = 1; i < NF; i++) if ($i == "length") { s += $(i + 1); break } } END { print NR "개, " s "바이트" }'; }

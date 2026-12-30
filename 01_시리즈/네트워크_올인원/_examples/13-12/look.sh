# 컨테이너(pc) 안에서 불러 써요. 길에서 엿보는 사람이 되어 봐요
SERVER=172.28.69.20
t() { tshark -r "$@" 2> /dev/null; }
got() { t "$1" -Y "ip.src==$SERVER && tcp.len>0" -T fields -e tcp.len | awk '{s+=$1} END {print s "바이트"}'; }     # 서버에서 받은 양
# read_wire: 녹화한 것(/tmp/l)에서 보이는 것과 안 보이는 것을 나눠요
read_wire() {
  echo "DNS 질문   $(t /tmp/l -Y dns -T fields -e dns.qry.name | head -1)"
  echo "상대 주소  $(t /tmp/l -Y 'tcp.flags.syn==1 && tcp.flags.ack==0' -T fields -e ip.dst -e tcp.dstport | tr '\t' ':')"
  echo "SNI        $(t /tmp/l -Y tls.handshake.extensions_server_name -T fields -e tls.handshake.extensions_server_name)"
  echo "받은 양    $(got /tmp/l)"
  for w in "/result/lee.html" "session=secret-42" "다시 검사"; do
    echo "$w: $(grep -aqF -- "$w" /tmp/l && echo 보임 || echo 안 보임)"; done; }
# size 주소: 그 페이지를 받는 동안 오간 암호문의 양만 재요
size() { tcpdump -i eth0 --immediate-mode -w /tmp/s port 443 2> /dev/null & sleep .7
  curl -s "$1" > /dev/null; sleep .3; kill %1; wait 2> /dev/null; got /tmp/s; }

# pc 안에서 쓰는 짧은 이름들.  . /w5/look.sh
cd /tmp
FAR="--connect-to ::172.28.69.30:443"                    # 왕복 50ms가 걸리는 길로 가요
WEB=https://api.example.com
NAMES='BEGIN{c=split("1 ClientHello 2 ServerHello 4 NewSessionTicket 5 EndOfEarlyData 8 EncryptedExtensions 11 Certificate 12 ServerKeyExchange 13 CertificateRequest 14 ServerHelloDone 15 CertificateVerify 16 ClientKeyExchange 20 Finished",a," ");for(i=1;i<=c;i+=2)N[a[i]]=a[i+1]}'
# film 이름 curl옵션…  : 통신을 녹화하며 한 번 요청하고, 핸드셰이크에 걸린 시간을 적어요
film() { local n=$1; shift; : > "$n.log"
  tcpdump -i eth0 -U -w "$n.pcap" tcp port 443 2>/dev/null & local t=$!; sleep .7
  SSLKEYLOGFILE=$n.log curl -s $FAR -o /dev/null "$@" $WEB/price \
    -w 'TCP %{time_connect}초 | TLS까지 %{time_appconnect}초 | 첫 답 %{time_starttransfer}초\n'
  sleep .3; kill $t; wait $t 2>/dev/null; }
# say 이름 [열쇠] : 녹화에서 핸드셰이크 메시지를 차례로 적어요. 열쇠라고 적으면 암호를 풀어요
say() { local k=(); [ -n "$2" ] && k=(-o "tls.keylog_file:$1.log")
  tshark -r "$1.pcap" "${k[@]}" -Y tls -T fields -E separator='|' -e frame.time_relative -e ip.src \
    -e tls.handshake.type -e tls.handshake.length -e tls.record.content_type -e tls.record.opaque_type 2>/dev/null \
  | awk -F'|' "$NAMES"'{n=split($3,t,",");split($4,l,",");s="";for(i=1;i<=n;i++)s=s (i>1?", ":"") N[t[i]] "(" l[i] ")"
      if($5~/20/)s=s (s?", ":"") "ChangeCipherSpec"; if(s==""&&$5$6~/23/)s="암호문"
      if(s=="")s=($5~/21/)?"Alert":"암호문"; printf "%4dms %s %s\n",$1*1000,($2=="172.28.69.30"?"서버":"손님"),s}'; }

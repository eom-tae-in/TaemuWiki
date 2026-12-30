# TLS의 장애(30-21, 30-22)에서 더 쓰는 짧은 이름.  cd _examples/30-01 && . ./lib.sh && . ../30-21/more.sh && up30 && pays
pays() { docker exec net30 bash /ex/30-21/certs.sh; docker exec net30 sh -c 'cat /etc/ssl/certs/ca-certificates.crt /run/tls/root.crt > /run/tls/all.crt'; on pay nginx -c /ex/30-21/nginx.conf 2>/dev/null; }   # 결제사에 포트마다 고장이 하나씩 있는 서버를 켜요
tls()  { on app java ${JOPT:-} -Djavax.net.ssl.trustStore=/run/tls/trust.p12 -Djavax.net.ssl.trustStorePassword=changeit /ex/30-21/Tls.java "$@"; }     # tls https://pay.example.com:4431/    자바로 불러요
see_tls() { on app curl -sS -m 5 --cacert /run/tls/root.crt "$@"; }                                                                                      # 같은 것을 curl로 불러요
# soon '+15 sec'   15초 뒤에 끝나는 인증서를 만들어 파일에 둬요. nginx는 다시 읽으라고 하기 전에는 몰라요
soon() { docker exec net30 /run/tls/leaf.sh soon pay.example.com "$1"; }
show() { on app sh -c 'echo | openssl s_client -connect pay.example.com:8443 -servername pay.example.com 2>/dev/null | openssl x509 -noout -enddate -serial'; }   # 서버가 지금 내미는 인증서
# tls_old   JDK 21.0.9까지처럼 TLS_RSA_ 방식도 쓰게 하고 불러요. 까닭을 확인할 때만 써요
tls_old() { docker exec net30 sh -c "sed -n '/^jdk.tls.disabledAlgorithms/,/^\$/p' /opt/java/conf/security/java.security | sed 's/TLS_RSA_\*, //' > /run/tls/old.properties"; JOPT=-Djava.security.properties=/run/tls/old.properties tls "$@"; }

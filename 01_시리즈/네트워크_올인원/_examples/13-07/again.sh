# . ../13-07/again.sh   (13-01의 lib.sh와 13-05의 far.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-05/far.yaml -f ../13-07/again.yaml"
at()  { $DC exec -T pc bash -c ". /w5/look.sh; . /w7/back.sh; $*"; }
log() { $DC logs web --no-log-prefix | grep HTTP/ | tail -"$1"; }      # 서버의 접속 기록 끝 몇 줄
jv()  { $DC exec -T mid java -Djavax.net.ssl.trustStore=/tmp/t.p12 -Djavax.net.ssl.trustStorePassword=changeit "$@"; }
trust() { $DC exec -T mid keytool -importcert -noprompt -alias p -file /certs/root.crt -keystore /tmp/t.p12 -storepass changeit; }

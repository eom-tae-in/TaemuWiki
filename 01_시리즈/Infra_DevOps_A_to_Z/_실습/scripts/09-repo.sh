# 09장: 저장소, 인증서, 캐시. 사내 저장소 흉내(HTTPS 서버)를 띄우고 진짜 Maven으로 받아 봐요
. "$(dirname "$0")/../common.sh"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; cd "$TMP"; P=$(free_port)
jar > /dev/null; unset -f jar     # 내 로컬 저장소가 채워져 있게 해요
mkdir -p up/lab/fee; cp -r ~/.m2/repository/. up/; find up -name '_remote.repositories' -delete
openssl req -x509 -newkey rsa:2048 -nodes -days 2 -keyout ca.key -out ca.crt -subj '/CN=lab private CA' 2> /dev/null
openssl req -newkey rsa:2048 -nodes -keyout s.key -out s.csr -subj '/CN=localhost' 2> /dev/null
openssl x509 -req -in s.csr -CA ca.crt -CAkey ca.key -days 2 -out s.crt -extfile <(echo 'subjectAltName=DNS:localhost') 2> /dev/null
cat > serve.py <<'X'
import http.server, ssl, sys
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(s, *a): super().__init__(*a, directory='up')
    def log_message(s, f, *a): open('hits.log', 'a').write(f'{a[1]} {a[0].split()[1]}\n')
c = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain('s.crt', 's.key')
s = http.server.ThreadingHTTPServer(('127.0.0.1', int(sys.argv[1])), H); s.socket = c.wrap_socket(s.socket, server_side=True); s.serve_forever()
X
$PY serve.py $P > /dev/null 2>&1 & undo "kill $!"; until_ok 30 "curl -sf --cacert ca.crt https://localhost:$P/org/"
echo "<settings><mirrors><mirror><id>company</id><mirrorOf>*</mirrorOf><url>https://localhost:$P/</url></mirror></mirrors></settings>" > settings.xml
cp -r "$LAB08/demo/pom.xml" "$LAB08/demo/src" .
keytool -importcert -noprompt -alias lab -file ca.crt -keystore trust.p12 -storepass changeit > /dev/null 2>&1; T="-Djavax.net.ssl.trustStore=$TMP/trust.p12 -Djavax.net.ssl.trustStorePassword=changeit"
m() { local repo=$1; shift; : > hits.log; local t=$(date +%s%N); mvn -s settings.xml -B -ntp -Dmaven.repo.local="$TMP/$repo" "$@" > m.txt 2>&1; code=$?; sec=$(( ($(date +%s%N) - t) / 1000000000 )); n=$(grep -c '^200 .*\.\(jar\|pom\) *$' hits.log); }
#region cert
say "[사내 CA를 모르는 자바]"
say "  curl --cacert ca.crt: $(curl -s -o /dev/null -w '%{http_code}' --cacert ca.crt https://localhost:$P/org/)"
m cold compile; say "  mvn: 종료 코드 $code"; grep -m1 -oE 'PKIX path building failed.*requested target' m.txt | sed 's/: /:\n/g' | sed 's/^/  /'
say; say "[믿는 CA 목록에 넣은 뒤]"; export MAVEN_OPTS="$T"
m cold package -DskipTests; say "  빈 캐시로 빌드:     종료 코드 $code, ${sec}초, 받은 파일 ${n}개, $(du -sm cold | cut -f1)MB"
m cold package -DskipTests; say "  채워진 캐시로 빌드: 종료 코드 $code, ${sec}초, 받은 파일 ${n}개"
m empty -o package -DskipTests; say "  빈 캐시, 오프라인:  종료 코드 $code, $(grep -m1 -oE 'Cannot access company[^)]*\) in offline mode' m.txt | sed 's/ (.*)//')"
#endregion cert
publish() { local v=$1 rate=$2; mkdir -p f/$v up/lab/fee/$v; echo "package fee; public class Fee { public static int of(int m) { return 1000 + $rate * m; } }" > f/$v/Fee.java; javac -d f/$v/out f/$v/Fee.java; jar cf up/lab/fee/$v/fee-$v.jar -C f/$v/out .
  echo "<project><modelVersion>4.0.0</modelVersion><groupId>lab</groupId><artifactId>fee</artifactId><version>$v</version></project>" > up/lab/fee/$v/fee-$v.pom
  echo "<metadata><groupId>lab</groupId><artifactId>fee</artifactId><versioning><release>$v</release><versions>$(ls up/lab/fee | grep '^1' | sed 's#.*#<version>&</version>#' | tr -d '\n')</versions></versioning></metadata>" > up/lab/fee/maven-metadata.xml; }
mkdir app; cp -r src app/; sed -e 's#<dependencies>#<dependencies><dependency><groupId>lab</groupId><artifactId>fee</artifactId><version>[1.0,2.0)</version></dependency>#' pom.xml > app/pom.xml
say; say "[버전을 범위로 적은 pom.xml, 같은 소스]"; use() { rm -rf app-$1; cp -r app app-$1; mvn -s settings.xml -B -ntp -Dmaven.repo.local="$TMP/$1" -f app-$1/pom.xml package -DskipTests > $1.txt 2>&1 || tail -5 $1.txt; unzip -l app-$1/target/ride-api.jar | grep -oE 'fee-[0-9.]+jar'; }
fare() { echo 'System.out.print(fee.Fee.of(10))' | jshell -s --class-path "up/lab/fee/$1/fee-$1.jar" - 2> /dev/null; }
cp -r cold mon; cp -r cold tue
publish 1.0 100; say "  월요일의 빌드: JAR 안에 $(use mon), 10분 요금 $(fare 1.0)원"
publish 1.1 120; sed 's/\[1.0,2.0)/1.0/' -i.range app/pom.xml; cp -r cold fix; use fix > fix.out & sleep 1; mv app/pom.xml.range app/pom.xml
say "  화요일의 빌드: JAR 안에 $(use tue), 10분 요금 $(fare 1.1)원"; wait $!; say "  버전을 1.0으로 못 박은 화요일: JAR 안에 $(cat fix.out)"

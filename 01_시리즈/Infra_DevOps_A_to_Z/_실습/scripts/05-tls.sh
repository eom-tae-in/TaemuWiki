# 05장: 인증서의 이름, 기간, 체인이 틀리면 curl과 자바가 무엇이라고 하나
. "$(dirname "$0")/../common.sh"; cd "$TMP"; umask 077; export NO_PROXY="*" no_proxy="*"
#region ca
q() { openssl "$@" 2> /dev/null; }
q req -x509 -newkey rsa:2048 -nodes -days 30 -subj "/CN=lab root" -keyout root.key -out root.pem   # 뿌리: 처음부터 믿기로 한 곳
q req -newkey rsa:2048 -nodes -subj "/CN=lab middle" -keyout mid.key -out mid.csr                   # 중간: 뿌리가 보증한 곳
q x509 -req -in mid.csr -CA root.pem -CAkey root.key -CAcreateserial -days 30 -out mid.pem -extfile <(echo "basicConstraints=critical,CA:TRUE")
#endregion ca
mkdir new; touch index.txt; echo 01 > serial
cat > ca.cnf <<'I'
[ca]
default_ca = c
[c]
dir = .
database = index.txt
serial = serial
new_certs_dir = new
default_md = sha256
policy = p
copy_extensions = copy
unique_subject = no
[p]
commonName = supplied
I
day() { date -u -d "$1" +%y%m%d%H%M%SZ; }
leaf() { q req -newkey rsa:2048 -nodes -subj "/CN=$2" -addext "subjectAltName=DNS:$2" -keyout "$1.key" -out "$1.csr"      # 이름 $2의 인증서
         q ca -batch -config ca.cnf -cert mid.pem -keyfile mid.key -in "$1.csr" -out "$1.one" -notext -startdate "$(day "$3")" -enddate "$(day "$4")" || echo "못 만들었어요 $1"; cat "$1.one" mid.pem > "$1.pem"; }
leaf good ride.test '-1 day' '+20 days'; leaf name bike.test '-1 day' '+20 days'; leaf old ride.test '-40 days' '-1 day'; cp good.key alone.key; cp good.one alone.pem
{ [ "$(id -u)" = 0 ] && echo "user root;"; echo 'pid n.pid; error_log e.log; events {} http { access_log off; client_body_temp_path b; proxy_temp_path p; fastcgi_temp_path f; uwsgi_temp_path u; scgi_temp_path s;'
  for c in good name old alone; do P[${#P[@]}]=$(free_port); echo "server { listen 127.0.0.1:${P[-1]} ssl; ssl_certificate $c.pem; ssl_certificate_key $c.key; location / { return 200 '자전거가 보여요'; } }"; done; echo '}'; } > n.conf
nginx -e stderr -p "$TMP/" -c n.conf; undo 'kill $(cat n.pid)'; sleep 0.3
q pkcs12 -export -nokeys -in root.pem -jdktrustedkeyusage anyExtendedKeyUsage -caname root -passout pass:not-a-secret -out t.p12 || env -u JAVA_TOOL_OPTIONS keytool -importcert -noprompt -alias root -file root.pem -keystore t.p12 -storetype PKCS12 -storepass not-a-secret > /dev/null 2>&1
cat > Tls.java <<'J'
import java.net.URI; import java.net.http.*;
public class Tls { public static void main(String[] a) throws Exception {
    for (var port : a) try { System.out.println("✓ " + HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("https://ride.test:" + port + "/")).build(), HttpResponse.BodyHandlers.ofString()).statusCode()); }
        catch (Exception e) { Throwable r = e; while (r.getCause() != null && !(r instanceof java.security.cert.CertificateException)) r = r.getCause(); var last = r; while (last.getCause() != null) last = last.getCause(); System.out.println("✕ " + last.getMessage()); }
} }
J
echo "127.0.0.1 ride.test" > hosts
mapfile -t J < <(app_java -Djdk.net.hosts.file=hosts -Djavax.net.ssl.trustStore=t.p12 -Djavax.net.ssl.trustStorePassword=not-a-secret -Dstdout.encoding=UTF-8 Tls.java "${P[@]}")
say "[서버가 건넨 인증서]"; echo | openssl s_client -connect 127.0.0.1:${P[0]} -servername ride.test -showcerts 2> /dev/null | grep -E '^ *[0-9] s:|^ *i:' | sed 's/^ */  /'
openssl x509 -in good.one -noout -ext subjectAltName -dates | grep -v 'Subject Alt' | sed 's/^ */  /'
say; say "[네 서버에 https://ride.test로 물었어요]"; i=0
for c in "올바름" "이름이 bike.test" "어제 끝남" "중간 인증서를 빼먹음"; do
  say "$c"; say "  curl  $(curl -sS --cacert root.pem --resolve "ride.test:${P[$i]}:127.0.0.1" "https://ride.test:${P[$i]}/" -o /dev/null -w '✓ %{http_code}' 2>&1 | grep -E 'curl|✓' | head -1 | sed -E 's/curl: \(([0-9]+)\) (SSL[^:]*: )?/✕ (\1) /' | cut -c1-76)"; say "  자바  ${J[$i]}"; i=$((i+1)); done
say; say "[확인을 끄면(-k)]"; say "어제 끝난 인증서에 curl -k: $(curl -sk --resolve "ride.test:${P[2]}:127.0.0.1" "https://ride.test:${P[2]}/" -o /dev/null -w '%{http_code}')"

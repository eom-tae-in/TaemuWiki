# nginx 하나를 켜고(HTTP와 HTTPS), 1MB 파일을 보낼 때 부르는 시스템 콜을 세요.  bash web.sh
cd "$(dirname "$0")"; docker rm -f sendweb >/dev/null 2>&1
docker run -d --name sendweb -v "$PWD/nginx.conf:/tmp/n.conf:ro" nginx:1.29.8 sh -c '
  mkdir /shop; head -c 1000000 /dev/urandom > /shop/bike.jpg; base64 /shop/bike.jpg | head -c 1000000 > /shop/bikes.txt
  openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj /CN=localhost -keyout /etc/nginx/me.key -out /etc/nginx/me.pem 2>/dev/null
  exec nginx -c /tmp/n.conf -g "daemon off;"' >/dev/null
sleep 2
for url in http://localhost/bike.jpg https://localhost/bike.jpg http://localhost/bikes.txt; do
  docker run --rm -i --pid container:sendweb --network container:sendweb --cap-add SYS_PTRACE netlab-c:1 bash -s "$url" <<'IN'
strace -f -c -o /tmp/s -e trace=sendfile,read,pread64,write,writev -p "$(pgrep -f 'worker process')" 2>/dev/null & sleep 1
curl -sk -H "Accept-Encoding: gzip" -o /dev/null -w "$1  받은 크기 %{size_download}\n" "$1"; pkill -INT strace; wait
awk '/ (sendfile|read|pread64|write|writev)$/ {printf "   %s %s번", $NF, $4} END {print ""}' /tmp/s
IN
done
docker rm -f sendweb >/dev/null

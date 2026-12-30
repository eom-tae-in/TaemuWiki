# nginx가 파일로 된 문으로 가게를 불러요. 처음에는 권한이 없어서 502예요.  bash proxy.sh
cd "$(dirname "$0")"; docker rm -f udsshop udsweb >/dev/null 2>&1
docker run -d --init --name udsshop -v shopdoor:/run/shop -v "$PWD:/ex:ro" netlab-c:1 python3 /ex/shop.py >/dev/null
docker run -d --name udsweb -v shopdoor:/run/shop nginx:1.29.8 sh -c 'echo "server { listen 80; location / { proxy_pass http://unix:/run/shop/shop.sock:/; } }" > /etc/nginx/conf.d/default.conf; exec nginx -g "daemon off;"' >/dev/null; sleep 2
ask() { docker exec udsweb curl -s -o /dev/null -w "응답 %{http_code}\n" http://localhost/; }
ask; docker logs udsweb 2>&1 | grep -o 'connect() to.*failed ([^)]*)'
docker exec udsweb ls -l /run/shop/shop.sock; docker exec udsweb id nginx
echo "소켓 파일의 그룹을 nginx로 바꿔요"; docker exec udsweb chgrp nginx /run/shop/shop.sock; ask
docker rm -f udsshop udsweb >/dev/null; docker volume rm shopdoor >/dev/null

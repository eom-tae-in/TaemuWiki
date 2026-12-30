# 가만히 두면 1분 뒤에 끝나는 세션 둘을 만들어, 하나만 20초마다 써요.  sh idle.sh
S=http://shop:8080; t0=$(date +%s)
code() { curl -s -o /dev/null -w '%{http_code}' -b /tmp/$1 $S/me; }
for d in busy quiet; do curl -s -o /dev/null -c /tmp/$d -d username=mina -d password=mina-pw $S/login; done
for i in 1 2 3 4 5; do sleep 20; echo "$(( $(date +%s) - t0 ))초  쓰는 세션 $(code busy)"; done
echo "$(( $(date +%s) - t0 ))초  가만히 둔 세션 $(code quiet)"

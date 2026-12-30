# 28-04에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-04/more.sh
watch()  { docker exec net28 ip netns exec fw sh /ex/28-04/watch.sh "$1"; }                                  # watch ids         Suricata를 켜요 (ids, ips, ips-open, off)
shop()   { docker exec net28 sh /ex/28-04/shop.sh "$1"; }                                                    # shop tls          web의 가게를 HTTP나 HTTPS로 열어요
alerts() { sleep 1; docker exec net28 sh -c "grep -oE '\] [^][]+ \[\*\*\]' /run/ids/fast.log | sort | uniq -c"; }   # alerts            알림을 종류별로 세요
order()  { on guest python3 /ex/28-04/order.py "$@"; }                                                       # order 20          보통 손님의 주문 20번을 넣고 성공과 걸린 시간을 봐요
crash()  { docker exec net28 pkill -9 -f '^suricata'; sleep 0.5; }                                            # crash             Suricata가 갑자기 죽은 것처럼 만들어요
odd()    { on guest curl -sk -m 2 --path-as-is -w '%{http_code}\n' -o /dev/null "$1://api.example.com:443/files/../../etc/passwd"; }   # odd http          위쪽 폴더를 찾는 요청을 한 번 보내요
wrong()  { on guest sh -c "for i in \$(seq $2); do curl -sk -m 1 -o /dev/null -w '%{http_code} ' -d password=wrong\$i $1://api.example.com:443/login; done; echo"; }   # wrong http 7      비밀번호를 일곱 번 틀려요

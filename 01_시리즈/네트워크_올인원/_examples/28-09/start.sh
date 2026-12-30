# 이름 서버와 바깥의 사진 서버, 가게를 켜요.  start.sh photo | shop 한도 | front
case $1 in
  photo) pkill -f 28-09/names.py; pkill -f 'serve.py pay'; pkill -f 28-09/outside.py; sleep 0.2; echo "nameserver 10.0.10.1" > /etc/netns/app/resolv.conf
    setsid ip netns exec fw python3 /ex/28-09/names.py >/run/names.log 2>&1 & setsid ip netns exec pay python3 /ex/28-09/outside.py >/run/outside.log 2>&1 & ;;
  shop) pkill -f 'serve.py web'; pkill -f 28-09/shop.py; sleep 0.2; setsid ip netns exec web python3 /ex/28-09/shop.py $2 >/run/shop.log 2>&1 & ;;
  front) pkill -f 'serve.py web'; pkill -f 28-09/shop.py; sleep 0.2; ip netns exec web nginx -g 'pid /run/front.pid; error_log /run/front.log info;' -c /ex/28-09/front.conf & ;;
esac
sleep 0.6

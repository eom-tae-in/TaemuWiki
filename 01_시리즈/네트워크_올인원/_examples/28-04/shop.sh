# web의 443을 가게로 바꿔요.  shop.sh [tls]
pkill -f 'serve.py web'; pkill -f shop.py; sleep 0.3
[ "$1" = tls ] && openssl req -x509 -newkey rsa:2048 -nodes -days 2 -subj /CN=api.example.com -addext subjectAltName=DNS:api.example.com -keyout /run/shop.key -out /run/shop.crt 2>/dev/null && set -- /run/shop.crt /run/shop.key
[ -n "$1" ] || set --
setsid ip netns exec web python3 /ex/28-04/shop.py "$@" >/run/shop.log 2>&1 &
sleep 0.5

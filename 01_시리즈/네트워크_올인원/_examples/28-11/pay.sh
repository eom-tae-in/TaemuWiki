# 열쇠를 확인하는 결제사를 켜요
mkdir -p /run/key; pkill -f 'serve.py pay'; pkill -f 28-11/pay.py; pkill -f 28-11/fake.py; sleep 0.2
ip netns exec pay setsid python3 -B /ex/28-11/pay.py >/run/key/log 2>&1 &
sleep 0.5

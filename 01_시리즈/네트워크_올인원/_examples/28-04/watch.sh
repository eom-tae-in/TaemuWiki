# fw에서 Suricata를 켜요.  watch.sh ids | ips | ips-open | off
#   ids       지나가는 것을 옆에서 봐요        ips       줄 가운데 서서 막아요        ips-open  줄에 서되, Suricata가 멈추면 그냥 지나가게 해요
pkill -x Suricata-Main; pkill -x suricata; iptables -F FORWARD; sleep 0.5; rm -rf /run/ids; mkdir -p /run/ids; [ "$1" = off ] && exit
case $1 in ids) act=alert; how="-i public -i apps";; *) act=drop; how="-q 0"; iptables -A FORWARD -j NFQUEUE --queue-num 0 $([ "$1" = ips-open ] && echo --queue-bypass);; esac
sed "s/^ACTION/$act/" /ex/28-04/local.rules > /run/ids/my.rules
suricata -c /etc/suricata/suricata.yaml -S /run/ids/my.rules -l /run/ids -k none $how >/run/ids/out.log 2>&1 &
for i in $(seq 100); do grep -q "Engine started\|engine started" /run/ids/suricata.log 2>/dev/null && exit; sleep 0.1; done; tail -3 /run/ids/out.log; exit 1

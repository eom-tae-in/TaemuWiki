#!/bin/sh
# 컨테이너 이름에 맞는 FRR 설정으로 시작해요.
ip route del default 2>/dev/null
[ -f "/conf/$(hostname).sh" ] && . "/conf/$(hostname).sh"        # 서비스 주소를 붙이는 등의 준비
cat /conf/common.conf "/conf/$(hostname).conf" > /etc/frr/frr.conf
[ "$ROV" = on ] && sed -i 's/^!ROV //' /etc/frr/frr.conf          # 06-08: RPKI 검증을 켜요
chown frr:frr /etc/frr/frr.conf
/usr/lib/frr/frrinit.sh start
exec sleep infinity

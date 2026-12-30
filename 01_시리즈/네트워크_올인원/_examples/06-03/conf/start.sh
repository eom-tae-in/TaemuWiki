#!/bin/sh
# 라우터 이름과 MODE에 맞는 FRR 설정을 만들고 시작해요.
R=$(hostname)
ip route del default 2>/dev/null            # Docker가 넣은 기본 경로를 지워요. 길은 FRR이 정해요
{
  echo "hostname $R"
  echo "log file /tmp/frr.log"
  case "$MODE" in
    static) cat /conf/static-$R.conf ;;
    ospf|ospf-bfd)
      echo "router ospf"
      echo " ospf router-id 10.0.0.${R#r}"
      echo " network 172.28.0.0/16 area 0"        # 이 대역의 인터페이스에서 모두 OSPF를 켜요
      echo " passive-interface default"           # 이웃 라우터가 없는 쪽에는 인사하지 않아요
      for i in $(ls /sys/class/net | grep eth); do
        case "$R/$i" in r1/eth0|r4/eth0) ;; *) echo " no passive-interface $i" ;; esac
      done
      for i in $(ls /sys/class/net | grep eth); do
        case "$R/$i" in r1/eth0|r4/eth0) continue ;; esac
        printf 'interface %s\n ip ospf network point-to-point\n' "$i"      # 라우터 두 대뿐인 링크라 대표(DR)를 뽑지 않아요
        [ "$MODE" = ospf-bfd ] && echo " ip ospf bfd"
      done ;;
    rip)
      printf 'router rip\n network 172.28.0.0/16\n timers basic 5 15 10\n' ;;     # 처음 값 30 180 120은 기다리기 길어서 줄였어요
  esac
} > /etc/frr/frr.conf
chown frr:frr /etc/frr/frr.conf
/usr/lib/frr/frrinit.sh start
exec sleep infinity

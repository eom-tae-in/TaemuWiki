# 노트북(office)과 회사 입구(fw)를 IPsec(IKEv2)으로 이어요.  ike.sh
# 이 상자의 커널에는 ESP가 없어서 strongSwan의 프로그램 구현(kernel-libipsec)을 써요. 그래서 ESP가 UDP 4500에 실려요
pkill -x charon; pkill wireguard-go; sleep 0.5; umask 077; mkdir -p /srv/ike; psk=$(openssl rand -hex 24)
for h in fw office; do
  [ $h = fw ] && { me=198.51.100.2; you=203.0.113.200; mine=10.0.0.0/16; yours=10.9.0.10/32; } || { me=203.0.113.200; you=198.51.100.2; mine=10.9.0.10/32; yours=10.0.0.0/16; }
  cat > /srv/ike/$h.conf <<C
charon {
  load = random nonce aes chapoly sha1 sha2 hmac kdf curve25519 kernel-libipsec kernel-netlink socket-default vici updown
  plugins { vici { socket = unix:///srv/ike/$h.vici } }
  filelog { log { path = /srv/ike/$h.log
      default = 1
  } }
}
C
  cat > /srv/ike/$h.swan <<C
connections { shop {
    version = 2
    local_addrs = $me
    remote_addrs = $you
    proposals = chacha20poly1305-prfsha256-x25519
    local { auth = psk
      id = $me
    }
    remote { auth = psk
      id = $you
    }
    children { net { local_ts = $mine
        remote_ts = $yours
        esp_proposals = chacha20poly1305-x25519
    } }
} }
secrets { ike-1 { secret = $psk
} }
C
  # charon마다 자기 /run을 따로 갖게 해서 둘이 부딪치지 않게 해요
  setsid ip netns exec $h unshare --mount sh -c "mount -t tmpfs none /run; STRONGSWAN_CONF=/srv/ike/$h.conf exec /usr/lib/ipsec/charon" >/srv/ike/$h.out 2>&1 &
done
for i in $(seq 40); do [ -S /srv/ike/fw.vici ] && [ -S /srv/ike/office.vici ] && break; sleep 0.1; done
ip -n office addr add 10.9.0.10/32 dev lo
for h in fw office; do swanctl --load-all --file /srv/ike/$h.swan --uri unix:///srv/ike/$h.vici >>/srv/ike/$h.out 2>&1; done
swanctl --initiate --child net --uri unix:///srv/ike/office.vici 2>/dev/null | grep -E "selected|established with|completed"; cp /etc/netns/web/hosts /etc/netns/office/hosts

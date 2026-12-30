# 노트북(office)과 회사 입구(fw)를 WireGuard로 이어요.  wg.sh [노트북이 터널로 보낼 주소]    기본 10.0.0.0/16
pkill wireguard-go; sleep 0.3; umask 077; mkdir -p /run/wg; cd /run/wg; to=${1:-10.0.0.0/16}
for h in fw office; do [ -f $h.key ] || { wg genkey > $h.key; wg pubkey < $h.key > $h.pub; }; done
ip netns exec fw     wireguard-go wg-fw  >/dev/null 2>&1
ip netns exec office wireguard-go wg-lap >/dev/null 2>&1
ip netns exec fw     wg set wg-fw  listen-port 51820 private-key fw.key     peer "$(cat office.pub)" allowed-ips 10.8.0.10/32
ip netns exec office wg set wg-lap                   private-key office.key peer "$(cat fw.pub)" allowed-ips "$to" endpoint 198.51.100.2:51820
ip -n fw addr add 10.8.0.1/24 dev wg-fw; ip -n fw link set wg-fw mtu 1420 up
ip -n office addr add 10.8.0.10/24 dev wg-lap; ip -n office link set wg-lap mtu 1420 up
[ "$to" = 0.0.0.0/0 ] && { ip -n office route add 198.51.100.2 via 203.0.113.1; to="0.0.0.0/1 128.0.0.0/1"; }      # 터널 자신의 패킷은 원래 길로 보내요
cp /etc/netns/web/hosts /etc/netns/office/hosts      # 터널 안에서는 회사의 이름표(안쪽 주소)를 써요
for net in $to; do ip -n office route add $net dev wg-lap; done

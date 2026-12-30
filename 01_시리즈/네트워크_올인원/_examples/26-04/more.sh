# 26-04에서 더 쓰는 짧은 이름들.  cd _examples/26-04 && . ./more.sh && calico
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-03/more.sh"
CALICO=v3.33.1; CILIUM=1.20.6; KEEP=${TMPDIR:-/tmp}/net26; mkdir -p "$KEEP"          # 받은 설치 파일은 여기에 두고 다시 써요
# calico    Flannel 대신 Calico로 클러스터를 켜요. 봉투를 끄고(IPIP Never), 노드끼리 BGP로 길을 나누게 해요
calico() { [ -s "$KEEP/calico.yaml" ] || curl -sSfL "https://raw.githubusercontent.com/projectcalico/calico/$CALICO/manifests/calico.yaml" |
    sed -e '/CALICO_IPV4POOL_IPIP$/{n;s/Always/Never/;}' -e 's/# - name: CALICO_IPV4POOL_CIDR/- name: CALICO_IPV4POOL_CIDR/' -e 's|#   value: "192.168.0.0/16"|  value: "10.42.0.0/16"|' > "$KEEP/calico.yaml"
  FLANNEL=none CNI=$KEEP/calico.yaml up "$@"
  k -n kube-system rollout status ds/calico-node --timeout=120s > /dev/null; }      # 노드끼리 BGP가 이어질 때까지 기다려요. 그 전에는 다른 노드로 가는 길이 없어요
# cilium    Flannel과 kube-proxy 대신 Cilium으로 클러스터를 켜요. 노드 사이는 기본값대로 VXLAN으로 싸요
cilium() { [ -s "$KEEP/cilium.yaml" ] || docker run --rm alpine/helm:4.0.1 template cilium "https://helm.cilium.io/cilium-$CILIUM.tgz" -n kube-system --set operator.replicas=1 \
    --set kubeProxyReplacement=true --set k8sServiceHost=172.28.89.11 --set k8sServicePort=6443 --set ipam.operator.clusterPoolIPv4PodCIDRList=10.42.0.0/16 --set hubble.enabled=false \
    --set envoy.enabled=false --set bpf.masquerade=true --set image.useDigest=false --set operator.image.useDigest=false > "$KEEP/cilium.yaml"
  local f=$KEEP/cilium.yaml; [ -z "${ONLY_HOST:-}" ] || { sed 's/^  bpf-lb-sock: "false"$/&\n  bpf-lb-sock-hostns-only: "true"/' "$f" > "$KEEP/cilium-host.yaml"; f=$KEEP/cilium-host.yaml; }     # ONLY_HOST는 26-13에서 써요
  FLANNEL=none PROXY_OFF=true CNI=$f up "$@"; }
# look    지금 켜진 CNI가 Pod을 어떻게 이었는지 한눈에 봐요
look() { local f n; f=$(far); n=$(near)
  echo "Pod의 주소, 게이트웨이   $(in_net pay ip -o -4 addr show eth0 | awk '{print $4}')  $(in_net pay ip route | awk '/^default/ {print $3}')"
  echo "다른 노드로 가는 길      $(node 1 ip route get "$f" | head -1 | sed -E 's/ (src|uid).*//; s/^[^ ]+ //')"
  echo "TTL 같은 노드, 다른 노드 $(for a in $n $f; do in_net pay ping -c 1 "$a" | grep -o 'ttl=[0-9]*'; done | tr '\n' ' ')"
  echo "선에서 ping의 길이       $(wire 1 in_net pay ping -c 1 "$f" | grep -o 'length [0-9]*' | head -1)"
  echo "iptables의 서비스 규칙   $(node 1 iptables-save 2> /dev/null | grep -c -- '-A KUBE-SVC')줄"; }
# bar    노드 1의 iptables에서, 정산이 다른 곳으로 보내는 것을 모두 막아 보고 되돌려요
bar() { local p; p=$(ip_of pay); node 1 iptables -I FORWARD -s "$p" -j DROP; call pay "http://$(far):8080/" 2 2>&1 | head -1; echo "규칙에 걸린 패킷 $(node 1 iptables -L FORWARD -v -n 2> /dev/null | awk -v p="$p" '$8 == p && $3 == "DROP" {print $1}')개"; node 1 iptables -D FORWARD -s "$p" -j DROP; }

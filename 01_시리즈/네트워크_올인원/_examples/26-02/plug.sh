#!/bin/sh
# kubelet이 하는 일을 손으로 해 봐요: 빈 네트워크 공간(프로세스 $2의 것)에 CNI 플러그인을 불러 케이블을 이어요.  plug.sh ADD 1234
P=/var/lib/rancher/k3s/data/cni                       # 플러그인 프로그램이 있는 곳(k3s의 자리)
export CNI_COMMAND=$1 CNI_CONTAINERID=demo CNI_NETNS=/proc/$2/ns/net CNI_IFNAME=eth0 CNI_PATH=$P
echo '{"cniVersion":"1.0.0","name":"cbr0","type":"flannel","delegate":{"hairpinMode":true,"forceAddress":true,"isDefaultGateway":true}}' | $P/flannel 2> /dev/null

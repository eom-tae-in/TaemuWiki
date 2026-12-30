# 26-06에서 더 쓰는 짧은 이름들.  cd _examples/26-06 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-05/more.sh"
rules() { node 1 iptables-save -t nat 2> /dev/null; }
# chain bikes    그 서비스의 규칙을 따라가며 보여 줘요 (iptables 모드)
chain() { local all svc s; all=$(rules); svc=$(grep "default/$1 cluster IP" <<< "$all" | grep -o 'KUBE-SVC-[A-Z0-9]*' | head -1); grep "default/$1 cluster IP" <<< "$all" | grep -- '-A KUBE-SERVICES'
  grep -- "-A $svc " <<< "$all"; for s in $(grep -- "-A $svc " <<< "$all" | grep -o 'KUBE-SEP-[A-Z0-9]*'); do grep -- "-A $s " <<< "$all" | grep DNAT; done | sed -E 's/ -m comment --comment ("[^"]*"|[^ ]+)//g'; }
short() { sed -E 's/ -m comment --comment ("[^"]*"|[^ ]+)//g; s/ -m (tcp|statistic)//g'; }                 # 설명을 빼고 짧게
knock() { k exec -i pay -- python3 - "$1" "${2:-80}" "${3:-500}" < "$Q/../26-06/knock.py"; }              # knock bikes    새 연결 하나에 걸리는 시간
# counted        노드 1에 적힌 서비스의 규칙이 몇 개인지 세요 (두 모드 모두)
counted() { if node 1 nft list table ip kube-proxy > /dev/null 2>&1; then node 1 nft list map ip kube-proxy service-ips | grep -c goto; else rules | grep -c -- '-A KUBE-SERVICES -d'; fi; }
# lines          규칙이 모두 몇 줄인지 (두 모드 모두)
lines() { if node 1 nft list table ip kube-proxy > /dev/null 2>&1; then node 1 nft list table ip kube-proxy | wc -l; else rules | wc -l; fi; }
# many 1000      대여 Pod을 가리키는 서비스를 그만큼 더 만들고, 노드에 모두 적힐 때까지 기다려요
many() { python3 - "$1" <<'P' | k apply --server-side -f - > /dev/null
import json, sys
print(json.dumps({"apiVersion": "v1", "kind": "List", "items": [{"apiVersion": "v1", "kind": "Service", "metadata": {"name": f"more-{i}"}, "spec": {"selector": {"app": "bikes"}, "ports": [{"port": 80, "targetPort": 8080}]}} for i in range(int(sys.argv[1]))]}))
P
  local a=-1 b=0; until [ "$(counted)" -ge "$1" ] && [ "$a" = "$b" ]; do a=$b; sleep 3; b=$(lines); done; echo "서비스 $(counted)개, 규칙 $(lines)줄"; }

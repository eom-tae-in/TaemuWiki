# 28장: Service의 종류마다 이름이 무엇을 돌려주고 어디서 닿나. 노드에 적힌 규칙도 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=type-$$; new_ns $ns
k create deploy ride --image=busybox:1.37 --replicas=2 -- sh -c 'mkdir -p /www; echo $(hostname) > /www/who; exec httpd -f -p 8080 -h /www' > /dev/null
k apply -f - > /dev/null <<'EOF'
#region types
apiVersion: v1
kind: Service
metadata: { name: inside }                       # 아무 말 없으면 ClusterIP
spec: { selector: { app: ride }, ports: [ { port: 80, targetPort: 8080 } ] }
---
apiVersion: v1
kind: Service
metadata: { name: each }
spec: { clusterIP: None, selector: { app: ride }, ports: [ { port: 8080 } ] }          # headless
---
apiVersion: v1
kind: Service
metadata: { name: door }
spec: { type: NodePort, selector: { app: ride }, ports: [ { port: 80, targetPort: 8080 } ] }
---
apiVersion: v1
kind: Service
metadata: { name: cloud }
spec: { type: LoadBalancer, selector: { app: ride }, ports: [ { port: 80, targetPort: 8080 } ] }
---
apiVersion: v1
kind: Service
metadata: { name: alias }
spec: { type: ExternalName, externalName: db.example.internal }
#endregion types
EOF
k run client --image=busybox:1.37 -- sleep 3600 > /dev/null; k rollout status deploy/ride > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; sleep 2
c() { k exec client -- "$@" 2>&1; }; node=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' if-$CLUSTER-worker)
name() { c nslookup -type=a $1.$ns.svc.cluster.local | awk '/^Name:/{n=1} n&&/^Address/{print $2} /canonical name/{print "→ " $NF}' | sort -V | paste -sd' '; }
in_() { c wget -qO- -T 2 http://$1/who | grep -q ride && echo 닿음 || echo "안 닿음"; }
out() { [ -n "$1" ] && curl --noproxy '*' -sf -m 2 http://$node:$1/who > /dev/null && echo "$node:$1 닿음" || echo "안 닿음"; }
np() { k get svc $1 -o jsonpath='{.spec.ports[0].nodePort}'; }
{ printf '종류\t이름이 돌려준 것\t클러스터 안\t노드의 주소로\tEXTERNAL-IP\n'
  for x in ClusterIP:inside:80 headless:each:8080 NodePort:door:80 LoadBalancer:cloud:80 ExternalName:alias:80; do IFS=: read -r t s p <<< "$x"
    printf '%s\t%s\t%s\t%s\t%s\n' $t "$(name $s)" "$(in_ $s:$p)" "$(out "$(np $s)")" "$(k get svc $s --no-headers | awk '{print $4}')"; done; } | table
head_ "노드에 적힌 규칙 (inside)"
#region rules
docker exec if-$CLUSTER-worker iptables-save -t nat | grep "$ns/inside" > "$TMP/nat"
for chain in KUBE-SERVICES KUBE-SVC KUBE-SEP; do grep -- "-A $chain" "$TMP/nat" | grep -v MARK-MASQ; done |
  sed -E 's/ -m comment --comment "[^"]*"//; s/ -m tcp//; s/ -m statistic --mode random//; s/0{5,}//; s/-p tcp //'
#endregion rules

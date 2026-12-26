# 35장: 흩어 두라고 적은 것과 안 적은 것. 한쪽 영역이 꺼지면 몇 개가 남나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=spread-$$; new_ns $ns; a=if-$CLUSTER-worker; b=if-$CLUSTER-worker2
k apply -f - > /dev/null <<EOF
{ apiVersion: v1, kind: Pod, metadata: { name: busy }, spec: { nodeSelector: { kubernetes.io/hostname: $b }, terminationGracePeriodSeconds: 0, containers: [ { name: app, image: "busybox:1.37", command: [ sleep, "600" ], resources: { requests: { cpu: 2500m, memory: 6Gi } } } ] } }
EOF
k wait pod/busy --for=condition=Ready > /dev/null
app() { { cat <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: $1 }
spec:
  replicas: 4
  selector: { matchLabels: { app: $1 } }
  template:
    metadata: { labels: { app: $1 } }
    spec:
      terminationGracePeriodSeconds: 0
$2
      containers: [ { name: app, image: busybox:1.37, command: [ sleep, "600" ], resources: { requests: { cpu: 100m, memory: 200Mi } } } ]
EOF
} | k apply -f - > /dev/null; k rollout status deploy/$1 --timeout=40s > /dev/null; }
on() { k get pod -l app=$1 -o jsonpath='{range .items[*]}{.spec.nodeName}{"\n"}{end}' | grep -cx "$2"; }
#region spread
spread='      topologySpreadConstraints:
        - topologyKey: topology.kubernetes.io/zone    # 영역마다 고르게
          maxSkew: 1                                  # 많은 곳과 적은 곳의 차이는 1까지
          whenUnsatisfiable: DoNotSchedule            # 못 지키면 안 켜요
          labelSelector: { matchLabels: { app: with } }
#endregion spread
'
app without ""; app with "$spread"
{ printf '적은 것\tzone-a\tzone-b\tzone-a가 꺼지면 남는 수\n'; for n in without with; do printf '%s\t%s\t%s\t%s\n' "$([ $n = with ] && echo '영역마다 고르게' || echo '아무것도 안 적음')" "$(on $n $a)" "$(on $n $b)" "$(on $n $b)"; done; } | table

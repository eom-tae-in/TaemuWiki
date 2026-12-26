# 27장: 켜지는 데 20초 걸리는 앱. 생존 검사만 둔 것과 시작 검사를 함께 둔 것
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=slow-$$; new_ns $ns
run='sleep 20; mkdir -p /www; echo ok > /www/livez; exec httpd -f -p 8080 -h /www'
pod() { cat <<EOF
apiVersion: v1
kind: Pod
metadata: { name: $1 }
spec:
  terminationGracePeriodSeconds: 2
  containers:
    - name: app
      image: busybox:1.37
      command: [sh, -c, "$run"]
$2
---
EOF
}
#region probes
live='
      livenessProbe:                               # 3초마다, 세 번 틀리면 다시 켜요
        httpGet: { path: /livez, port: 8080 }
        periodSeconds: 3
        failureThreshold: 3'
start='
      startupProbe:                                # 60초까지는 기다려 줘요
        httpGet: { path: /livez, port: 8080 }
        periodSeconds: 3
        failureThreshold: 20'
#endregion probes
{ pod only-live "$live"; pod with-start "$live
$start"; } | k apply -f - > /dev/null
{ printf '지난 시간\t생존 검사만\t시작 검사도 함께\n'
  for t in 15 30 45 60; do sleep 15; printf '%s초\t%s\t%s\n' $t $(for p in only-live with-start; do k get pod $p -o jsonpath='{.status.containerStatuses[0].restartCount}번_다시_켜짐,_준비={.status.containerStatuses[0].ready} '; done); done; } | sed 's/_/ /g; s/준비=true/요청 받음/g; s/준비=false/아직/g' | table

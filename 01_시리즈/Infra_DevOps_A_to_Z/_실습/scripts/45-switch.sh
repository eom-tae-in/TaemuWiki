# 45장: 블루·그린. 두 벌을 켜 두고 문만 돌려요. 이미 이어진 연결은 어디로 가나
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=switch-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev python:3.12-alpine
two ride-blue r1 2; two ride-green r2 2
k create service clusterip ride-api --tcp=80:8080 > /dev/null; k set selector service/ride-api app=ride-blue > /dev/null; part gateway | k apply -f - > /dev/null; part route | sed 's/api\/ /who /; s#value: /api/#value: /#; s/name: ride-api/name: ride-blue/' | k apply -f - > /dev/null
for c in blue green; do k rollout status deploy/ride-$c --timeout=120s > /dev/null; done; k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp "$LAB/scripts/inside/keep.py" client:/keep.py > /dev/null; until_ok 300 'at 80 "" /who | grep -q "^200"'
E=$(k -n envoy-gateway-system get svc -l gateway.envoyproxy.io/owning-gateway-namespace=$ns -o jsonpath='{.items[0].spec.clusterIP}')
#region switch
green() {     # Service의 라벨을 그린으로
  kubectl set selector service/ride-api app=ride-green
}
door() {      # 게이트웨이의 규칙을 그린으로
  kubectl patch httproute ride --type=json -p '[{ "op": "replace",
    "path": "/spec/rules/0/backendRefs/0/name", "value": "ride-green" }]'
}
#endregion switch
late() { $PY - "$1" "$T0" <<'EOF'
import sys
L = [l.split() for l in open(sys.argv[1])]; t0 = float(sys.argv[2]); old = [float(t) - t0 for t, v in L if v == 'r1' and float(t) > t0]; cut = sum(v == '끊김' for _, v in L)
print(f"{'곧바로' if not old or old[-1] < 1 else f'{old[-1]:.0f}초 뒤까지 옛 버전'}\t{cut}번")
EOF
}
{ printf '문을 돌리는 곳\t부르는 쪽의 연결\t새 버전을 받는 때\t끊김\n'
  k exec client -- python /keep.py ride-api 새로 34 > "$TMP/a" & k exec client -- python /keep.py ride-api 계속 34 > "$TMP/b" & k exec client -- sh -c "sed 's/.request(.GET., .\/who.)/.request(\"GET\", \"\/who\", headers={\"Host\": \"api.moduta.example\"})/' /keep.py > /door.py; python /door.py $E 계속 34" > "$TMP/c" &
  sleep 5; T0=$(date +%s.%N); green > /dev/null; door > /dev/null; sleep 20; k scale deploy/ride-blue --replicas=0 > /dev/null; wait
  printf 'Service의 라벨\t매번 새로\t%s\n' "$(late "$TMP/a")"; printf 'Service의 라벨\t하나를 계속\t%s\n' "$(late "$TMP/b")"; printf '게이트웨이의 규칙\t하나를 계속\t%s\n' "$(late "$TMP/c")"; } | table
say; say "(블루를 끈 때는 문을 돌리고 20초 뒤예요)"

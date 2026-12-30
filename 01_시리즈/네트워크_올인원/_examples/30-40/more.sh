# 30-40에서 더 쓰는 짧은 이름들.  cd _examples/30-40 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../26-01/lib.sh"
# ring 40    정산이 대여 서비스를 40번 불러(부를 때마다 새 연결) 결과마다 몇 번인지 세요
ring() { k exec -i pay -- python3 - "$1" <<'P'
import collections, sys, urllib.request
n = collections.Counter()
for _ in range(int(sys.argv[1])):
    try: n["됨"] += urllib.request.urlopen("http://bikes/", timeout=3).status == 200
    except Exception as e: n[str(getattr(e, "reason", e))] += 1
for what, times in n.most_common(): print(f"{times:3}번  {what}")
P
}
slice() { k get endpointslices -l kubernetes.io/service-name=bikes -o jsonpath='{range .items[*].endpoints[*]}{.addresses[0]}{"  "}{.targetRef.name}{"  ready="}{.conditions.ready}{"\n"}{end}'; }      # 서비스의 목록에 있는 Pod
report_on() { k apply -f /ex/30-40/report.yaml > /dev/null; k rollout status deploy/bikes-report > /dev/null; sleep 2; }      # 통계 배치를 배포해요
# watch_ring 20    정산이 0.25초마다 부르면서 1초마다 결과를 적어요. 바꾸는 동안 실패가 있는지 봐요
watch_ring() { k exec -i pay -- python3 - "$1" <<'P'
import sys, time, urllib.request
t0 = time.time(); row = []; sec = 0
while (now := time.time() - t0) < int(sys.argv[1]):
    try: urllib.request.urlopen("http://bikes/", timeout=2).read(); row.append("됨")
    except Exception as e: row.append("거절" if "refused" in str(e) else "실패")
    time.sleep(0.25)
    if int(time.time() - t0) > sec: print(f"{sec:3}초  " + " ".join(row), flush=True); row = []; sec = int(time.time() - t0)
P
}
fresh() { k delete deploy/bikes svc/bikes --wait=true > /dev/null; k apply -f /ex/26-01/bikes.yaml > /dev/null; k rollout status deploy/bikes > /dev/null; sleep 2; }      # 대여 서비스를 처음 모습으로
tag_pods() { k patch deploy bikes -p '{"spec":{"template":{"metadata":{"labels":{"role":"web"}},"spec":{"containers":[{"name":"app","readinessProbe":{"httpGet":{"path":"/","port":8080},"initialDelaySeconds":5,"periodSeconds":1}}]}}}}'
  k rollout status deploy/bikes | tail -n 1; }      # Pod에 role: web을 더 붙여요. 한 대씩 바뀌고, 켜지는 데 5초 걸리는 앱을 흉내 내요
narrow()   { k patch svc bikes -p '{"spec":{"selector":{"role":"web"}}}'; }                                                                          # 서비스가 role: web도 보게 해요

# 25장: 지우는 방법마다 무엇이 새로 생기고 무엇이 그대로인가
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=del-$$; new_ns $ns
k create deploy ride --image=busybox:1.37 --replicas=2 -- sh -c 'trap "exit 0" TERM; while :; do sleep 1 & wait; done' > /dev/null; k rollout status deploy/ride > /dev/null
k run alone --image=busybox:1.37 -- sleep 600 > /dev/null; k wait pod/alone --for=condition=Ready > /dev/null
pods() { k get pods -l app=ride --field-selector=status.phase=Running -o jsonpath='{range .items[*]}{.metadata.name}{"\n"}{end}' | sort; }
restarts() { k get pod "$1" -o jsonpath='{.status.containerStatuses[0].restartCount}'; }
settle() { sleep 4; k rollout status deploy/ride > /dev/null 2>&1; sleep 1; }
row() { printf '%s\t%s\t%s\t%s\n' "$@"; }
head_ "주인을 따라가면"
#region owners
owner() { k get $1 $2 -o jsonpath='{.metadata.ownerReferences[0].name}'; }
p=$(pods | head -1); rs=$(owner pod $p)
say "$p ← $rs ← Deployment $(owner rs $rs)"
say "alone ← $(owner pod alone | grep . || echo '주인 없음')"
#endregion owners
fresh() { comm -13 "$TMP/before" <(pods) | wc -l; }           # 전에 없던 이름의 수
say; { row "한 일" "새 이름의 Pod" "재시작 횟수" "까닭"
  p=$(pods | head -1); pods > "$TMP/before"; k exec $p -- sh -c 'kill 1' > /dev/null 2>&1; settle
  row "컨테이너 안의 프로세스를 끔" "$(fresh)개" "$p가 $(restarts $p)번" "kubelet이 같은 Pod에서 다시 켜요"
  pods > "$TMP/before"; k delete pod $p --wait=false > /dev/null; settle; n=$(comm -13 "$TMP/before" <(pods))
  row "Pod를 지움" "$(fresh)개" "$n가 $(restarts $n)번" "ReplicaSet이 모자란 수를 채워요"
  k delete pod alone --grace-period=1 > /dev/null; sleep 4; row "주인 없는 Pod를 지움" "$(k get pod alone --no-headers 2> /dev/null | wc -l)개" "-" "채워 줄 주인이 없어요"
  p=$(pods | head -1); pods > "$TMP/before"; k label pod $p app=mine --overwrite > /dev/null; settle
  row "Pod의 라벨을 바꿈" "$(fresh)개" "-" "하나를 더 만들어요 (옛것도 $(k get pod -l app=mine --no-headers | grep -c Running)개 살아요)"
  pods > "$TMP/before"; k delete rs -l app=ride --wait=false > /dev/null; settle; row "ReplicaSet을 지움" "$(fresh)개" "-" "Deployment가 다시 만들어요"
  pods > "$TMP/before"; k delete deploy ride --cascade=orphan > /dev/null; sleep 3; row "Deployment만 지움 (orphan)" "$(fresh)개" "-" "아래 것 $(pods | wc -l)개는 남아요"
} | sed -E "s/ride-[a-z0-9]+-([a-z0-9]{5})/…\1/g" | table

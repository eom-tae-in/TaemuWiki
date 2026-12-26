#!/usr/bin/env bash
# 본문에 실은 실행 결과를 다시 만들어요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1                       1부만
#   ./record.sh 1 3                     1부와 3부
#   ONLY="scripts/02-find" ./record.sh 1   이름이 맞는 것만
# 도커와 .tools/의 명령(kubectl, kind, terraform …)이 있어야 해요. 준비 방법은 실습 안내를 보세요.
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL="${LC_ALL:-C.UTF-8}" PATH=$LAB/.tools:$PATH PY=${PY:-python3}
picked() { [ -z "${ONLY:-}" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()    { local f=$LAB/기록/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"; local t=$(date +%s)
           "$@" > "$f.raw" 2>&1; local c=$?; grep -v -E '^Picked up ' "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c, $(( $(date +%s) - t ))초)"; }
model()  { rec "models/$1" $PY "models/$1.py" "${@:2}"; }     # 계산과 모델
first_() { rec "lab08/$1" $PY "lab08/$1.py"; }
first()  { rec "lab08/$1" $PY "lab08/models/$1.py"; }         # 지시서의 기준 코드
py()     { rec "scripts/$1" $PY "scripts/$1.py" "${@:2}"; }   # 파이썬으로 쓴 실험
sh_()    { rec "scripts/$1" bash "scripts/$1.sh" "${@:2}"; }  # 여러 프로그램을 엮은 대본
want()   { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16}"

if want 1; then
  sh_ 00-first; py 00-counter; sh_ 01-identity; sh_ 02-find; sh_ 03-systemd
fi

if want 2; then
  sh_ 04-net; sh_ 05-names; sh_ 05-tls; sh_ 06-front; sh_ 07-codes
fi

if want 3; then
  sh_ 08-merge; sh_ 09-ci; sh_ 11-actuator; sh_ 11-shutdown
  sh_ 08-build & sh_ 11-memory; wait
  sh_ 09-repo; sh_ 09-order & sh_ 09-gradle; wait
  sh_ 10-config; sh_ 11-layers
fi

if want 4; then
  sh_ 12-image; sh_ 12-pid1; sh_ 12-cgroup; sh_ 13-lint
  sh_ 13-context; sh_ 13-cache
  sh_ 14-net & sh_ 14-files; wait
  sh_ 15-ready & sh_ 15-data; wait
  sh_ 15-outage
fi

if want 5; then
  sh_ 16-aws & sh_ 17-paths & model aws_zones; wait
  model aws_reach; model aws_cost; sh_ 18-target
  sh_ 18-tls & sh_ 19-versions & sh_ 19-replica; wait
fi

if want 6; then
  sh_ 20-rebuild & sh_ 20-first; sh_ 20-twice; sh_ 21-plan; sh_ 21-partial; sh_ 21-between; sh_ 21-clean
  sh_ 22-lock & sh_ 22-adopt; sh_ 22-secret; sh_ 22-envs; wait; sh_ 23-owner
fi

if want 7; then
  sh_ 24-stop
  sh_ 26-cron & sh_ 24-journey; sh_ 24-gates; model loop; sh_ 25-delete; sh_ 25-keeps; sh_ 25-stuck; sh_ 26-kinds
  sh_ 27-zoo & sh_ 27-slow; sh_ 26-twice; wait
fi
if want 8; then
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" gateway lab > /dev/null
  sh_ 30-when & sh_ 28-connect; sh_ 28-types; sh_ 28-layers; sh_ 28-names; sh_ 28-sticky; wait
  sh_ 29-steps & sh_ 29-faults; sh_ 29-cert; wait; sh_ 29-weight
  sh_ 30-hash & sh_ 30-secret; sh_ 30-volume; sh_ 30-pg; wait
  sh_ 31-probes; sh_ 31-order; sh_ 31-drain; sh_ 31-shared
fi
if want 9; then
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" metrics lab > /dev/null
  model hpa; sh_ 32-room; sh_ 32-share; sh_ 32-usage
  sh_ 33-overlay; sh_ 33-metrics; sh_ 33-hpa; sh_ 33-pool; sh_ 33-peak
  sh_ 34-why; sh_ 34-spare; sh_ 34-join; sh_ 35-taint; sh_ 35-spread; sh_ 35-region
fi
if want 10; then
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" registry lab > /dev/null
  model paths; model trust; sh_ 36-local; sh_ 36-jobs; sh_ 39-inject       # act의 컨테이너 이름이 겹치니 하나씩
  sh_ 37-candidate & sh_ 38-push & sh_ 39-late & sh_ 39-pin; wait
  sh_ 37-chain; sh_ 37-tag; sh_ 37-arch; sh_ 37-pull; sh_ 39-sbom
fi
if want 11; then
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" argocd lab > /dev/null
  sh_ 41-render & sh_ 41-silent; sh_ 41-helm; wait
  sh_ 40-when & sh_ 42-synced; sh_ 42-signals; sh_ 42-project; wait
  sh_ 43-hpa & sh_ 43-heal; sh_ 43-prune; wait; sh_ 43-hook
  sh_ 40-down                                                            # git 서버와 컨트롤러를 꺼요. 혼자 돌려야 해요
fi
if want 12; then
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" gateway lab > /dev/null; "$LAB/cluster" argocd lab > /dev/null
  model rolling; model canary; model event
  sh_ 44-roll; sh_ 44-stuck & sh_ 44-pdb; wait
  sh_ 45-canary; sh_ 45-sticky; sh_ 45-switch
  sh_ 46-expand & sh_ 47-fix; wait; sh_ 46-backfill; sh_ 46-lock
  sh_ 47-paths
fi
if want 13; then
  model sampling; model budget
  sh_ 49-math & sh_ 49-up; sh_ 50-rules; wait; sh_ 50-alert
  export KEEP=1; sh_ 48-join; sh_ 48-redact; sh_ 51-board; sh_ 51-walk; unset KEEP; OBSERVE=1 capstone/cap down > /dev/null 2>&1      # 한 번 켜서 넷이 함께 써요
fi
if want 14; then
  model rto; first_ recovery_lab
  "$LAB/cluster" up lab > /dev/null; "$LAB/cluster" secrets lab > /dev/null
  sh_ 52-rbac; sh_ 52-token & sh_ 53-traces; wait; sh_ 53-rotate; sh_ 53-external & sh_ 54-podsec; wait
  sh_ 54-tenant; sh_ 54-net; sh_ 54-quota                                # 할당량 실험은 노드를 꽉 채우니 혼자
  sh_ 55-silent; sh_ 55-pitr; sh_ 53-etcd                               # 새 클러스터를 하나 더 켜요
fi
if want 15; then
  model bill; model dora; model batch
  "$LAB/cluster" up lab > /dev/null
  sh_ 58-logs & sh_ 58-idle; wait; sh_ 56-evidence & sh_ 57-before; wait
  sh_ 57-drain; sh_ 56-drill; sh_ 59-guard                              # 시간을 재는 실험은 하나씩
fi
if want 16; then
  model ladder; model sizes; rec models/sizes-busy $PY models/sizes.py peak=1200; sh_ 60-host
  for x in up gateway metrics argocd registry secrets; do "$LAB/cluster" $x lab > /dev/null; done
  sh_ 60-stages; sh_ 63-aws
  export KEEP=1; capstone/kcap up > /dev/null; sh_ 61-blocked; sh_ 61-trail; sh_ 62-accept; sh_ 62-overlap; sh_ 62-oldcopy; sh_ 63-handover; sh_ 62-fence; capstone/kcap down > /dev/null; unset KEEP      # 한 번 켜서 일곱이 함께 써요
  sh_ 63-demo
fi

#!/usr/bin/env bash
# 본문에 실은 실행 결과를 다시 만들어요. 필요한 DB는 새로 켜고, 끝나면 지워요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh 1 3        1부와 3부
#   ONLY="java/TwoCuts" ./record.sh 1     이름이 맞는 것만
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL="${LC_ALL:-C.UTF-8}"; PY=${PY:-python3}
picked() { [ -z "${ONLY:-}" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()    { local f=$LAB/기록/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"
           "$@" > "$f.raw" 2>&1; local c=$?; grep -v -E '^Picked up ' "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c)"; }
java()   { local n=$1; shift; rec "java/${n##*.}" env RUN_BUILT=1 ./run "$n" "$@"; }     # 자바·코틀린 실험
model()  { rec "models/$1" $PY "models/$1.py" "${@:2}"; }                                # 계산과 모델
first()  { rec "standalone/$1" $PY "standalone/$1.py"; }                                 # 지시서의 기준 코드
sql()    { rec "sql/$1" ./box psql "sql/$1.sql"; }                                       # SQL 대본
shell()  { rec "scripts/$1" bash "scripts/$1.sh" "${@:2}"; }                             # 여러 프로그램을 엮은 대본
box()    { ./box down > /dev/null; ./box up "$@" > /dev/null || exit 1; }
want()   { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-1 2 3 4 5 6 7 8 9 10 11 12 13 14 15}"
trap './box down > /dev/null' EXIT
[ -n "${RUN_BUILT:-}" ] || (cd java && ./gradlew -q classpath) || exit 1

if want 1; then
  box pg
  java ch00.TwoCuts; model 01_same_log; sql 02-owner; java ch03.TraceOne
  rec standalone/pg_lab ./standalone/pg_lab.sh          # PG_BIN과 PG_JAR가 있을 때만 돌아요
fi

if want 2; then
  first estimates; model 04_burst; model 06_erlang; model 07_slo
  box pg
  java ch05.RealBytes; java ch06.PoolSize
fi

if want 3; then
  java ch10.StateWalk; java ch11.CancelTravel; model 11_chain
  box pg; java ch09.KeyRace; java ch09.KeyExpiry; java ch11.Chain; shell 08-api
  box pg; shell 09-spring
fi

if want 4; then
  java ch12.ColdStart; shell 12-edge; java ch14.HiddenPool; java ch14.BlockedLoopKt; java ch15.FanOut; model 15_tail
  PG_OPTS="-c shared_preload_libraries=pg_stat_statements" box pg redis
  java ch15.NPlusOne; java ch14.MovingBottleneck; shell 13-cart; shell 13-rolling
fi

if want 5; then
  model 19_shard
  box pg redis; java ch16.CopyLost; java ch16.OneDb; java ch17.LastBike; java ch17.LastTwo; java ch18.PageShift; shell 17-b03
  box pg; java ch18.FindRides; rec java/plan-18 cat .runtime/plan-18.txt; java ch19.Months; sql 19-wal
fi

if want 6; then
  model 20_lamport; model 23_quorum
  box pg; java ch20.Expiry; java ch20.WhichFirst; java ch20.LastWriter; java ch23.LateLeader
  shell 21-replica; shell 22-cut; shell 23-etcd         # 서버 여러 대를 스스로 켜고 꺼요
fi

if want 7; then
  first nearby; first cache_lab; java ch27.MapScreenKt
  box pg redis; java ch24.KeyShape; java ch24.Stampede; java ch25.LateWrite; java ch25.Rebuild; shell 27-map
  box postgis; java ch26.Nearby
fi

if want 8; then
  first relay
  PG_OPTS="-c wal_level=logical" box pg redis kafka
  java ch28.FourChannels; java ch28.Waiting; java ch29.DualWrite; java ch29.LateCommit; java ch29.ReadTheLog; java ch30.AtOnce; java ch31.Ledger
  shell 29-relay; shell 30-grant; shell 31-rebuild
fi

if want 9; then
  first lock_model; java ch32.Device; java ch33.Lease; java ch34.Follow
  PG_OPTS="-c max_prepared_transactions=10" box pg
  java ch33.SendOrCancel; java ch33.Heartbeat; java ch34.Saga; java ch35.EveryMinute; java ch35.Resume
  shell 32-device; shell 34-two-phase
fi

if want 10; then
  first pressure; model 37_storm; java ch36.Deadline; java ch36.Drip; java ch37.Layers; java ch37.Breaker; java ch38.Windows; java ch39.Queue
  box pg redis; java ch36.CancelKt; java ch38.SharedBucket; java ch38.Bulkhead; shell 38-gate
fi
if want 11; then
  model 40_connections; model 43_late; java ch40.Ways; java ch40.Rejoin; java ch40.SlowClient; java ch41.Offline; java ch42.Check
  box pg redis s3; java ch41.Stages; java ch41.Consent; java ch42.Signed; java ch42.Refused; java ch42.Orphan; java ch42.Through; java ch43.Words; java ch43.Swap; java ch43.Feed; java ch43.Rank
fi
if want 12; then
  model 44_burn; java ch44.Merge; java ch44.Labels; java ch45.Rotate; java ch46.Loads; shell 44-burn
  box pg redis; java ch45.Leaks; shell 44-silent; shell 44-trail; shell 45-border; shell 46-steps; shell 47-reopen
  shell 47-pitr; shell 47-region                        # 서버 여러 대를 스스로 켜고 꺼요
fi

if want 13; then
  model 48_owners; model 48_split; model 49_pods; model 51_cost; shell 48-walls
  box pg; java ch48.TableWall; java ch48.Cells; java ch50.LockLine; java ch50.Expand; java ch50.Backfill; shell 49-start
  box pg; shell 49-pods; shell 49-borrowed
  shell 50-move                                         # 서버 두 대를 스스로 켜고 꺼요
fi

if want 14; then
  model 52_links; model 53_gate; model 54_feed; model 55_load; java ch55.ShedKt; java ch52.Block; shell 52-nginx
  box pg redis s3
  java ch52.Codes; java ch52.Clicks; java ch53.Seats; java ch53.Line; java ch54.Rooms; java ch54.FeedFanout; java ch55.Photos; java ch55.Places
fi

if want 15; then
  model 59_change; TWICE="users=300000 online=36000 rides_day=180000 rides_rush=60 hit=0.8"
  model 60_sizes $TWICE; rec models/60_sizes-pool $PY models/60_sizes.py $TWICE pool=6
  box pg redis kafka
  shell 56-play; shell 57-path; shell 57-three; shell 57-unit; shell 57-handover; shell 58-restore; shell 58-stop; shell 58-look; shell 56-back; shell 56-day
  box pg
  shell 56-rules; shell 56-remove; shell 58-drill; shell 58-lane; shell 59-review
fi

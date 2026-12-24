#!/usr/bin/env bash
# 본문에 실은 실행 결과를 모두 다시 만들어요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh 1 3        1부와 3부
#   ONLY="cli/00-first" ./record.sh 1     이름이 맞는 것만
#   OUT=/tmp/다시 ./record.sh 1            기록/ 대신 다른 폴더에
#   ./record.sh v          판정 코드의 예, 장애 대응 매뉴얼의 연습, 명령어 사전
cd "$(dirname "$0")" || exit 2
LAB=$PWD; OUT=${OUT:-$LAB/기록}; export LC_ALL=C.UTF-8
clean() { grep -v -E '^Picked up |\|-WARN in Logger'; }
picked() { [ -z "$ONLY" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()   { local f=$OUT/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"; "$@" > "$f.raw" 2>&1; local c=$?; clean < "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c)"; }
cli()   { local n=$1; shift; rec "cli/$n" python3 standalone/play.py "$@" "standalone/cli/$n.redis"; }     # 뒤의 인자는 play.py의 옵션
# 대본끼리는 서버가 따로라서 넷씩 한꺼번에 돌려요. 시간을 재는 자바 실험은 하나씩 돌려요
clis()  { local k=0 n; for n in "$@"; do cli "$n" & k=$((k + 1)); [ $((k % 4)) = 0 ] && wait; done; wait; }
probe() { local n=$1; shift; rec "probe/${n#*.}" env RUN_BUILT=1 ./run probe "$n" "$@"; }
service() { local n=$1; shift; rec "service/${n##*.}" env RUN_BUILT=1 ./run service "$n" "$@"; }
spring() { local n=$1; shift; rec "spring/${n##*.}" env RUN_BUILT=1 ./run spring "$n" "$@"; }
events() { local n=$1; shift; rec "events/${n##*.}" env RUN_BUILT=1 ./run events "$n" "$@"; }
ops()   { rec "cli/$1" python3 "operations/$2.py"; }          # 운영 실습. 파이썬과 docker만 써요

want()  { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-1 2 3 4 5 6 7 8 9 10 11 12}"
build() { (cd "$1" && "$LAB/gradlew" -q classpath) 2>&1 | clean; }
[ -n "$RUN_BUILT" ] || build app/probe

if want 1; then
  clis 00-first 00-age 00-order 01-roles 02-get 03-thread ex-02 ex-03
  probe ch01.CostOfHit; probe ch01.TwoServers; probe ch02.EmptyOrMissing; probe ch03.SlowNeighbor
  peek() { local c; c=$(docker run -d --rm -p 127.0.0.1::6379 redis:8.2.13 redis-server --save "" --appendonly no); sleep 0.5
           java standalone/RespPeek.java "$(docker port "$c" 6379/tcp | head -1 | sed 's/.*://')"; docker stop -t 1 "$c" > /dev/null; }
  rec standalone/RespPeek peek
fi

if want 2; then
  clis 04-shapes 04-negative 05-shapes 05-recent 05-tie 06-geo 06-wrong 07-count ex-04 ex-05 ex-06 ex-07
  for c in ch04.TwoEditors ch05.GrowingN ch06.NearestAvailable ch07.CountVisitors; do probe $c; done
fi

if want 3; then
  clis 08-encoding 09-scan 10-ttl 10-which 10-field 11-memory 11-refuse ex-08 ex-09 ex-10 ex-11
  cli 10-lazy --server "--save --appendonly no --enable-debug-command yes"
  cli 11-script --server "--save --appendonly no --maxmemory 3mb --maxmemory-policy allkeys-lru"
  for c in ch08.SameData ch08.EmbedLimit ch09.ScanWhole ch09.BigOrSmall ch10.ExpireLate ch11.MemoryFull ch11.WhoSurvives ch11.Fragmented; do probe $c; done
fi

if want 4; then
  clis 12-pipe 13-multi 13-see 14-watch 14-empty 14-broken 15-eval 15-partial 15-guard 15-function 15-return ex-12 ex-13 ex-14 ex-15
  for c in ch12.RoundTrips ch12.CutIn ch12.LostReplies ch12.BatchSize ch13.MoveBike ch14.Retry ch14.SharedLink ch15.ByName ch15.TooLong; do probe $c; done
fi

if want 5; then
  clis ex-17 ex-18
  cli 19-track --cli -3; cli 19-bcast --cli -3
  for c in ch16.SecondWrite ch16.WhoReads ch16.Merge ch17.LateFill ch17.TwoApprovals ch17.GuardCases ch17.Rebuild ch17.Storm; do probe $c; done
  for c in ch18.Stampede ch18.LeaderFails ch18.SameMoment ch18.NoSuchStation ch18.ServeOld ch19.Levels ch19.AgeAdds ch19.Tracking; do probe $c; done
  rec standalone/LocalProbe java standalone/LocalProbe.java
fi

if want 6; then
  clis 20-stuck 20-quota 21-mark 22-lease ex-20 ex-21 ex-22
  for c in ch20.Quota40 ch20.FourWays ch21.Crash ch21.SameTime ch22.Gap ch22.Frozen ch22.LostInFailover ch23.Fence ch23.NumberGoesBack ch23.NeedLock; do probe $c; done
fi

if want 7; then
  [ -n "$RUN_BUILT" ] || build events
  clis 24-gap 24-leave 24-pattern 26-read 26-group 26-start 26-inside 27-claim 27-trim 27-keep ex-24 ex-26 ex-27
  cli 25-expired --server "--save --appendonly no --notify-keyspace-events Ex"
  for c in ch24.Resync ch24.SlowListener ch25.LateNotice ch26.ThreeWorkers; do probe $c; done
  for c in events.SeatHold events.ExpiryCharge events.SameReward events.Takeover events.StillAlive events.Poison events.Reconcile; do events $c; done
  rec events/kafka events/kafka.sh
fi

if want 8; then
  [ -n "$RUN_BUILT" ] || build app/spring
  clis ex-28
  rec spring/roundtrip app/roundtrip/run.sh
  for c in ch28.FourShapes ch28.Rolling ch28.Untrusted ch28.KotlinReadKt ch29.WhyEveryTime ch29.DefaultTraps ch29.IdleAndClear ch29.SyncTrue ch29.RedisDown ch29.Quiz; do spring $c; done
  for c in ch30.RolledBack ch30.EvictOrder ch30.RedisTransaction ch30.OutboxCrash ch30.CouponQuiz ch31.ChatQuiz ch31.Pinned ch31.OneConnection ch31.UnknownResult ch31.SilentCut ch31.CancelKt; do spring $c; done
fi

if want 9; then
  [ -n "$RUN_BUILT" ] || build app/spring
  ops 32-restart p32_restart; ops 32-kill p32_kill; ops 32-window p32_window; ops 32-rewrite p32_rewrite; ops 32-broken p32_broken
  ops 32-big p32_big; ops 32-cost p32_cost; ops 33-copy p33_copy; ops 33-rdb p33_rdb; ops 33-version p33_version
  ops 34-wait p34_wait; ops 34-two p34_two; ops 34-sync p34_sync; ops 34-empty p34_empty; ops 34-waitaof p34_waitaof
  ops ex-32 ex32_shutdown; ops ex-33 ex33_logout; ops ex-34 ex34_which
  probe ch33.RestoreCheck; probe ch34.ReadYourWrite
  for c in ch35.Failover ch35.StuckLink ch35.NoMajority ch35.OldPrimary ch35.WatcherQuiz; do spring $c; done
fi

if want 10; then
  ops 36-copy p36_copy; ops 36-down p36_down; ops 37-tag p37_tag; ops 37-skew p37_skew; ops 37-pubsub p37_pubsub
  ops 38-move p38_move; ops 39-hot p39_hot; ops 39-grow p39_grow; ops 39-big p39_big
  ops ex-36 ex36_two; ops ex-37 ex37_queue; ops ex-38 ex38_resend; ops ex-39 ex39_slices
  for c in ch36.TakeOver ch37.SplitRead ch38.CountWhileMoving ch39.HotStation; do probe $c; done
fi

if want 11; then
  ops 40-look p40_look; ops 41-count p41_count; ops 42-shapes p42_shapes
  ops 43-acl p43_acl; ops 43-change p43_change; ops 43-channel p43_channel; ops 43-backup p43_backup; ops 43-open p43_open; ops 43-tls p43_tls
  ops ex-41 ex41_window; ops ex-43 ex43_read
  for c in ch40.SlowOnes ch40.WhoWaited ch40.Fingerprint ch40.SameWindow ch40.PoolQuiz ch41.TwoFloors ch41.MapOf40 ch41.MoreMemory ch41.ThreeShapes; do probe $c; done
  for c in ch42.Chain ch42.Waste ch42.Retries ch42.Rewarm ch42.BudgetQuiz ch43.FirstWords ch43.OneAccount; do probe $c; done
fi

if want 12; then
  [ -n "$RUN_BUILT" ] || { build app/spring; build app/service; }
  for c in ch44.TileSize ch44.EightServers ch44.StockQuiz; do spring $c & done; wait             # 시계를 계산으로 돌리는 셋은 함께
  for c in ch44.OneMove ch44.ZoomOut ch44.HowFresh ch44.Budget; do spring $c; done
  for c in ch45.OneMorning ch45.LostCommit ch45.FourWorlds ch45.Rush ch45.FastNo; do spring $c; done
  for c in ch46.BothRing ch46.TwoSchedulers ch46.BadNight ch46.CatchUp ch46.Midnight; do spring $c; done
  for c in ch47.WhereItBreaks ch47.WhenItDies ch47.ManyServers ch47.TakeOut ch47.SplitMap ch47.LibraryQuiz; do spring $c; done
  rec service/demo app/service/demo.sh; rec service/tests app/service/test.sh
fi

if want v; then
  judge() { python3 verify/verify.py C04 | grep -v '^기록 ' | sed -E 's/ \([0-9]+초\).*//'; }
  rec verify/C04 judge
  rec cli/runbook python3 operations/runbook.py
  clis dict-key dict-string dict-hash dict-list dict-set dict-zset dict-count dict-stream dict-atomic dict-pubsub dict-server dict-acl
  for n in save cluster sentinel errors; do rec "cli/dict-$n" python3 operations/dict_ops.py $n & done; wait
  rec verify/dictionary python3 verify/dictionary.py
fi

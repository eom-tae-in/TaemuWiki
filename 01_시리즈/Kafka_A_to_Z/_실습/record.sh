#!/usr/bin/env bash
# 본문에 실은 실행 결과를 다시 만들어요. 부마다 새 브로커를 켜고, 끝나면 지워요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh 1 3        1부와 3부
#   ONLY="java/TwoGroups" ./record.sh 2     이름이 맞는 것만
#   OUT=/tmp/다시 ./record.sh 1             책의 기록은 두고 다른 폴더에
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL="${LC_ALL:-C.UTF-8}"
picked() { [ -z "${ONLY:-}" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()   { local f=${OUT:-$LAB/기록}/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"
          "$@" > "$f.raw" 2>&1; local c=$?; grep -v -E '^Picked up ' "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c)"; }
cli()   { rec "cli/$1" python3 cli/play.py "cli/$1.sh"; }                     # 명령줄 대본
java()  { local n=$1; shift; rec "java/${n##*.}" env RUN_BUILT=1 ./run "$n" "$@"; }   # 자바 실험
spring() { local n=$1; shift; rec "spring/${n##*.}" env RUN_BUILT=1 ./spring/run "$n" "$@"; }   # 스프링 실험
first() { local n=$1; shift; rec "first/$n" single_file "$n" "$@"; }          # 파일 하나짜리 기준 코드
single_file() { local n=$1; shift; command java -XX:TieredStopAtLevel=1 -Dstdout.encoding=UTF-8 -cp "$KAFKA_HOME/libs/*:$(tr ':' '\n' < java/build/run.path | grep sqlite)" "first/$n.java" "$@"; }
broker() { ./single/stop.sh > /dev/null; ./single/start.sh "$@" || exit 1; unset BS RUN CID PID; . single/env.sh; }   # EXTRA='설정' broker
uses()  { [ -z "${ONLY:-}" ] && return 0; local body x; body=$(declare -f "$1"); for x in $ONLY; do case "$body" in *"${x##*/}"*) return 0;; esac; done; return 1; }   # ONLY로 고른 것이 없는 줄은 브로커도 안 켜요
lane()  { uses "$3" || return 0; ( export KF_NAME=$1; [ -z "$2" ] || export EXTRA=$2; trap './connect/stop.sh > /dev/null; ./db/redis.sh stop > /dev/null; ./db/stop.sh > /dev/null; ./single/stop.sh > /dev/null' EXIT; broker > /dev/null; "$3" ) & }   # 서로 기다리지 않는 실험은 브로커를 따로 켜고 함께 돌려요
db()    { ./db/start.sh > /dev/null || exit 1; . single/env.sh; }              # 그 줄에서 쓸 PostgreSQL
redis() { ./db/redis.sh start > /dev/null || exit 1; . single/env.sh; }        # 51장에서 견줄 Redis
connect() { ./connect/start.sh > /dev/null || exit 1; . single/env.sh; }     # 그 줄에서 쓸 Kafka Connect
three() { uses "$2" || return 0; ( export KF_NAME=three; [ -z "$1" ] || export EXTRA=$1; trap 'python3 replicas/cluster.py down > /dev/null' EXIT; python3 replicas/cluster.py up > /dev/null && . single/env.sh && "$2" ) & }   # 브로커 세 대
trio()  { uses "$3" || return 0; ( export KF_NAME=$1; for x in $2; do export "${x?}"; done; trap 'python3 replicas/cluster.py down > /dev/null' EXIT; python3 replicas/cluster.py up > /dev/null && . single/env.sh && "$3" ) & }   # 이름을 따로 붙인 세 대. ROLES=split, ALONE=1 같은 것을 둘째 자리에 적어요
safe()  { uses "$3" || return 0; ( export KF_NAME=$1; [ -z "$2" ] || export EXTRA=$2; trap './db/stop.sh > /dev/null; ./single/stop.sh > /dev/null' EXIT; ./single/stop.sh > /dev/null; ./secure/start.sh > /dev/null || exit 1; unset BS RUN CID PID; . single/env.sh; "$3" ) & }   # 암호화, 로그인, 권한을 모두 켠 브로커
twins() { uses "$2" || return 0; ( export KF_NAME=$1; trap './db/stop.sh > /dev/null; ./mirror/stop.sh > /dev/null; ./single/stop.sh > /dev/null' EXIT; broker > /dev/null; NAMES=same ./mirror/start.sh > /dev/null || exit 1; . single/env.sh; "$2" ) & }   # 클러스터 둘과 MirrorMaker 2
quiet() { rec "java/${1##*.}" env RUN_BUILT=1 ./run -Dorg.slf4j.simpleLogger.defaultLogLevel=off "$@"; }      # 일부러 실패시켜서 클라이언트의 오류 로그가 많은 실험
want()  { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-1 2 3 4 5 6 7 8 9 10 11 12 13}"
trap './single/stop.sh > /dev/null' EXIT
[ -n "${RUN_BUILT:-}" ] || (cd java && ./gradlew -q classpath) || exit 1

if want 1; then
  broker
  status() { ./single/status.sh | sed '/--list/d' | head -4; . single/env.sh; ./single/status.sh | grep -q "ClusterId: *$CID" && echo "클러스터 ID가 준비할 때 뽑은 값과 같음: 예"; }
  rec cli/00-status status
  cli 00-create; cli 00-three; cli 00-read; rec cli/00-read2 python3 cli/play.py cli/00-read.sh; cli 00-end; cli 00-again
  first LedgerProbe "$BS"
  java ch01.FourWays; java ch02.OneRecord; java ch02.WhoseTime; java ch02.SameAddress; cli 02-fields
  rec docker/listeners ./docker/listeners.sh
  once() { awk '!seen[substr($0, 1, 90)]++'; }                     # 되풀이되는 경고는 한 번만
  missing() { echo "[토픽이 없을 때]"; ./run ch03.SendTo "$BS" lab06-nowhere 2>&1 | once; echo "[처음 주소에 아무도 없을 때]"; ./run ch03.SendTo 127.0.0.1:9 lab06-nowhere 2>&1 | once; }
  rec java/SendTo-missing missing
fi

if want 2; then
  quick=$'log.retention.check.interval.ms=500\nlog.initial.task.delay.ms=500\nlog.cleaner.backoff.ms=500'   # 청소를 자주 돌게
  a() { cli 04-files; java ch04.TwoGroups; java ch04.SharedName; cli 05-index; java ch05.Gaps; java ch05.Ends; java ch05.FindByTime; java ch06.LostPosition; }
  b() { java ch05.SmallerTwoWays; java ch07.MapState; java ch07.Ghost; java ch07.LedgerCompacted; }
  c() { java ch06.WhenDeleted; rec java/WhenDeleted-3s env RUN_BUILT=1 ./run ch06.WhenDeleted 3000; java ch06.OldTimestamp; java ch06.BytesPerPartition; }
  d() { java ch06.GroupExpired; }
  lane two-a "" a; lane two-b "$quick" b; lane two-c "$quick" c; lane two-d $'offsets.retention.minutes=1\noffsets.retention.check.interval.ms=1000' d
  wait
fi

if want 3; then
  a() { java ch08.WhenDone; java ch08.FiveEndings; java ch08.ExitEarly; java ch08.Forgotten; java ch09.AcksZero; java ch10.OneByOne; java ch10.BufferFull; java ch11.WhichTimeout; java ch11.RetryOrResend; java ch11.OrderSwap; java ch11.QuietlyOff; java ch11.JustCreated; }
  b() { java ch09.LeaderOnly; }
  PROXY=1 lane three-a "" a; three "" b
  wait
  c() { rec java/Tuning-rush env RUN_BUILT=1 FULL_JIT=1 ./run ch10.Tuning rush; rec java/Tuning-calm env RUN_BUILT=1 FULL_JIT=1 ./run ch10.Tuning calm; rec java/Shape env RUN_BUILT=1 FULL_JIT=1 ./run ch10.Shape; }
  lane three-c "" c; wait                                      # 시간을 재는 실험은 혼자 돌려요
fi

if want 4; then
  a() { java ch12.WhoGets; java ch12.MoreHands; java ch13.KeyBytes; java ch13.KeySpread; java ch13.GrowPartitions; java ch13.TwoServers; java ch13.HotRegion; other; }
  b() { "$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$BS" --create --topic lab06-group --partitions 3 > /dev/null 2>&1
        rec first/GroupProbe-classic single_file GroupProbe "$BS" classic; rec first/GroupProbe-consumer single_file GroupProbe "$BS" consumer
        java ch14.AssignAlone; java ch14.WhoDecides; java ch14.Leaving; }
  c() { java ch14.Moves; java ch15.Idle; java ch15.Share; }
  other() {                                                     # 파이썬 클라이언트. RDK_PY에 confluent-kafka 2.6.1을 깐 파이썬을 적어요. 없으면 건너뛰어요
    local py=${RDK_PY:-python3}; "$py" -c 'import confluent_kafka' 2> /dev/null || { echo "건너뜀 cli/13-other-client (confluent-kafka 없음)"; return; }
    "$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$BS" --create --topic lab06-other-client --partitions 3 > /dev/null 2>&1
    rec cli/13-other-client "$py" cli/13_other_client.py lab06-other-client; }
  lane four-a "" a; lane four-b "" b; lane four-c "group.share.min.record.lock.duration.ms=1000" c
  wait
fi

if want 5; then
  a() { java ch16.PollSizes; java ch16.PauseOne; java ch17.Restart; java ch17.AutoCommit; cli 17-reset; java ch19.OutOfOrder; }
  b() { java ch17.LateRetry; java ch18.LateOwner; java ch18.NeverEnding; java ch18.Frozen; }
  lane five-a "" a; PROXY=1 lane five-b "" b
  wait
  c() { java ch16.WaitForMore; java ch16.Backlog; java ch17.CommitCost; java ch18.HandOver; java ch19.InParallel; }
  lane five-c "" c; wait                                       # 시간과 건수를 재는 실험은 따로 돌려요
fi

if want 6; then
  a() { java ch20.StopAt; java ch21.Restarted; java ch22.Waiting; java ch22.LagOne; cli 22-markers; }
  b() { java ch22.LeftOpen; java ch23.Transform; java ch23.CommitLost; java ch23.Fenced; }
  c() { probe; java ch23.DbInside; java ch23.Outside; java ch23.TxCost; }
  probe() {                                                     # 기준 세 건의 토픽을 새로 만들고, 지시서의 트랜잭션 기준 코드를 돌려요
    for t in lab06-returns lab06-tx; do "$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$BS" --create --topic $t --partitions 1 --replication-factor 1 > /dev/null 2>&1; done
    printf 'A:R1|E1,200\nA:R1|E2,200\nA:R1|E1,900\n' | "$KAFKA_HOME/bin/kafka-console-producer.sh" --bootstrap-server "$BS" --topic lab06-returns --reader-property parse.key=true --reader-property 'key.separator=|' 2> /dev/null
    first TxProbe "$BS"; }
  lane six-a "" a; PROXY=1 lane six-b "transaction.abort.timed.out.transaction.cleanup.interval.ms=1000" b; lane six-c "" c
  wait
fi

if want 7; then                                                # 도커가 필요해요(PostgreSQL). CDC는 ./connect/setup.sh도 먼저 실행해요
  a() { db; java ch24.DualWrite; java ch24.TwiceAndBack; java ch24.BrokerAway; }
  b() { db; java ch25.Inbox; java ch25.TwoAtOnce; java ch25.AfterRefusal; java ch25.CommitUnknown; java ch25.BalanceDrift; java ch25.AfterCleanup
        java ch27.OldState; java ch27.Missing; java ch27.Reconcile; java ch27.Saga; }
  c() { db; java ch26.SentNotMarked; java ch26.TwoRelays; java ch26.Lease; java ch26.LateCommit; connect; java ch26.Cdc; }
  lane seven-a "" a; lane seven-b "" b; lane seven-c "" c
  wait
fi

if want 8; then                                                # 도커가 필요해요(PostgreSQL, 31장의 시험용 브로커)
  [ -n "${RUN_BUILT:-}" ] || (cd spring && ./gradlew -q classpath testClasspath) || exit 1
  probe8() { "$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$BS" --create --topic "$1" --partitions 1 > /dev/null 2>&1; }
  jars() { tr ':' '\n' < spring/build/run.path | grep -E '/(spring-(kafka|core|beans|expression|context|aop|messaging|tx)-[0-9]|micrometer-|jspecify|commons-logging)' | paste -sd:; }
  way1() { command java -XX:TieredStopAtLevel=1 -Dstdout.encoding=UTF-8 -cp "$(jars):$KAFKA_HOME/libs/*" spring-probe/src/main/java/SpringProbe.java "$BS" 2> /dev/null; }
  way2() { (cd spring-probe && ./gradlew -q dependencyInsight --dependency "$1" --configuration runtimeClasspath | head -1); }
  way2run() { way2 kafka-clients; way2 spring-kafka; (cd spring-probe && ./gradlew -q run --args="$BS" 2> /dev/null); }
  a() { probe8 lab06-spring; rec spring/SpringProbe way1; spring ch28.first.FirstApp; spring ch28.kt.KotlinFirstKt; spring ch28.ThreeWays; spring ch28.MadeForYou; spring ch28.MyOwnFactory
        spring ch28.WhichWins; spring ch28.OneProducer; spring ch28.TwoWaysToFail; spring ch28.StartsAnyway; spring ch28.GrowsByItself; rec spring/OnlyTheLibrary env RUN_BUILT=1 WITHOUT=spring-boot-kafka ./spring/run ch28.OnlyTheLibrary
        spring ch31.WaitForSendKt; spring ch31.CancelledKt; spring ch31.NullValueKt; spring ch31.SuspendOrderKt; }
  b() { db; spring ch29.SecondFails; spring ch29.WhenSaved; spring ch29.NotAcked; spring ch29.HandOff; spring ch29.OutOfOrderAck; spring ch29.WholeBatch; spring ch29.IdIsGroup; spring ch29.Hands; }
  c() { db; spring ch30.WhichManager; spring ch30.TwoCommits; spring ch30.ListenerTx; spring ch30.AfterCommitKt; spring ch30.SamePrefix; }
  d() { spring ch31.OldClock; probe8 lab06-spring; rec spring/SpringProbe-gradle way2run; }   # OldClock은 켠 지 30초 안에 시작해야 빨리 끝나요
  boot() { (cd spring && ./gradlew test --rerun --tests '*BootAppTest' 2>&1 | grep -E 'PASSED|FAILED|^BUILD' | sed 's/ in [0-9ms ]*$//'); }
  e() { rec spring/BootAppTest boot; rec spring/WhoCatches env RUN_BUILT=1 ./spring/test-matrix; rec spring/WhoCatches-strict env RUN_BUILT=1 ./spring/test-matrix strict; }
  lane eight-a "" a; lane eight-b "" b; lane eight-c "" c; lane eight-d "" d; wait
  lane eight-e "" e; wait                                      # 기다리는 시간이 정해진 시험이라 혼자 돌려요
fi

if want 9; then                                                # 도커가 필요해요(PostgreSQL, 스키마 레지스트리)
  [ -n "${RUN_BUILT:-}" ] || (cd spring && ./gradlew -q classpath) || exit 1
  a() { db; spring ch32.ThirdTime; spring ch32.Overtake; spring ch32.ThrewError; spring ch32.Herd; spring ch32.FourKindsKt; spring ch32.Swallowed; spring ch33.IntoDlt; spring ch33.ReplayTwice; }
  b() { spring ch33.DltDown; spring ch33.DltTwice; spring ch33.WhereTo; spring ch33.PingPong; spring ch34.WhatDltGot; spring ch34.BrokenKey; cli 34-peek; spring ch34.ByHand; spring ch34.WhatLeaks; spring ch34.BatchWithHole; spring ch34.WrongType; }
  c() { ./registry/start.sh > /dev/null || exit 1; . single/env.sh; spring ch35.FourCombos; spring ch35.Changes; spring ch35.RegistryTalk; spring ch35.DeployOrder; spring ch35.UpcastKt; ./registry/stop.sh > /dev/null; }
  d() { spring ch32.PoisonPill; spring ch32.ZeroWait; spring ch32.WaitTooLong; spring ch34.CannotRead; }
  lane nine-a "" a; lane nine-b "" b; lane nine-c "" c; wait
  lane nine-d "" d; wait                                       # 기다린 시간을 재는 실험은 따로 돌려요
fi

if want 10; then                                               # 도커가 필요해요(PostgreSQL). 커넥터는 connect/setup.sh로 받아 둬요
  [ -n "${RUN_BUILT:-}" ] || (cd spring && ./gradlew -q classpath) || exit 1
  a() { first StreamsProbe; java ch36.CountRides; java ch36.SumPoints; java ch36.ForgetOld; java ch36.AddTwice; java ch36.JoinKinds; java ch36.Repartition; spring ch36.StreamsAppKt; }
  b() { java ch36.StreamOrTable; }
  c() { java ch37.WhichDay; java ch37.Grace; java ch37.BadClock; java ch37.WindowKinds; java ch37.JoinInTime; java ch37.PointsThen; java ch37.QuietPartition; java ch37.AfterRestart; }
  d() { java ch38.Tasks; java ch38.Renamed; java ch38.AskStore; java ch38.FromScratch; java ch38.CrashCount; java ch38.NewProtocol; }
  e() { db; WORKER='offset.flush.interval.ms=10000' connect; java ch39.InsideTopics; java ch39.ToTable; java ch39.BadRecord; java ch39.Masked; }
  f() { db; connect; rec java/CdcOnce-off env RUN_BUILT=1 ./run ch39.CdcOnce 기본값; }
  g() { db; WORKER='exactly.once.source.support=enabled' connect; rec java/CdcOnce-on env RUN_BUILT=1 ./run ch39.CdcOnce 켬; }
  h() { WORKER=$'scheduled.rebalance.max.delay.ms=8000\nsession.timeout.ms=6000\nheartbeat.interval.ms=2000\noffset.flush.interval.ms=2000' connect; ./connect/start.sh two > /dev/null || exit 1; . single/env.sh; java ch39.WorkerGone; }
  i() { java ch38.Rebuild; java ch38.Standby; }
  quick=$'log.retention.check.interval.ms=500\nlog.initial.task.delay.ms=500\nlog.cleaner.backoff.ms=500'
  lane ten-a "" a; lane ten-b "$quick" b; lane ten-c "" c; lane ten-d "" d; wait
  lane ten-e "" e; lane ten-f "" f; lane ten-g "" g; wait
  lane ten-h "" h; wait
  lane ten-i "" i; wait                                        # 시간을 재는 실험은 따로 돌려요
fi

if want 11; then                                               # 브로커 세 대를 여러 벌 켜요. 업그레이드는 ./setup.sh upgrade로 3.8.1도 받아 둬요
  old=$LAB/.runtime/kafka_2.13-3.8.1 new=$LAB/.runtime/kafka_2.13-4.2.2; export NEW_HOME=$new OLD_HOME=$old
  probe11() { KAFKA_HOME=$new python3 replicas/replicas.py 2> /dev/null | grep -v -E '^(Bootstrap|Formatting)'; }
  a() { java ch40.WhatIsWritten; java ch40.WhoIsWho; java ch40.WrongDoor; java ch41.Epochs; java ch41.OneCopy; }
  b() { cli 40-roles; java ch40.NoMajority; }
  c() { java ch40.ThreeAlone; }
  d() { cli 40-prepare; rec cli/43-old-clients env MAVEN="${MAVEN:-https://repo1.maven.org/maven2}" ./replicas/old-clients.sh; }
  s() { db; spring ch43.StopInBatch; }
  trio el-a "" a; trio el-b ROLES=split b; trio el-c ALONE=1 c; lane el-d "" d; lane el-s "" s; wait
  e() { java ch41.ThreeEnds; java ch41.WaysOut; rec java/SlowestInIsr env RUN_BUILT=1 ./run ch41.SlowestInIsr; }
  f() { rec java/SlowestInIsr-30s env RUN_BUILT=1 ./run ch41.SlowestInIsr; }
  g() { rec java/SlowestInIsr-10s env RUN_BUILT=1 ./run ch41.SlowestInIsr; }
  trio el-e "" e; EXTRA='broker.session.timeout.ms=60000' trio el-f "" f; EXTRA=$'broker.session.timeout.ms=60000\nreplica.lag.time.max.ms=10000' trio el-g "" g; wait
  h() { java ch41.ReadNearby; }
  r() { java ch40.PartitionCost; }
  trio el-r "" r; wait                                         # 만들고 옮기는 데 걸린 시간을 재니 혼자
  EXTRA=$'broker.rack=rack-%i\nreplica.selector.class=org.apache.kafka.common.replica.RackAwareReplicaSelector' trio el-h "" h; wait      # 받기까지의 시간을 재니 혼자
  i() { java ch42.Grid; java ch42.Unclean; }
  j() { java ch42.OneDown; java ch42.WithRetries; java ch42.AfterAppend; java ch42.Truncated; }
  trio el-i ROLES=split i; trio el-j "" j; rec first/ReplicaProbe probe11; wait
  k() { java ch42.EligibleLeader; java ch43.NewDisk; }
  l() { java ch43.LeadersBack; cli 43-move; }
  m() { rec java/Racks-on env RUN_BUILT=1 ./run ch43.Racks; }
  n() { rec java/Racks-off env RUN_BUILT=1 ./run ch43.Racks; }
  trio el-k ROLES=split k; trio el-l "" l; trio el-m "" n; RACKS='room-A room-A room-B' trio el-n "" m; wait
  o() { java ch43.StopVsKill; java ch43.Rolling; java ch43.MoveReplica; }
  trio el-o "" o; wait                                         # 보내기가 멈춘 시간을 재니 혼자
  p() { rec java/Upgrade-together env RUN_BUILT=1 ./run -Dorg.slf4j.simpleLogger.defaultLogLevel=off ch43.Upgrade; }
  q() { rec java/Upgrade-split env RUN_BUILT=1 ./run -Dorg.slf4j.simpleLogger.defaultLogLevel=off ch43.Upgrade; }
  if [ -d "$old" ]; then trio el-p "KAFKA_HOME=$old STATIC=1" p; trio el-q "KAFKA_HOME=$old STATIC=1 ROLES=split" q; wait; else echo "건너뜀 Upgrade (./setup.sh upgrade)"; fi
fi

if want 12; then                                               # 도커가 필요해요(PostgreSQL)
  [ -n "${RUN_BUILT:-}" ] || (cd spring && ./gradlew -q classpath) || exit 1
  fast=$'log.retention.check.interval.ms=500\nlog.initial.task.delay.ms=500\nlog.cleaner.backoff.ms=500\nlog.segment.delete.delay.ms=500'
  a() { db; java ch44.ZeroLag; java ch44.CountOrAge; java ch44.LagIsNotCount; java ch44.GoneSilent; spring ch44.WhatSpringCountsKt; java ch45.RecordSize; java ch45.ThreeSums; java ch45.RushHour; cli 47-lost-map; }
  b() { java ch44.HealthBoard; }
  c() { java ch45.PaperVsDisk; java ch45.FanOut; }
  d() { quiet ch46.CannotGetIn; quiet ch46.LeastPrivilege; quiet ch46.SameTopic; rec java/CutOff-off env RUN_BUILT=1 ./run -Dorg.slf4j.simpleLogger.defaultLogLevel=off ch46.CutOff; rec java/Overhear-tls env RUN_BUILT=1 ./run ch46.Overhear; spring ch46.StoppedQuietly; }
  e() { rec java/CutOff-on env RUN_BUILT=1 ./run -Dorg.slf4j.simpleLogger.defaultLogLevel=off ch46.CutOff 5000; }
  f() { rec java/Overhear-plain env RUN_BUILT=1 ./run ch46.Overhear; }
  h() { rec spring/StoppedQuietly-first env RUN_BUILT=1 ./spring/run ch46.StoppedQuietly first; }   # 그룹을 한 번도 안 쓴 새 브로커여야 해요
  lane tw-a "$fast" a; trio tw-b ROLES=split b; EXTRA=$fast trio tw-c "" c; wait
  PROXY=1 safe tw-d "" d; safe tw-e connections.max.reauth.ms=5000 e; PROXY=1 lane tw-f "" f; safe tw-h "" h; wait
  g() { db; quiet ch47.NumbersDiffer; java ch47.TwoLedgers; quiet ch47.MistakesTravel; quiet ch47.Failover; }
  twins tw-g g; wait
  h() { db; java ch44.SlowDown; java ch44.HotPartition; java ch45.HonestLoad; java ch45.MorePods; rec java/OnePartition env RUN_BUILT=1 FULL_JIT=1 ./run ch45.OnePartition; }
  i() { java ch44.WhereSlow; }
  j() { java ch46.Quota; }
  lane tw-h "" h; wait; trio tw-i "" i; wait; safe tw-j "" j; wait                       # 시간과 속도를 재는 실험은 혼자 돌려요
fi

if want 13; then                                               # 도커가 필요해요(PostgreSQL, Redis)
  [ -n "${RUN_BUILT:-}" ] || (cd capstone && ./gradlew -q bootJar) || exit 1
  tests() { (cd capstone && ./gradlew --console=plain test --rerun) | grep -E 'PASSED|FAILED' | sed 's/()//'; }
  play() { rec "capstone/$1" env KF_NAME="tw-$1" PYTHONDONTWRITEBYTECODE=1 python3 capstone/scenario.py "$1"; }   # 켜고, 돌리고, 끄는 것까지 스스로 해요
  rec capstone/test tests
  play walk; play cuts; play away                                      # 통합 프로젝트는 프로그램이 열한 개라 혼자 돌려요
  a() { db; java ch48.WhoWaits; java ch48.ApproveLater; }
  b() { db; redis; java ch51.FourTools; java ch51.MoreServices; java ch51.KeepCost; }
  lane tw-a "" a; wait; lane tw-b "" b; wait                    # 시간을 재는 실험이라 하나씩 돌려요
  # 장애 대응서와 버전별 설정표. 3.8.1 배포본은 ./setup.sh upgrade로 받아요
  c() { java ops.TellApart; cli runbook; }
  lane tw-c "" c; wait
  defaults() { env java -Dstdout.encoding=UTF-8 -cp "$LAB/.runtime/kafka_2.13-$1/libs/*" first/Defaults.java; }
  for v in 3.8.1 4.2.2; do [ ! -d ".runtime/kafka_2.13-$v" ] || rec "first/Defaults-$v" defaults "$v"; done
  [ ! -d .runtime/kafka_2.13-3.8.1 ] || rec java/with-old-client java/with-old-client.sh
fi

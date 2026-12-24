#!/usr/bin/env bash
# 본문에 실은 실행 결과를 모두 다시 만들어요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh            전부
# 일부러 실패시키는 실행이 있어요. 그 기록의 마지막 줄에는 '종료 코드 1'이 적혀요.
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL=C.UTF-8
clean() { grep -v -E '^Picked up |^NOTE: '; }
# rec 이름 명령...   화면에 나온 것을 그대로 적어요
rec()  { local f=$LAB/기록/$1.txt; shift; mkdir -p "$(dirname "$f")"; "$@" 2>&1 | clean > "$f"; echo "기록 ${f#$LAB/}"; }
# recx 이름 명령...  종료 코드도 마지막 줄에 적어요
recx() { local f=$LAB/기록/$1.txt; shift; mkdir -p "$(dirname "$f")"; "$@" > "$f.raw" 2>&1; local c=$?; clean < "$f.raw" > "$f"; rm "$f.raw"; echo "종료 코드 $c" >> "$f"; echo "기록 ${f#$LAB/}"; }
show() { (cd "$LAB/unit/study-lab" && SHOW_BUILT=1 ./show "$@"); }
want() { [ $# -eq 1 ] || true; case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-1 2 3 4 5 6 7 8 9 10 11}"
(cd unit/study-lab && ./gradlew -q showPath 2>&1 | clean)

if want 1; then
  cd "$LAB/standalone"
  for m in weak red green; do recx standalone/FeeProbe-$m java FeeProbe.java $m; recx standalone/LedgerProbe-$m java LedgerProbe.java $m; done
  rec  standalone/ScopeProbe java ScopeProbe.java
  T=$(mktemp -d); cd nets
  recx standalone/nets-WrongType   javac -d "$T" WrongType.java
  recx standalone/nets-FallThrough-plain javac -d "$T" FallThrough.java
  recx standalone/nets-FallThrough javac -Xlint:all -d "$T" FallThrough.java
  recx standalone/nets-EdgeCase-javac javac -Xlint:all -d "$T" EdgeCase.java
  recx standalone/nets-EdgeCase java -cp "$T" EdgeCase
  rm -r "$T"
  recx unit/01-empty-right show study.ch01.EmptyTests
  recx unit/01-empty-wrong show study.ch01.EmptyTests -Dfee=wrong
  recx unit/01-smallest show study.ch01.SmallestTest
fi

if want 2; then
  cd "$LAB/standalone"
  for p in Boundary HalfSecond Rules Sequences Oracles; do rec standalone/$p java $p.java; done
fi

if want 3; then
  cd "$LAB/unit"
  rec unit/08-zero-8     zero/zero.sh
  rec unit/08-zero-9     env GRADLE=9.4.1 zero/zero.sh
  rec unit/08-zero-guard env GUARD=1 zero/zero.sh
  rec unit/08-mutants    zero/mutants.sh
  (cd fee-lab && ./gradlew -q clean test 2>&1 | clean)
  rec unit/08-launcher   java -Dstdout.encoding=UTF-8 -cp "fee-lab/build/classes/java/main:fee-lab/build/classes/java/test:$(cat study-lab/build/show.path)" study.tool.Show study.FeePolicyTest
  rec unit/08-xml        sed -n '2p;4,7p;12,13p' fee-lab/build/test-results/test/TEST-study.FeePolicyTest.xml
  recx unit/08-csv       show study.ch08.CsvPitfalls
  random='junit.jupiter.testmethod.order.default=org.junit.jupiter.api.MethodOrderer$Random'
  seed=junit.jupiter.execution.order.random.seed
  alone()  { for m in 처음에는_비어_있다 한_구간을_적으면_한_건이다 두_구간을_적으면_합계가_400원이다; do show "study.ch09.SharedLedgerTests#$m" | head -1; done; }
  orders() { for i in 3 7 5; do echo "시드 $i"; show study.ch09.$1 "$random" $seed=$i | grep '^[✓✕]'; done; }
  rec  unit/09-alone     alone
  recx unit/09-together  show study.ch09.SharedLedgerTests
  rec  unit/09-orders    orders SharedLedgerTests
  rec  unit/09-own       orders OwnLedgerTest
  rec  unit/09-life      show study.ch09.LifecycleTest
  T=$(mktemp -d)
  twice()  { for i in 1 2; do echo "[$i번째 실행]"; show study.ch09.ReceiptFileTests -Djava.io.tmpdir="$T"; done; }
  rec  unit/09-file      twice; rm -r "$T"
  recx unit/09-port      show study.ch09.FixedPortTests
  recx unit/09-parallel-off show study.ch09.PriceSwitchTests
  recx unit/09-parallel  show study.ch09.PriceSwitchTests junit.jupiter.execution.parallel.enabled=true junit.jupiter.execution.parallel.mode.default=concurrent
  fixed()  { for c in OwnLedgerTest ReceiptTempDirTest AnyPortTest OwnDataTest PriceLockTest; do echo "$c: $(show study.ch09.$c junit.jupiter.execution.parallel.enabled=true junit.jupiter.execution.parallel.mode.default=concurrent "$random" | tail -1)"; done; }
  rec  unit/09-fixed     fixed
  recx unit/10-message   show study.ch10.MessageTests
  recx unit/10-wide-on   show study.ch10.WideCatchTests
  recx unit/10-wide-off  show study.ch10.WideCatchTests -Drule=off
  lists()  { for l in 1,2 2,1 1,1,2 1,2,3 1; do echo "실제 [$l]: $(show study.ch10.CollectionTests -Dledger=$l | grep '^[✓✕]' | paste -sd' ')"; done; }
  rec  unit/10-lists     lists
  recx unit/10-money     show study.ch10.MoneyTests
  recx unit/10-several   show study.ch10.SeveralResultsTests
  recx unit/11-fee       show study.ch11.UsageFeeTest
  zones()  { for z in Asia/Seoul UTC; do echo "[컴퓨터의 시간대가 $z]"; show study.ch11.WallClockTests -Duser.timezone=$z; done; }
  rec  unit/11-zone      zones
  recx unit/11-seed      show study.ch11.SeedTests -Dseed=7
  rec  unit/11-virtual   show study.ch11.VirtualTimeTest
  rec  unit/11-db-clock  db-clock/db-clock.sh
fi

if want 4; then
  cd "$LAB/unit"
  modes() { local c=$1; shift; for u in "$@"; do echo "[구현 $u]"; show $c -Dunlock=$u; done; }
  recx unit/12-right     show study.ch12.UnlockTests
  recx unit/12-retry     show study.ch12.UnlockTests -Dunlock=retry
  recx unit/12-answer    show study.ch12.OnlyAnswerTests -Dunlock=retry
  recx unit/12-contract  show study.ch12.ContractTest
  recx unit/12-store     show study.approval.StoreContractTest
  recx unit/12-wrong     show study.ch12.WrongFakeTests
  rec  unit/13-verify    modes study.ch13.VerifyTests right retry helper
  rec  unit/13-inside    modes study.ch13.InsideTests right retry helper
  rec  unit/13-strict    modes study.ch13.StrictTests right wrongid
  recx unit/13-captor    show study.ch13.CaptorTests
  recx unit/13-kotlin    show study.ch13.KotlinMockTest
  recx unit/14-allinone  show study.ch14.AllInOneTests
  recx unit/14-desk      show study.ch14.ReturnDeskTest
  step() { local n; for n in 1:Red 2:Green 3:Refactor; do echo "[${n#*:}]"; show study.ch14.TddSteps -Dstep=${n%:*}; done; }
  rec  unit/14-steps     step
  each() { local c=$1 v; shift; for v in legacy tidy fixed sloppy; do echo "[구현 $v]"; show $c -Dreceipt=$v "$@"; done; }
  rec  unit/15-snapshot  each study.ch15.SnapshotTests
  rec  unit/15-policy    each study.ch15.ReceiptPolicyTests
  after() { echo "[두 줄만 고친 파일로 sloppy를 확인]"; show study.ch15.SnapshotTests -Dreceipt=sloppy -Dapproved=receipt.fixed.txt; echo "[모두 갱신한 파일로 sloppy를 확인]"; show study.ch15.SnapshotTests -Dreceipt=sloppy -Dapproved=receipt.updated-all.txt; }
  rec  unit/15-update    after
fi

# 5부부터는 도커가 필요해요. backend는 스프링 부트와 MySQL 컨테이너를 써요
bshow() { (cd "$LAB/backend" && SHOW_BUILT=1 ./show "$@"); }
bjava() { (cd "$LAB/backend" && java -cp "$(cat build/show.path)" "$@" 2>/dev/null); }
case " $PARTS " in *" 5 "*|*" 6 "*|*" 7 "*|*" 8 "*|*" 11 "*) (cd backend && ./gradlew -q showPath 2>&1 | clean);; esac
cshow() { (cd "$LAB/contract" && SHOW_BUILT=1 ./show "$@"); }
mshow() { (cd "$LAB/messaging" && SHOW_BUILT=1 ./show "$@"); }
mjava() { (cd "$LAB/messaging" && java -Dstdout.encoding=UTF-8 -cp "$(cat build/show.path)" "$@" 2>/dev/null); }
qshow() { (cd "$LAB/quality" && SHOW_BUILT=1 ./show "$@"); }
qjava() { (cd "$LAB/quality" && java -Dstdout.encoding=UTF-8 -cp "$(cat build/plain.path)" "$@" 2>/dev/null); }
ijava() { (cd "$LAB/ci" && java -Dstdout.encoding=UTF-8 -cp "build/classes/java/main:build/resources/main:$(find ~/.gradle/caches -name h2-2.4.240.jar | head -1)" "$@" 2>/dev/null); }
ljava() { (cd "$LAB/load" && java "$@"); }
cjava() { (cd "$LAB/contract" && java -Dpact_do_not_track=true -cp "$(cat build/show.path)" "$@" 2>/dev/null); }

if want 5; then
  cost() { for c in "Plain no" "SmallSpring no" "WebSlice no" "JpaSlice db" "Full db" "Port db"; do bjava bike.ch16.Cost $c | grep -E '^(MySQL|[A-Z][a-zA-Z]+ \|)'; done; }
  rec  backend/16-cost    cost
  rec  backend/16-cache   bjava bike.ch16.cache.Count A B 속성을_더함 프로필을_바꿈 대역을_하나_더 버리고_끝냄 A 필드_이름만_다름
  recx backend/17-contract bshow bike.ch17.ApiContractTest
  recx backend/17-renamed-off bshow bike.ch17.RenamedTests
  recx backend/17-renamed bshow bike.ch17.RenamedTests -Dspring.jackson.property-naming-strategy=SNAKE_CASE
  recx backend/17-kotlin  bshow bike.ch17.KotlinContractTest
  recx backend/17-direct  bshow bike.ch17.DirectCallTests
  recx backend/18-access  bshow bike.ch18.AccessTests
  recx backend/18-nothing bshow bike.ch18.RefusedLeavesNothingTest
  recx backend/19-two     bshow bike.ch19.TwoWaysTests
  recx backend/19-throws  bshow bike.ch19.PerformThrowsTest
  rec  backend/19-who     bshow bike.ch19.WhoRollsBackTests
  recx backend/19-real    bshow bike.ch19.RealHttpTest
fi

if want 6; then
  recx backend/20-when      bshow bike.ch20.WhenSqlRunsTests
  recx backend/20-mapping   bshow bike.ch20.MappingTests
  recx backend/20-duplicate bshow bike.ch20.DuplicateTests
  recx backend/21-door      bshow bike.ch21.OpenDoorTests
  recx backend/21-borrowed  bshow bike.ch21.BorrowedTransactionTests
  recx backend/21-leftover  bshow bike.ch21.LeftoverTests
  recx backend/21-inherited bshow bike.ch21.InheritedTests
  recx backend/21-c06       bshow bike.ch21.RollbackAndRetryTest
  rec  backend/22-different bjava bike.ch22.DifferentDatabases
  rec  backend/22-cost      bjava bike.ch22.ContainerCost
  recx backend/22-which     bshow bike.ch22.WhichDatabaseTests
  recx backend/22-case-old  bshow bike.ch22.KeyCaseTest -Dspring.flyway.target=2
  recx backend/22-case      bshow bike.ch22.KeyCaseTest
  recx backend/23-old       bshow bike.ch23.OldDataTests
  rec  backend/23-codes     bjava bike.ch23.OldAndNewCode
  recx backend/23-list      bshow bike.ch23.ListQueryTests
fi

if want 7; then
  (cd contract && ./gradlew -q showPath 2>&1 | clean)
  bugs()  { for b in 없음 필드_이름이_틀림 거절을_성공으로_읽음 시간_제한이_없음 끊긴_연결을_못_다룸; do echo "[$b]"; cshow study.ch24.$1 -Dbug=$b | grep '^[✓✕]'; done; }
  recx contract/24-adapter  cshow study.ch24.AdapterTests
  recx contract/24-field    cshow study.ch24.AdapterTests -Dbug=필드_이름이_틀림
  rec  contract/24-bugs     bugs AdapterTests
  rec  contract/24-loose    bugs LooseTests
  one()   { cshow study.ch24.AdapterTests -Dusual=$1 2>/dev/null | grep -q '실패 0' && echo 통과 || echo 실패; }
  busy()  { for ms in 300 10000; do echo "보통의 제한 ${ms}ms: $(for j in 1 2 3 4 5 6; do (one $ms; one $ms) & done | sort | uniq -c | awk '{printf "%s %s번 ", $2, $1}')"; done; }
  rec  contract/24-busy     busy
  recx contract/24-forget   cshow study.ch24.ForgetfulStubTests
  rec  contract/24-again    cjava study.ch24.AutoRetryProbe
  rm -rf contract/pacts
  consumers() { for c in App NextApp Settlement; do cshow study.ch25.${c}PactTest 2>/dev/null | grep '^[✓✕]' | sed "s/^/$c /"; done; }
  rec  contract/25-write    consumers
  rec  contract/25-matrix   cjava study.ch25.ContractMatrix
  brief() { "$@" 2>/dev/null | grep -E '^Verifying|has status code|has a matching body \(|^    1\.1\)|^발견'; }
  rec  contract/25-text     brief cshow study.ch25.ProviderTests -Dapi=버전을_글자로
  rec  contract/25-diff     cjava study.ch25.SpecDiff
  rec  backend/25-real      brief bshow bike.ch25.RealApiPactTests
  recx contract/26-http     cshow study.ch26.HttpUnlockTests
  recx contract/26-retry    cshow study.ch26.HttpUnlockTests -Dunlock=retry
  recx contract/26-budget   cshow study.ch26.BudgetTests
  recx unit/26-kotlin       show study.ch26.BudgetedLookupTest
  recx contract/26-late     cshow study.ch26.LateReplyTests
  recx contract/26-bike     cshow study.ch26.LateReplyTests -Dbook=bike
  recx backend/27-d01       bshow bike.ch27.RewardEventTests
  recx backend/27-event     bshow bike.ch27.RewardEventTests -Dreward=event
  recx backend/27-work      bshow bike.ch27.RewardEventTests -Dreward=work
  recx backend/27-version   bshow bike.ch27.RewardEventTests -Dversion=true
  recx backend/27-writing   bshow bike.ch27.WritingTests
  recx backend/27-renamed   bshow bike.ch27.WritingTests -Dwriter=renamed
  recx backend/27-reading   bshow bike.ch27.ReadingTests
  recx backend/27-kotlin    bshow bike.ch27.KotlinReadingTest
  rec  contract/27-jackson  cjava study.ch27.JacksonVersions
fi

if want 8; then
  (cd messaging && ./gradlew -q showPath 2>&1 | clean)
  five()  { for i in 1 2 3 4 5; do bshow bike.ch28.MeetAfterReadTests "$@" | grep '^[✓✕]'; done | sort | uniq -c | sed 's/^ *//; s/ /번 /'; }
  kt28() { for i in 1 2 3 4 5; do show study.ch28.RunTestIsOneThread | grep '^[✓✕]'; done | sort | uniq -c | sed 's/^ *//; s/ /번 /'; }
  rec  unit/28-kotlin       kt28
  rec  backend/28-luck      bshow bike.ch28.LuckTests
  recx backend/28-meet      bshow bike.ch28.MeetAfterReadTests
  recx backend/28-unchecked bshow bike.ch28.MeetAfterReadTests -Ddesk=unchecked
  rec  backend/28-five      five
  rec  backend/28-five-bad  five -Ddesk=unchecked
  recx backend/28-lock      bshow bike.ch28.LockFirstTests
  recx backend/28-pool      bshow bike.ch28.PoolTests
  recx backend/29-mysql     bshow bike.ch29.MySqlCasesTest
  recx backend/29-postgres  bshow bike.ch29.PostgresCasesTest
  recx backend/29-ok        bshow bike.ch29.TwoOkTests
  recx backend/29-once      bshow bike.ch29.TwoOkTests -Ddesk=once
  recx backend/29-query     bshow bike.ch29.InvariantTests
  rec  backend/29-servers   bjava bike.ch29.TwoServers
  recx messaging/30-right   mshow message.ch30.WaitingTests
  recx messaging/30-event   mshow message.ch30.WaitingTests -Ddesk=event
  recx messaging/30-early   mshow message.ch30.WaitingTests -Dorder=오프셋_먼저
  recx messaging/30-offset  mshow message.ch30.OffsetOrderTests
  cost30() { mjava message.ch30.WaitCost | grep -v '^위치'; }
  rec  messaging/30-cost    cost30
  recx messaging/31-restart mshow message.ch31.RestartTests
  recx messaging/31-order   mshow message.ch31.OrderTests
  recx messaging/31-latest  mshow message.ch31.OrderTests -Ddesk=latest
  recx backend/31-cache     bshow bike.ch31.LateCacheTests
  recx backend/31-delete    bshow bike.ch31.LateCacheTests -Dcache=delete
  recx backend/31-missed    bshow bike.ch31.MissedNewsTests
fi

if want 9; then
  (cd quality && ./gradlew -q showPath 2>&1 | clean; rm -f .jqwik-database)
  props()  { for f in 맞음 M1 M2 M3 M4 M5; do rm -f quality/.jqwik-database; echo "[$f]"; qshow quality.ch32.FeeProperties -Dfee=$f | awk '/^(Shrunk )?Sample/ && !v {on=1; next} /^Original Sample/{on=0; if (!v) on=1; next} /^[✓✕]/{print; if (v) print "    줄인 반례:" v; v=""; on=0; next} on && /^  (seconds|more):/{v=v " " $1 " " $2} on && v && /^$/{on=0}'; done; }
  rec  quality/32-props     props
  fresh() { rm -f quality/.jqwik-database; qshow "$@"; }
  recx quality/32-m5        fresh quality.ch32.FeeProperties -Dfee=M5
  replay() { for w in 100_000 100_000 90_000; do rm -f quality/.jqwik-database; echo "[0초부터 ${w/_/,}초까지]"; qshow quality.ch32.SeedReplay -Dmax=${w/_/} | awk '/^Shrunk Sample/{f="줄인 값"} /^Original Sample/{f="처음 걸린 값"} f && /seconds:/{print "  " f ":" $2 "초"; f=""}'; done; }
  rec  quality/32-replay    replay
  rec  quality/32-fixed-ok  qshow quality.ch32.FixedCasesTests
  recx quality/32-fixed     qshow quality.ch32.FixedCasesTests -Dfee=M5 -Dremember=5
  rec  quality/32-inputs    fresh quality.ch32.Inputs
  rec  quality/32-detect    qjava quality.ch32.Detect
  recx quality/32-book      fresh quality.ch32.BookSequences -Dremember=5
  recx quality/32-book-ok   fresh quality.ch32.BookSequences
  cov()   { (cd quality && SHOW_BUILT=1 ./cover "$@"); }
  covs()  { for t in StrongFeeTests WeakFeeTests; do echo "[$t]"; cov quality.ch33.$t study/FeePolicy; done; }
  rec  quality/33-same      covs
  rec  quality/33-refund    env LINES=1 bash -c 'cd quality && SHOW_BUILT=1 ./cover quality.ch33.RefundTests quality/ch33/Refund'
  rec  quality/33-throws    env LINES=1 bash -c 'cd quality && SHOW_BUILT=1 ./cover quality.ch33.BrokenPrinterTests quality/ch33/Refund'
  rec  quality/33-generated cov quality.ch33.GeneratedTests quality/ch33/Handmade,quality/ch33/AsRecord,quality/ch33/AsData
  gate()  { (cd quality && ./gradlew jacocoTestCoverageVerification --rerun-tasks "$@" 2>&1 | grep -E '^\[ant:jacocoReport\] Rule violated|BUILD|^> Task :jacoco'); }
  rec  quality/33-gate      gate
  rec  quality/33-gate-only gate -Ponly=study
  rec  quality/33-gate-low  gate -Pmin=0.10
  rec  quality/33-gate-each gate -Pmin=0.10 -Pby=CLASS
  rec  quality/34-hand      qjava quality.ch34.OneByOne
  rec  quality/34-strong    quality/mutate study.FeePolicy quality.ch33.StrongFeeTests
  rec  quality/34-weak      quality/mutate study.FeePolicy quality.ch33.WeakFeeTests
  rec  quality/34-counter   quality/mutate quality.ch34.Counter quality.ch34.CounterTests
  rec  quality/35-trace     qjava quality.ch35.Trace
  rec  quality/35-steady    qjava quality.ch35.Trace steady
  rec  quality/35-retry     qjava quality.ch35.RetryMath
  recx quality/35-evidence  qshow quality.ch35.EvidenceTests -Djunit.jupiter.execution.order.random.seed=1
  rec  quality/35-hidden    qshow quality.ch35.EvidenceTests -Djunit.jupiter.execution.order.random.seed=20260
  waits() { for s in 1 20260; do echo "[시드 $s]"; qshow quality.ch35.steady.WaitForWorkTests -Djunit.jupiter.execution.order.random.seed=$s; done; }
  rec  quality/35-waits     waits
  recx quality/35-before    qshow quality.ch35.QuarantineTests -Dtoday=2026-01-20
  recx quality/35-after     qshow quality.ch35.QuarantineTests -Dtoday=2026-02-01
  split() { for w in 맞음 버림 몰아주기 공짜; do rm -f quality/.jqwik-database; echo "[$w]"; qshow quality.answers.ch32.SplitTests -Dsplit=$w | grep -E '^[✓✕]'; done; }
  rec  quality/ex-32        split
  rec  quality/ex-33        cov quality.answers.LateFeeTests quality/answers/LateFee
  rec  quality/ex-34-before quality/mutate quality.answers.BusFare quality.answers.BusFareTests
  rec  quality/ex-34-after  quality/mutate quality.answers.BusFare quality.answers.BusFareEdgeTests
  rec  quality/ex-35-ko     qshow quality.answers.ReceiptTests -Duser.language=ko -Duser.country=KR
  recx quality/ex-35-de     qshow quality.answers.ReceiptTests -Duser.language=de -Duser.country=DE
fi

if want 10; then
  (cd backend && ./gradlew -q showPath 2>&1 | clean); (cd ci && ./gradlew -q classes integrationTestClasses 2>&1 | clean)
  rec  load/36-percent      ljava Percentiles.java
  rec  load/36-open         ljava OpenClosed.java
  rec  load/36-knee         ljava Knee.java
  rec  load/36-warm         bjava bike.load.WarmUp
  recx load/37-probe        java standalone/ReleaseProbe.java
  fixed() { local t; t=$(mktemp -d); sed 's/800, 201, 503/800, 201, 201/' standalone/ReleaseProbe.java > "$t/ReleaseProbe.java"; java "$t/ReleaseProbe.java"; local c=$?; rm -r "$t"; return $c; }
  recx load/37-probe-fixed  fixed
  rec  load/37-k6           bjava bike.load.K6Run
  rec  load/37-d05          ijava gate.CompareTotals
  # Gradle의 출력에서 볼 줄만 남겨요
  gr()   { (cd ci && ./gradlew "$@" --console=plain 2>&1 | grep -E '^> Task :(test|integrationTest|check|checkRequired)( |$)|^필수|^BUILD|^> No tests found' | sed -E 's/ in [0-9]+(m?s| ?m [0-9]+s).*//'); }
  # 도커 소켓을 가려서 도커가 꺼진 컴퓨터를 흉내 내요. 이 명령 안에서만 가려져요
  off()  { (cd ci && unshare -m bash -c 'mount --bind /dev/null /var/run/docker.sock; exec ./gradlew --no-daemon "$@" --console=plain 2>&1' _ "$@" | grep -E '^> Task :(test|integrationTest|check|checkRequired)( |$)|^필수|^BUILD' | sed -E 's/ in [0-9]+(m?s| ?m [0-9]+s).*//'); }
  fresh10() { rm -rf ci/build/test-results ci/build/reports; }
  both() { fresh10; echo "[check]"; "$@"; echo "[check, 필수 목록도 확인]"; "$@" -Pguard; }
  rec  ci/38-all            both gr check
  rec  ci/38-forget         both gr check -Pmistake=연결
  rec  ci/38-tag            both gr check -Pmistake=태그
  rec  ci/38-filter         gr check -Pmistake=필터
  rec  ci/38-nodocker       both off check
  sticky() { echo "[도커를 다시 켠 뒤]"; gr check -Pguard; echo "[다시 돌리라고 하면]"; gr check -Pguard --rerun-tasks; }
  rec  ci/38-sticky         sticky
  stale() { echo "[어제의 보고서가 남아 있음]"; gr check -Pmistake=연결 -Pguard; sleep 1; echo "[이번 실행의 시작 시각을 알려 줌]"; RUN_STARTED=$(date -u +%FT%TZ) gr check -Pmistake=연결 -Pguard --rerun-tasks; }
  rec  ci/38-stale          stale
  reuse() { gr test --rerun-tasks > /dev/null; echo "[바뀐 것 없이 한 번 더]"; gr test; echo "[결과 폴더를 지우고, 캐시를 켜고]"; (cd ci && ./gradlew -q clean test --build-cache > /dev/null 2>&1); gr clean test --build-cache; }
  rec  ci/38-reuse          reuse
  pipe() { (cd ci; bash -c './gradlew check -Pmistake=필터 > /dev/null 2>&1; echo "그대로: 종료 코드 $?"; ./gradlew check -Pmistake=필터 2>&1 | tee /tmp/build.log > /dev/null; echo "| tee: 종료 코드 $?"; set -o pipefail; ./gradlew check -Pmistake=필터 2>&1 | tee /tmp/build.log > /dev/null; echo "pipefail과 | tee: 종료 코드 $?"; ./gradlew check -Pmistake=필터 > /dev/null 2>&1 || true; echo "|| true: 종료 코드 $?"'; rm -f /tmp/build.log); }
  rec  ci/38-pipe           pipe
  envs() { local t; t=$(mktemp -d); cp ci/EnvPrint.java "$t"; cd "$t" || return; echo "[이 컴퓨터]"; TZ=Asia/Seoul java -Duser.language=ko -Duser.country=KR EnvPrint.java; echo "[같은 컴퓨터, 다른 설정]"; javac EnvPrint.java; LC_ALL=C TZ=America/New_York java -XX:ActiveProcessorCount=1 -Xmx512m -Dstdout.encoding=UTF-8 -Duser.language=de -Duser.country=DE EnvPrint; cd "$LAB"; rm -r "$t"; }
  rec  ci/38-env            envs
  recx ci/38-lint           docker run --rm -v "$LAB/ci/github-actions-example:/w:ro" rhysd/actionlint:1.7.12 -color=false /w/tests.yml
  clocale() { (cd ci && LC_ALL=C ./gradlew --no-daemon tasks 2>&1 | grep -v '^Picked' | sed 's#/[^ ]*/_#…/_#' | head -3); }
  rec  ci/38-c-locale       clocale
  recx ci/39-gate           ijava gate.ReleaseGate evidence/E01 evidence/E02 evidence/E03 evidence/E04 evidence/E05
  rec  load/39-smoke        bjava bike.load.Smoke
  rec  load/ex-36           ljava answers/Queue.java
  rec  load/ex-37           ljava answers/Seats.java
  rec  ci/ex-38             ijava gate.CompareRuns evidence/ex-38/어제 evidence/ex-38/오늘
  recx ci/ex-39             ijava gate.ReleaseGate evidence/ex-39
  # 앱이 꺼져 있어도 임계값은 걸려요. 결함을 잡은 것과 구분해야 해요
  down() { docker run --rm --network host -v "$LAB/load/k6:/k6:ro" -e K6_NO_USAGE_REPORT=true -e APP=http://localhost:9 grafana/k6:2.4.0 run --quiet --no-color /k6/one-bike.js 2>&1 | grep -v '^time=\|^$'; return "${PIPESTATUS[0]}"; }
  recx load/37-down         down
fi

if want 11; then
  (cd backend && ./gradlew -q showPath 2>&1 | clean); (cd ci && ./gradlew -q classes 2>&1 | clean)
  trace() { echo "[처음 쓴 표]"; ijava gate.TraceCheck plan/requirements.csv plan/first.csv ..; echo "[고친 표]"; ijava gate.TraceCheck plan/requirements.csv plan/fixed.csv ..; }
  rec  ci/40-trace          trace
  recx backend/41-journey   bshow bike.ride.JourneyTests
  recx backend/41-ledger    bshow bike.ride.FeeDeskTests
  # 결함 하나를 켜고 잡는 테스트와 못 잡는 테스트를 나란히
  round11() { for d in 정각 없음; do echo "[$d]"; bshow bike.ride.FeeRuleTests -Ddefect=$d; done; echo "[정각, 여정 테스트]"; bshow bike.ride.JourneyTests -Ddefect=정각; }
  rec  backend/42-round     round11
  run11() { for d in 실행번호 없음; do echo "[$d]"; bshow bike.ride.FeeDeskTests -Ddefect=$d; done; }
  short() { "$@" | sed -E 's/org\.opentest4j\.//; s/(ExecutionException: ).*; (Duplicate)/\1… \2/'; }
  rec  backend/42-run       short run11
  missed() { for d in 표시먼저 없음; do echo "[$d]"; bshow bike.ride.RewardMissedTests -Ddefect=$d; done; echo "[표시먼저, 여정 테스트]"; bshow bike.ride.JourneyTests -Ddefect=표시먼저; }
  rec  backend/42-missed    missed
  recx backend/42-audit     bshow bike.ride.AuditTests
  recx backend/42-key       bshow bike.ride.KeyChangeTests
  rec  backend/43-matrix    bjava bike.ride.DefectMatrix
  nolock() { for t in FeeDeskTests JourneyTests; do echo "[잠금없음, $t]"; bshow bike.ride.$t -Ddefect=잠금없음; done; }
  rec  backend/43-nolock    short nolock
  half() { java standalone/HalfTime.java 기록/backend/43-matrix.txt; }
  rec  standalone/43-half   half
  rec  ci/ex-40             ijava gate.TraceCheck plan/ex-40/requirements.csv plan/ex-40/trace.csv plan/ex-40/tests.txt
  rec  standalone/ex-41     java standalone/answers/SafePay.java
  rec  standalone/ex-42     java standalone/answers/MonthEnd.java
  coupon() { java standalone/HalfTime.java standalone/answers/coupon-matrix.txt; java standalone/HalfTime.java standalone/answers/coupon-matrix.txt 한도초과발급 같은쿠폰두번; }
  rec  standalone/ex-43     coupon
fi

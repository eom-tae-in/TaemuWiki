#!/usr/bin/env bash
# 본문에 실은 실행 결과를 다시 만들어요. 필요한 DB는 새로 켜고, 끝나면 지워요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh 1 3        1부와 3부
#   ONLY="java/FiveBalances" ./record.sh 1     이름이 맞는 것만
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL="${LC_ALL:-C.UTF-8}"; PY=${PY:-python3}
picked() { [ -z "${ONLY:-}" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()    { local f=$LAB/기록/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"
           "$@" > "$f.raw" 2>&1; local c=$?; grep -v -E '^Picked up ' "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c)"; }
java()   { local n=$1; shift; rec "java/${n##*.}" env RUN_BUILT=1 ./run "$n" "$@"; }     # 자바 실험
model()  { rec "models/$1" $PY "models/$1.py" "${@:2}"; }                                # 계산과 모델
sql()    { rec "sql/$1" ./box psql "sql/$1.sql"; }                                       # SQL 대본
shell()  { rec "scripts/$1" bash "scripts/$1.sh" "${@:2}"; }                             # 여러 프로그램을 엮은 대본
box()    { [ -n "${KEEP_BOX:-}" ] && return 0; ./box down > /dev/null; ./box up "$@" > /dev/null || exit 1; }
want()   { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-0 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16}"
[ -n "${KEEP_BOX:-}" ] || trap './box down > /dev/null' EXIT
[ -n "${RUN_BUILT:-}" ] || mvn -q -B -ntp -DskipTests process-classes || exit 1

if want 0; then      # 지시서의 기준 파일 27개
  shell lab09-first; shell lab09-verify; shell lab09-changes; shell lab09-projection; shell lab09-roles; shell lab09-suite
fi

if want 1; then
  java ch00.TwoBalances; shell 00-zones; java ch00.FiveBalances; java ch00.Midnight; shell 01-count; shell 01-spread
  model 02_cochange; java ch02.Arrows; java ch02.SharedTable; java ch03.ThreeVersions; java ch03.WhoFixedIt; java ch03.StationOnly
fi

if want 2; then
  java ch04.Requests; java ch04.Splinters; shell 04-conflict; java ch05.Substitute; java ch05.Periods; java ch05.Extras
  java ch06.Directions; shell 06-compile; java ch07.CommonId; shell 07-ripple
fi

if want 3; then
  java ch08.Available; java ch08.SameNumber; model 09_board; java ch10.OneBike; java ch11.CityCodes
fi

if want 4; then
  box pg
  java ch12.SameOrNot; java ch12.Edges; java ch13.OneBig; java ch13.TooSmall; java ch14.Transitions; java ch14.HalfWay; java ch15.Bypass; java ch15.FivePlaces
fi

if want 5; then
  java ch16.ThreeStyles; java ch16.JustList; java ch17.FourWays; java ch17.SamePromise; java ch18.Rings; java ch18.CallOrder; shell 18-batch; java ch19.Count; shell 19-peek
fi

if want 6; then
  java ch20.Doors; shell 20-rename; shell 21-maven; shell 21-gradle; shell 21-jpms; java ch22.Modules; java ch23.Untie
fi

if want 7; then
  box pg
  java ch24.WhoMayWrite; java ch24.WrongFix; java ch24.Restore; java ch25.Exposed; java ch25.MaskedForScreen; java ch25.RenameField
  java ch26.SelfCall; java ch26.Rollback; java ch26.NewOne; java ch26.HoldIt; java ch26.TwoCommits; java ch26.BeforeOutbox; java ch26.SplitCommit
  java ch27.FiveGuards; java ch27.AfterConflict; java ch27.WhichRetry; java ch27.TwoThreads
fi

if want 8; then
  java ch28.AskOrTell; java ch28.ReturnApi; shell 28-contracts; java ch29.StillOpen; java ch29.HowOld; java ch30.CityFeed; java ch31.KindsOfChange; java ch31.FourPairs; java ch31.OneStep
fi

if want 9; then
  box pg
  java ch32.ThinOrFat; java ch32.CatchUp; java ch33.Listeners; java ch33.Kill; java ch34.Stops; java ch34.ManyRelays; java ch34.LastSeen; java ch34.Poison; java ch34.ReadTheLog; java ch34.TwoFailures
  java ch35.FiveArrivals; java ch35.WhichKey; java ch35.LateArrival; java ch35.OutsidePay; java ch35.WhatNext
fi

if want 10; then
  box pg
  java ch36.FourScreens; java ch36.CounterRow; java ch36.JustReturned; java ch37.NewestOnly; java ch37.HeldBack; java ch37.OrderMatters
  java ch38.EraseState; java ch38.WalletStream; java ch38.LongStream; java ch38.OldEvents; java ch38.OldSnapshot; java ch39.Rebuild; java ch39.SwitchOver
fi

if want 11; then
  box pg
  java ch40.FourCorners; java ch40.SharedPool; java ch40.RewardDown; model 40_evidence; java ch41.WhereToKeep; java ch41.JoinTwoCities
  java ch42.TwoProcesses; java ch42.Chatty; java ch42.RetryStorm; java ch42.TimeBudget; java ch42.LostAnswer; shell 42-grpc; java ch43.OneScreen; java ch43.FromPhone
fi

if want 12; then
  box pg
  java ch44.StopRace; java ch44.SameTable; java ch44.WhoseClock; java ch44.WhenStopped; java ch45.Unlock; java ch45.DiesWhileOpening; java ch45.WhichFirst
  java ch46.TwoWays; java ch46.AddStep; java ch47.Cascade; java ch47.BreakerDay; java ch47.SpringLimits; model 47_queue; java ch47.Unsure
fi
if want 13; then
  box pg
  java ch48.Rules; java ch48.TableOwners; java ch48.BlindSpots; shell 48-price; model 49_matrix; java ch49.Moments; java ch49.TwoEngines
  java ch50.RowPolicy; java ch50.WhoAreYou; java ch51.Trail; java ch51.TraceAndKey; java ch51.AgeAlarm
fi
if want 14; then
  box pg
  java ch52.Golden; java ch52.WhoWrites; shell 52-history; java ch53.Swap; java ch53.Route; java ch53.FlagMidway; java ch53.Rolling
  java ch54.Backfill; java ch54.BothWrite; java ch54.Shadow; java ch54.Handover; java ch54.Correct; java ch55.SameRuler; java ch55.WayBack; java ch55.MergeLedgers
fi
if want 15; then
  java ch56.DrawIt; java ch56.StaleDrawing; java ch56.DrawRun; model 56_checklist; model 57_adr; model 57_revisit; shell 57-history
  model 58_teams; model 58_owners; shell 58-shared; java ch59.Sensitive; model 59_review
fi
if want 16; then
  box pg
  shell 60-tests; shell 60-accept; shell 60-api; shell 60-runbook; shell 61-diff; shell 61-tests; shell 61-accept; shell 61-guess; shell 62-migrate; shell 62-cost; shell 63-demo; shell 63-play; model 63_claims; sql 63_booking
fi

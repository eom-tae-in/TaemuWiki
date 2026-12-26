#!/usr/bin/env bash
# 본문에 실은 실행 결과를 다시 만들어요. 필요한 DB는 새로 켜고, 끝나면 지워요. 결과는 기록/ 아래에 남아요.
#   ./record.sh 1          1부만
#   ./record.sh 1 3        1부와 3부
#   ONLY="java/SevenCalls" ./record.sh 1     이름이 맞는 것만
cd "$(dirname "$0")" || exit 2
LAB=$PWD; export LC_ALL="${LC_ALL:-C.UTF-8}"; PY=${PY:-python3}
picked() { [ -z "${ONLY:-}" ] || case " $ONLY " in *" $1 "*) ;; *) return 1;; esac; }
rec()    { local f=$LAB/기록/$1.txt n=$1; shift; picked "$n" || return 0; mkdir -p "$(dirname "$f")"
           "$@" > "$f.raw" 2>&1; local c=$?; grep -v -E '^Picked up ' "$f.raw" > "$f"; rm "$f.raw"; [ $c = 0 ] || echo "종료 코드 $c" >> "$f"; echo "기록 $n ($c)"; }
java()   { local n=$1; shift; while [ "$(jobs -rp | wc -l)" -ge "${JOBS:-3}" ]; do wait -n; done
           rec "java/${n##*.}" env RUN_BUILT=1 ./run "$n" "$@" & }                       # 자바 실험(셋까지 함께)
card()   { local n; for n in "$@"; do while [ "$(jobs -rp | wc -l)" -ge "${JOBS:-3}" ]; do wait -n; done; BOX=lab$n rec "cards/$n" env RUN_BUILT=1 BOX=lab$n ./lab "$n" & done; }   # 과제 카드
alone()  { wait; JOBS=1 java "$@"; wait; }                                               # 시간을 재는 실험은 혼자
model()  { wait; rec "models/$1" $PY "models/$1.py" "${@:2}"; }                                # 계산과 모델
browser(){ while [ "$(jobs -rp | wc -l)" -ge "${JOBS:-3}" ]; do wait -n; done; rec "browser/$1" ./run "browser/$1" "${@:2}" & }   # 진짜 브라우저
shell()  { wait; rec "scripts/$1" bash "scripts/$1.sh" "${@:2}"; }                             # 여러 프로그램을 엮은 대본
box()    { wait; [ -n "${KEEP_BOX:-}" ] && return 0; ./box down > /dev/null; ./box up "$@" > /dev/null || exit 1; }
cap()    { local n; for n in "$@"; do while [ "$(jobs -rp | wc -l)" -ge 2 ]; do wait -n; done; rec "cap/$n" env RUN_BUILT=1 ./run "cap/$n" & done; }   # 통합 프로젝트(둘까지 함께)
want()   { case " $PARTS " in *" $1 "*) return 0;; esac; return 1; }
PARTS="${*:-0 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18}"
[ -n "${KEEP_BOX:-}" ] || trap 'wait; ./box down > /dev/null' EXIT
[ -n "${RUN_BUILT:-}" ] || mvn -q -B -ntp -f java/pom.xml process-classes || exit 1

if want 0; then      # 지시서의 기준 파일 19개
  shell lab10-python; shell lab10-maven
fi

if want 1; then
  java ch00.SevenCalls; java ch00.OnlyLoggedIn; java ch01.FiveSubjects; java ch02.FourRefusals; java ch02.WrongReactions; java ch03.Journey; java ch03.BodySaysSo
  card A01 A02 A03 A04 A05 A06
fi

if want 2; then
  java ch04.NoNames; java ch04.Ledger; java ch05.WhoSaysSo; java ch05.ForwardedFor; java ch05.HeaderIdentity
  java ch06.StepUp; java ch06.FreshToken; java ch07.Canary; model 07_inventory
fi

if want 3; then
  java ch08.WhoIsServer; java ch08.Wire; java ch09.FourTools; alone ch09.FastHash; java ch11.SharedCache; browser 10-cookies; browser 11-leaves
  card D06
fi

if want 4; then
  alone ch12.Encoders; java ch12.Upgrade; java ch13.Throttle; alone ch13.SameAnswer; java ch14.Totp; browser 14-passkey; java ch15.Reset
  card K03 K04
fi

if want 5; then
  java ch16.SessionLife; browser 17-csrf; browser 18-cors; browser 19-xss
  card D01 D03 D04 D05
fi

if want 6; then
  java ch20.WhichChain; java ch21.Walkthrough; java ch21.OtherThread; java ch22.ThreeDoors; java ch23.WhoAnswers
  card C05 C06 D02 F04
fi

if want 13; then
  java ch48.SameName; browser 48-homes; browser 48-strict; browser 48-tabs; java ch49.Native; java ch49.BoundKey; java ch50.Live; java ch51.Feed; java ch51.Push
  card I01 I02 I03 I04 I05 I06 J01
fi

if want 14; then
  java ch52.Gateway; java ch53.FourCalls; java ch55.MockLock; model 54_window
  box redis; java ch54.StaleWindow; wait
  card J02 J03 J04 J05 J06
fi
if want 15; then
  java ch56.Fields; java ch57.Inputs; java ch58.KeyCare; java ch59.Leave; wait
  card G01
fi
if want 16; then
  java ch60.Events; java ch62.Drill; model 61_herd; shell 63-evidence
  box redis; alone ch61.Outage
  card K01 K02 K05 K06
fi

if want 17; then
  java ch64.MatrixTests; java ch65.SideEffects; java ch66.Defaults; model 67_handover
fi

if want 18; then
  wait; mvn -q -B -ntp -f capstone/pom.xml process-classes || exit 1
  cap boundary browser contract table L01 L02 L03 L04 L05 api runbook ends
  wait; KEEP_BROWSER=true rec cap/L04-before env RUN_BUILT=1 BOX=before ./run cap/L04
  JOBS=1 card L01 L02 L03 L04 L05; wait; card L06
fi

wait

if want 7; then
  java ch24.RoleScopeOwner; java ch25.ThreeModels; java ch26.SameR1
  box pg; java ch26.RowRules; wait; java ch27.CheckThenAct
  card G02 G03 G04 G05 G06
fi

if want 8; then
  java ch28.FourRoles; java ch29.CodeOnce; java ch30.ThreeValues; java ch31.Grants
  card E02 E03
fi

if want 9; then
  java ch32.OidcClient; java ch32.WrongProof; java ch33.MergeByEmail; java ch33.Linking; java ch35.Adapters
  card E01 E04 E06 B02 B03 B04 B05 B06
  model 34_identity
  card B01
fi

if want 10; then
  java ch36.ReadIt; java ch37.OneByOne; java ch38.Rotation; java ch39.LocalOrAsk
  card F01 F02 F03 F05
  wait; card F06
fi

if want 11; then
  model 40_cost; java ch40.Restart; java ch41.FullTrip; java ch42.InsideFilter; java ch43.WhatMocksSkip; browser 43-real
  card C01 C02 C03 C04
fi

if want 12; then
  model 44_lifetime; java ch44.Skew; java ch45.OneRefresh; java ch46.WhatEnds; java ch47.FiveWays; java ch45.RealRefresh
  box pg; java ch45.Family
  card H01 E05 H05 H06; wait; card H02; wait; card H03; wait; card H04
fi

# 통합 프로젝트의 JUnit 시험을 판마다 돌리고, 시험 이름을 한 줄씩 적어요
cd "$(dirname "$0")/../capstone" || exit 2
mvn ${OFFLINE:+-o} -B -ntp -T2 test > ../.runtime/60.log 2>&1; code=$?
for m in v1 v2 v3-app v3-reward; do echo "[$m]"
  sed -nE 's/.*<testcase name="([^"(]+)[^"]*" classname="[^"]*\.([A-Za-z]+)".*/\2 \1/p' $m/target/surefire-reports/*.xml | sort | uniq -c | awk '{c=$1; k=$2; $1=$2=""; sub(/^ +/, ""); gsub(/_/, " "); print "  " k ": " $0 (c > 1 ? " (" c "가지 값)" : "")}'
done; grep -E 'Tests run:.*Skipped: 0$' ../.runtime/60.log | awk -F'[:,]' '{r+=$2; f+=$4+$6} END {print "모두 " r "건, 실패 " f+0 "건"}'; exit $code

# 같은 프로그램을 서로 다른 시간대의 컴퓨터에서 켠 것처럼 돌려요
cd "$(dirname "$0")/.." || exit 2
for z in Asia/Seoul UTC America/New_York; do RUN_BUILT=1 ./run ch00.Here -Duser.timezone=$z 2>&1 | grep -v '^Picked'; done

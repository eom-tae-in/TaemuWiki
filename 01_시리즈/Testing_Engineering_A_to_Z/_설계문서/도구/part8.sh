# 8부 기록 가운데 고른 이름만 다시 만들어요: part8.sh 이름…   (부 번호는 N으로)
. /home/user/te/env.sh; N=${N:-8}
P=$(mktemp); cd "$L"; { sed -n '1,/^PARTS=/p' record.sh; echo "PARTS=$N"; grep -E '^[a-z]+(show|java)\(\)' record.sh; echo 'keep=" '"$*"' "'; echo 'only() { local k=$1; shift; case "$keep" in *" ${2#*/} "*) $k "${@:2}";; esac; }'; sed -n "/^if want $N;/,/^fi/p" record.sh | sed -E 's/^  (recx?) +/  only \1 \1 /; /gradlew -q showPath/d; /rm -rf/d'; } > $P; sed -i 's#cd "$(dirname "$0")"#cd "'"$L"'"#' $P; bash $P

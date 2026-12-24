# source해서 써요: build, s 클래스 [-D…]   (backend)
. /home/user/te/env.sh
cd $L/contract
build() { ./gradlew -q showPath 2>&1 | grep -v -E '^Picked|^Note:|^\s*$' | cut -c1-220 | head -${N:-30}; }
s() { SHOW_BUILT=1 timeout 170 ./show "$@" 2>&1 | grep -v '^Picked' | cut -c1-260 | head -${N:-60}; }

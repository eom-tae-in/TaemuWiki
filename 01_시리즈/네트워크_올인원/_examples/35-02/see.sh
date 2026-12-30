# 24-01의 작은 인터넷에서 요청 하나를 다섯 자리에서 동시에 잡아요.   cd _examples/35-02 && . ./see.sh && up && see
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split
HERE="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; . "$HERE/../24-01/lib.sh"
see()  { town python3 -B /ex/35-02/see.py "$@"; }     # see    자리마다의 주소와 TTL과 담긴 것
tags() { town python3 -B /ex/35-02/see.py tags; }     # tags   첫 자리에서 잡은 프레임의 이름표(번호)를 하나씩

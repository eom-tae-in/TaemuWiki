# 상품 20개를 JSON으로 만들어요. item1.json … item20.json과 모두 모은 all.json이에요. 사용: perl goods.pl 폴더
use strict; srand(5); my $to = shift; mkdir $to;
my @w = qw(가벼운 튼튼한 도시 산길 출퇴근 여행 알루미늄 카본 브레이크 변속기 안장 바퀴 접이식 전기 배터리 할인 무료배송 당일출고);
sub words { join " ", map { $w[rand @w] } 1 .. $_[0] }
my @all = map { my $n = $_;
  my @r = map { sprintf '{"id": %d, "user": "user%d", "stars": %d, "date": "2026-%02d-%02d", "text": "%s"}', $_, rand 9000, 1 + rand 5, 1 + rand 12, 1 + rand 28, words(12) } 1 .. 95;
  sprintf '{"id": %d, "name": "%s", "price": %d, "stock": %d, "reviews": [%s]}', $n, words(3), 1000 * int(100 + rand 800), rand 50, join(", ", @r) } 1 .. 20;
sub put { open my $f, ">", "$to/$_[0].json"; print $f $_[1] }
put("item$_", $all[$_ - 1]) for 1 .. 20; put("all", "[" . join(", ", @all) . "]");

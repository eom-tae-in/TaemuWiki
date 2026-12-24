-- 임대와 순서 번호를 한 번에 받아요. KEYS 임대, 번호표. ARGV 주인, 기한(ms)
if redis.call("SET", KEYS[1], ARGV[1], "NX", "PX", ARGV[2]) then
  return redis.call("INCR", KEYS[2])
end
return 0

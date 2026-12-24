#!lua name=bike
-- 남은 대수를 한 대 줄여요. 0보다 작아지지 않아요
redis.register_function('rent_one', function(keys, args)
  local left = redis.call('GET', keys[1])
  if not left then return 'NEED_REBUILD' end
  if not string.match(left, '^%d+$') then return 'BAD_COUNT' end
  if left == '0' then return 'EMPTY' end
  return redis.call('DECR', keys[1])
end)

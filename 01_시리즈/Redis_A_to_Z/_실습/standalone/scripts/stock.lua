local want = ARGV[1]
if not want or not string.match(want, "^[1-9]%d?$") then return "BAD_INPUT" end
local left = redis.call("GET", KEYS[1])
if not left then return "NEED_REBUILD" end
if not string.match(left, "^%d+$") then return "BAD_STOCK" end
if tonumber(left) < tonumber(want) then return "SOLD_OUT" end
return redis.call("DECRBY", KEYS[1], want)

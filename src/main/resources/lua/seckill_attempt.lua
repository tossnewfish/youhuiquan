local userId = ARGV[1]
local stock = tonumber(redis.call('GET', KEYS[1]))
if stock == nil or stock <= 0 then
    return -1
end
if redis.call('SISMEMBER', KEYS[2], userId) == 1 then
    return -2
end
redis.call('DECR', KEYS[1])
redis.call('SADD', KEYS[2], userId)
return 1

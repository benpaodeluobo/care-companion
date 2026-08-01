-- 抢单 Lua 脚本
-- KEYS[1]=order:grab:sync  KEYS[2]=order:grab:stock  KEYS[3]=order:grab:success:{orderId}
-- KEYS[4]=order:grab:pool
-- ARGV[1]=orderId          ARGV[2]=providerId
--
-- 返回值：
--   -1 已抢过该单（已在成功队列中）
--   -2 已抢光/不在抢单池（库存为空）
--   -3 写入成功队列失败
--   -4 已抢光（库存扣为负数，并发冲突）
--   -5 写入同步队列失败
--   正数=orderId 表示抢单成功

local alreadyGrab = redis.call('HGET', KEYS[3], ARGV[2])
if alreadyGrab ~= false and tonumber(alreadyGrab) >= 1 then
    return -1
end
local stockNum = redis.call('HGET', KEYS[2], ARGV[1])
if stockNum == false or tonumber(stockNum) < 1 then
    return -2
end
local markResult = redis.call('HSET', KEYS[3], ARGV[2], 1)
if markResult == false or tonumber(markResult) < 1 then
    return -3
end
stockNum = redis.call('HINCRBY', KEYS[2], ARGV[1], -1)
if tonumber(stockNum) < 0 then
    redis.call('HINCRBY', KEYS[2], ARGV[1], 1)
    redis.call('HDEL', KEYS[3], ARGV[2])
    return -4
end
local syncResult = redis.call('HSETNX', KEYS[1], ARGV[2], ARGV[1])
if syncResult > 0 then
    redis.call('ZREM', KEYS[4], ARGV[1])
    return tonumber(ARGV[1])
end
redis.call('HINCRBY', KEYS[2], ARGV[1], 1)
redis.call('HDEL', KEYS[3], ARGV[2])
return -5
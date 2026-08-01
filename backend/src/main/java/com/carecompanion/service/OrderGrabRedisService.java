package com.carecompanion.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 抢单高并发 Redis 层：ZSet可抢订单池 + Hash库存 + 抢单成功队列 + 抢单同步队列
 * <p>
 * Key 设计：
 * order:grab:pool ZSet {orderId: timestamp} 可抢订单池（score=入池时间，供列表排序查询）
 * order:grab:info Hash {orderId: jsonString} 订单完整信息JSON
 * order:grab:stock Hash {orderId: 1} 抢单库存（每个订单库存为1）
 * order:grab:success:{id} Hash {providerId: 1} 该订单已被哪个陪诊师抢到（一人一单校验）
 * order:grab:sync Hash {providerId: orderId} 待同步到DB的抢单记录
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderGrabRedisService {

    private final StringRedisTemplate redis;
    // 抢单池
    public static final String KEY_POOL = "order:grab:pool";
    // 订单信息队列
    public static final String KEY_INFO = "order:grab:info";
    // 订单库存队列
    public static final String KEY_STOCK = "order:grab:stock";
    // MQ异步同步队列
    public static final String KEY_SYNC = "order:grab:sync";

    // 抢单成功队列
    public static String successKey(Long orderId) {
        return "order:grab:success:" + orderId;
    }

    /**
     * 将订单加入抢单池（支付成功/派单时调用）
     *
     * @param orderJson 订单完整信息JSON（含serviceTypeName）
     */
    public void addToPool(Long orderId, String orderJson) {
        redis.opsForHash().put(KEY_STOCK, String.valueOf(orderId), "1");
        redis.opsForZSet().add(KEY_POOL, String.valueOf(orderId), System.currentTimeMillis());
        redis.opsForHash().put(KEY_INFO, String.valueOf(orderId), orderJson);
    }

    /**
     * 将订单移出抢单池（取消/退款时调用）
     *
     * @param orderId
     */
    public void removeFromPool(Long orderId) {
        redis.opsForHash().delete(KEY_STOCK, String.valueOf(orderId));
        redis.opsForZSet().remove(KEY_POOL, String.valueOf(orderId));
        redis.opsForHash().delete(KEY_INFO, String.valueOf(orderId));
        redis.delete(successKey(orderId));
    }

    private final DefaultRedisScript<Long> grabScript = new DefaultRedisScript<>();

    @PostConstruct
    public void initGrabScript() {
        grabScript.setLocation(new ClassPathResource("lua/order_grab.lua"));
        grabScript.setResultType(Long.class);
        grabScript.afterPropertiesSet();
    }

    /**
     * Lua脚本抢单
     *
     * @return -1~-5 失败原因; 正数=orderId 成功
     */
    public int tryGrab(Long orderId, Long providerId) {
        Long r = redis.execute(grabScript,
                Arrays.asList(KEY_SYNC, KEY_STOCK, successKey(orderId), KEY_POOL),
                String.valueOf(orderId), String.valueOf(providerId));
        return r == null ? -5 : r.intValue();
    }

    /**
     * 获取抢单池订单总数
     */
    public long getPoolTotal() {
        Long total = redis.opsForZSet().zCard(KEY_POOL);// order:grab:pool
        return total == null ? 0 : total;
    }

    /**
     * 分页获取抢单池订单JSON列表（按入池时间倒序）
     *
     * @param page 页码（从1开始）
     * @param size 每页大小
     * @return 订单JSON字符串列表
     */
    public List<String> getPoolOrderJsons(int page, int size) {
        int start = (page - 1) * size;
        int end = start + size - 1;
        // 1、缓存中获取订单ID set，从新到旧
        Set<String> ids = redis.opsForZSet().reverseRange(KEY_POOL, start, end);
        if (ids == null || ids.isEmpty()) {
            return new ArrayList<>();
        }
        // 2、根据订单ID set，批量获取订单JSON字符串
        List<Object> jsons = redis.opsForHash().multiGet(KEY_INFO, new ArrayList<>(ids));// order:grab:info
        List<String> result = new ArrayList<>();
        for (Object json : jsons) {
            if (json != null) {
                result.add(String.valueOf(json));
            }
        }
        // 3、json列表
        return result;
    }

    /**
     * 获取所有待同步记录
     */
    public Map<Object, Object> getSyncEntries() {
        return redis.opsForHash().entries(KEY_SYNC);
    }

    /**
     * 删除同步队列中的记录（落库成功后调用）
     */
    public void removeSyncEntry(Long providerId) {
        redis.opsForHash().delete(KEY_SYNC, String.valueOf(providerId));
    }

    /**
     * 回滚 Redis：库存+1，订单回到抢单池，删除成功队列和同步队列中的记录
     */
    public void rollbackGrab(Long providerId, Long orderId) {
        redis.opsForHash().increment(KEY_STOCK, String.valueOf(orderId), 1);
        redis.opsForZSet().add(KEY_POOL, String.valueOf(orderId), System.currentTimeMillis());
        redis.opsForHash().delete(successKey(orderId), String.valueOf(providerId));
        redis.opsForHash().delete(KEY_SYNC, String.valueOf(providerId));
        log.warn("[抢单Redis] 回滚: providerId={}, orderId={}", providerId, orderId);
    }
}
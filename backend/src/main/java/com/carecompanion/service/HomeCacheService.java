package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.Announcement;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.controller.client.ClientServiceTypeController;
import com.carecompanion.entity.ServiceTypeItem;
import com.carecompanion.mapper.AnnouncementMapper;
import com.carecompanion.mapper.ServiceTypeItemMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class HomeCacheService {

    private final ServiceTypeMapper serviceTypeMapper;
    private final ServiceTypeItemMapper serviceTypeItemMapper;
    private final AnnouncementMapper announcementMapper;
    private final ApplicationContext applicationContext;

    //有就读，没有就重建homeData缓存  5服务、5公告
    @Cacheable(value = "homeData")
    public Map<String, Object> getHomeData() {
//        获取前5个服务    状态上架、日期降序
        List<ServiceType> types = serviceTypeMapper.selectList(
                new LambdaQueryWrapper<ServiceType>()
                        .eq(ServiceType::getStatus, 1)
                        .orderByDesc(ServiceType::getCreateTime)
                        .last("LIMIT 5"));
//        获取前5个公告    状态上架、日期降序
        List<Announcement> ann = announcementMapper.selectList(
                new LambdaQueryWrapper<Announcement>()
                        .eq(Announcement::getStatus, 1)
                        .orderByAsc(Announcement::getSortOrder)
                        .last("LIMIT 5"));
        Map<String, Object> res = new HashMap<>();

        res.put("serviceTypes", types);
        res.put("announcements", ann != null ? ann : new ArrayList<>());
        return res;
    }
    /**
     * 获取服务详情
     * @param id 服务id
     * @return 服务详情 返回当前服务详情及子项
     */
    @Cacheable(value = "serviceDetail", key = "#id", unless = "#result == null")
    public Map<String, Object> getServiceTypeById(Long id) {
        ServiceType st = serviceTypeMapper.selectById(id);
        if (st != null && st.getStatus() != 1) {
            st = null;
        }
        if (st != null) {
            List<ServiceTypeItem> items = serviceTypeItemMapper.selectList(
                    new LambdaQueryWrapper<ServiceTypeItem>()
                            .eq(ServiceTypeItem::getServiceTypeId, st.getId())
                            .eq(ServiceTypeItem::getStatus, 1)
                            .orderByAsc(ServiceTypeItem::getSortOrder));
            Map<String, Object> detail = new HashMap<>();
            detail.put("serviceType", st);
            detail.put("items", items != null ? items : new ArrayList<>());
            return detail;
        }
        return null;
    }

    @CacheEvict(value = "homeData", allEntries = true)
    public void evictHome() {
        log.info("[首页缓存] 已清除首页缓存");
    }

    @CacheEvict(value = "serviceDetail", key = "#id")
    public void evictServiceDetail(Long id) {
        log.info("[首页缓存] 已清除服务详情缓存 id={}", id);
    }

    @Caching(evict = {
            @CacheEvict(value = "homeData", allEntries = true),
            @CacheEvict(value = "clientHotServices", allEntries = true),
            @CacheEvict(value = "serviceDetail", key = "#id")
    })
    public void refreshServiceHotAndAllAndSingle(Long id) {
        log.info("[首页缓存] 已清除首页与服务详情缓存 id={}", id);
    }

    @Caching(evict = {
            @CacheEvict(value = "homeData", allEntries = true, beforeInvocation = true),
            @CacheEvict(value = "clientHotServices", allEntries = true, beforeInvocation = true),
            @CacheEvict(value = "serviceDetail", allEntries = true, beforeInvocation = true)
    })
    public void refreshAllServiceCaches() {
        applicationContext.getBean(HomeCacheService.class).getHomeData();
        applicationContext.getBean(ClientServiceTypeController.class).hotServices();
        log.info("[首页缓存] 已刷新全部缓存");
    }

    @Caching(evict = {
            @CacheEvict(value = "homeData", allEntries = true),
            @CacheEvict(value = "clientHotServices", allEntries = true),
            @CacheEvict(value = "serviceDetail", key = "#t.id")
    })
    public void onServiceTypeSaved(ServiceType t) {
        log.info("[首页缓存] 服务变更已同步缓存 id={}", t != null ? t.getId() : null);
    }
}
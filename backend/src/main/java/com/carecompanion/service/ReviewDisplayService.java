package com.carecompanion.service;

import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizReview;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.BizUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 为评价列表填充订单号、用户与服务者展示字段（非表字段）。
 */
@Service
@RequiredArgsConstructor
public class ReviewDisplayService {

    private final BizOrderMapper orderMapper;
    private final BizUserMapper userMapper;
    private final BizProviderMapper providerMapper;


    /**
     * 评价信息匹配补全
     *
     * @param rows
     */
    public void enrich(List<BizReview> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        for (BizReview r : rows) {
            if (r.getOrderId() != null) {
                BizOrder ord = orderMapper.selectById(r.getOrderId());
                if (ord != null) {
                    r.setOrderNo(ord.getOrderNo());
                }
            }
            if (r.getUserId() != null) {
                BizUser u = userMapper.selectById(r.getUserId());
                if (u != null) {
                    r.setUserPhone(u.getPhone());
                    r.setUserNickname(u.getNickname());
                }
            }
            if (r.getProviderId() != null) {
                BizProvider pv = providerMapper.selectById(r.getProviderId());
                if (pv != null) {
                    r.setProviderName(pv.getRealName());
                    r.setProviderPhone(pv.getPhone());
                }
            }
        }
    }
}

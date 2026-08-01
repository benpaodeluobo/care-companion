package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.dto.ProviderPerformanceRow;
import com.carecompanion.entity.BizProvider;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BizProviderMapper extends BaseMapper<BizProvider> {
//<!--陪诊师ID、真名、手机号、等级、服务订单数量、平均评价、评价数量、总收益-->
    IPage<ProviderPerformanceRow> selectPerformancePage(Page<ProviderPerformanceRow> page);
}

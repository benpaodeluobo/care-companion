package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.SystemConfig;
import com.carecompanion.mapper.SystemConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class SystemConfigService {
    private final SystemConfigMapper mapper;

    public String get(String key, String defaultVal) {
        SystemConfig c = mapper.selectOne(new LambdaQueryWrapper<SystemConfig>()
                .eq(SystemConfig::getConfigKey, key));
        return c == null ? defaultVal : c.getConfigValue();
    }

    public BigDecimal getDecimal(String key, BigDecimal def) {
        try {
            return new BigDecimal(get(key, def.toPlainString()));
        } catch (Exception e) {
            return def;
        }
    }
    /**
     * 获取系统配置整数值
     * @param key 配置键
     * @param def 默认值
     * @return 配置值
     */
    public int getInt(String key, int def) {
        try {
            return Integer.parseInt(get(key, String.valueOf(def)));
        } catch (Exception e) {
            return def;
        }
    }

    public void save(String key, String value) {
        SystemConfig c = mapper.selectOne(new LambdaQueryWrapper<SystemConfig>()
                .eq(SystemConfig::getConfigKey, key));
        if (c == null) {
            c = new SystemConfig();
            c.setConfigKey(key);
            c.setConfigValue(value);
            mapper.insert(c);
        } else {
            c.setConfigValue(value);
            mapper.updateById(c);
        }
    }
}

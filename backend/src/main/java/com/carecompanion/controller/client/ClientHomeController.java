package com.carecompanion.controller.client;

import com.carecompanion.common.api.R;
import com.carecompanion.service.HomeCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/client/home")
@RequiredArgsConstructor
public class ClientHomeController {
    private final HomeCacheService homeCacheService;

    /**
     * 用户端首页数据
     *
     * @return
     */
    @GetMapping("/data")
    public R<?> data() {
        return R.ok(homeCacheService.getHomeData());
    }
}

package com.zhiyun.erp.api.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.stp.StpUtil;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Feign 令牌透传：跨服务调用时把当前请求的登录令牌带下去。
 * <p>
 * 没有 Web 请求上下文（例如定时任务）时不加任何头，交由被调方按未登录处理。
 */
@Configuration
@ConditionalOnClass(RequestInterceptor.class)
public class FeignAuthConfigure {

    @Bean
    public RequestInterceptor feignTokenInterceptor() {
        return new RequestInterceptor() {
            @Override
            public void apply(RequestTemplate template) {
                try {
                    if (!SaHolder.getContext().isValid()) {
                        return;
                    }
                    String token = StpUtil.getTokenValue();
                    if (StringUtils.hasText(token)) {
                        template.header(SaManager.getConfig().getTokenName(), token);
                    }
                } catch (Exception ignored) {
                    // 无登录上下文时静默跳过，不影响正常的服务间调用
                }
            }
        };
    }
}

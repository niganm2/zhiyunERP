package com.zhiyun.erp.common.auth;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

/**
 * 统一登录校验拦截器。
 * <p>
 * 所有业务服务共用同一份放行清单，登录接口、健康检查、接口文档无需登录。
 * 其余接口一律要求已登录，令牌由 Sa-Token 从 Redis 中读取，因此网关后的
 * 任意一个业务服务都能识别平台服务签发的登录态。
 */
@Configuration
@ConditionalOnClass(SaInterceptor.class)
public class SaTokenConfigure implements WebMvcConfigurer {

    /**
     * 免登录路径：登录接口、健康检查、接口文档、错误页
     */
    public static final String[] EXCLUDE_PATHS = {
            "/api/auth/login",
            "/api/platform/auth/login",
            "/health",
            "/api/*/health",
            "/actuator/**",
            "/error",
            "/doc.html",
            "/webjars/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-resources/**"
    };

    /** Ant 风格路径匹配器，用于判断当前请求是否命中免登录清单 */
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> {
                    // 取完整请求路径（含 /api 前缀），与免登录清单逐一比对
                    String path = SaHolder.getRequest().getRequestPath();
                    boolean excluded = Arrays.stream(EXCLUDE_PATHS)
                            .anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
                    if (!excluded) {
                        StpUtil.checkLogin();
                    }
                }))
                .addPathPatterns("/**");
    }
}

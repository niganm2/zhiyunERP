package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.LoginDTO;
import com.zhiyun.erp.platform.service.AuthService;
import com.zhiyun.erp.platform.vo.LoginVO;
import com.zhiyun.erp.platform.vo.UserProfileVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：登录免鉴权，登出与档案需要已登录。
 */
@RestController
@RequestMapping("/api/platform/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 账号密码登录，成功返回令牌。
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    /**
     * 退出登录，立即注销当前令牌。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        StpUtil.logout();
        return Result.ok();
    }

    /**
     * 当前登录用户信息与权限。
     */
    @GetMapping("/profile")
    public Result<UserProfileVO> profile() {
        return Result.ok(authService.profile());
    }
}

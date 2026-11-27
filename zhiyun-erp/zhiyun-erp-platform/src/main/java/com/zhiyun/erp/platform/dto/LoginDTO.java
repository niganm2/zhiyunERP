package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录请求参数。
 */
@Data
public class LoginDTO {

    /** 登录名 */
    @NotBlank(message = "登录名不能为空")
    private String username;

    /** 登录密码（明文传输，服务端用 BCrypt 校验） */
    @NotBlank(message = "密码不能为空")
    private String password;
}

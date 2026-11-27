package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 登录成功返回：令牌 + 身份信息。
 */
@Data
public class LoginVO {

    /** 登录令牌，后续请求需放入请求头 erp-token */
    private String token;

    /** 令牌请求头名称，前端按此名回传，避免硬编码 */
    private String tokenName;

    /** 用户 ID */
    private Long userId;

    /** 登录名 */
    private String username;

    /** 姓名 */
    private String nickname;

    /** 角色标识集合，如 admin */
    private List<String> roles;

    /** 权限标识集合，如 system:user:list */
    private List<String> permissions;
}

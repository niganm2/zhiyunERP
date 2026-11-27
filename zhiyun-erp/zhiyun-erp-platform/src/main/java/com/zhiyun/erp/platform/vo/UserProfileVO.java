package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 当前登录用户档案，不含令牌。
 */
@Data
public class UserProfileVO {

    /** 用户 ID */
    private Long userId;

    /** 登录名 */
    private String username;

    /** 姓名 */
    private String nickname;

    /** 部门 ID */
    private Long deptId;

    /** 角色标识集合 */
    private List<String> roles;

    /** 权限标识集合 */
    private List<String> permissions;
}

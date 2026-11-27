package com.zhiyun.erp.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 用户详情返回体，包含已分配的角色 ID。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserDetailVO extends UserVO {

    private static final long serialVersionUID = 1L;

    /** 已分配的角色 ID 集合 */
    private List<Long> roleIds;
}

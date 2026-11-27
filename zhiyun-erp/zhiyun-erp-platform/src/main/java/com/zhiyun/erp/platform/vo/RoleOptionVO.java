package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 角色下拉选项返回体。
 */
@Data
public class RoleOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 角色 ID */
    private Long id;

    /** 角色标识 */
    private String roleKey;

    /** 角色名称 */
    private String roleName;
}

package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 角色列表 / 基础详情返回体。
 */
@Data
public class RoleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 角色 ID */
    private Long id;

    /** 角色标识 */
    private String roleKey;

    /** 角色名称 */
    private String roleName;

    /** 数据权限范围 */
    private Integer dataScope;

    /** 显示排序 */
    private Integer sort;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

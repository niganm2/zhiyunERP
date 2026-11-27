package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 部门列表 / 详情返回体。
 */
@Data
public class DeptVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 部门 ID */
    private Long id;

    /** 父部门 ID */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 排序值 */
    private Integer sort;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 部门新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。根节点 parentId 传 0。
 */
@Data
public class DeptSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 父部门 ID，根节点传 0 */
    private Long parentId;

    /** 部门名称 */
    @NotBlank(message = "部门名称不能为空")
    @Size(max = 64, message = "部门名称长度不能超过 64 个字符")
    private String deptName;

    /** 负责人 */
    @Size(max = 64, message = "负责人长度不能超过 64 个字符")
    private String leader;

    /** 联系电话 */
    @Size(max = 32, message = "联系电话长度不能超过 32 个字符")
    private String phone;

    /** 排序值，数值越小越靠前 */
    private Integer sort;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}

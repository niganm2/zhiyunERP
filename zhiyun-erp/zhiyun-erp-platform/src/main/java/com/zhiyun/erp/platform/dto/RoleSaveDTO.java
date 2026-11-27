package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 角色新增 / 修改入参。
 * 新增时不传 id；修改时 id 必传。roleKey 全局唯一。
 */
@Data
public class RoleSaveDTO {

    /** 主键：新增时不传，修改时必传 */
    private Long id;

    /** 角色标识，如 admin / purchase，全局唯一 */
    @NotBlank(message = "角色标识不能为空")
    private String roleKey;

    /** 角色名称 */
    @NotBlank(message = "角色名称不能为空")
    private String roleName;

    /** 数据权限范围：1 全部 2 本部门 3 本部门及以下 4 仅本人，默认 1 */
    @Min(value = 1, message = "数据权限范围最小为 1")
    @Max(value = 4, message = "数据权限范围最大为 4")
    private Integer dataScope = 1;

    /** 显示排序，默认 0 */
    private Integer sort = 0;

    /** 状态：1 启用 0 停用，默认 1 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status = 1;

    /** 备注 */
    private String remark;

    /** 关联菜单 ID 全量列表，保存时会覆盖原有授权 */
    private List<Long> menuIds;
}

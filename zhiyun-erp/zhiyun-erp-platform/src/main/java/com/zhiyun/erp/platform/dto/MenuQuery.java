package com.zhiyun.erp.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 菜单分页查询入参。
 */
@Data
public class MenuQuery {

    /** 关键字：菜单名称 / 权限标识 模糊匹配 */
    private String keyword;

    /** 菜单类型：M 目录 / C 菜单 / F 按钮 */
    private String menuType;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}

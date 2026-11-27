package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 计量单位（erp_md.md_unit）。
 */
@Data
@TableName("md_unit")
public class Unit implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 单位编码，如 PCS / KG，全局唯一 */
    private String unitCode;

    /** 单位名称，如 个 / 千克 */
    private String unitName;

    /** 数量小数位，0 表示不允许小数 */
    private Integer qtyScale;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 正常 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

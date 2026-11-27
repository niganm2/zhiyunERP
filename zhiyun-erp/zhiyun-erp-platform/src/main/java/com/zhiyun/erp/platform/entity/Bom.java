package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * BOM 主表：描述「一个产出物料由哪些子件按什么用量组成」。
 * 明细行在 {@link BomLine} 中，本表只存头部信息。
 */
@Data
@TableName("md_bom")
public class Bom {

    /** 主键，雪花 ID，对外序列化为字符串 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** BOM 编码，业务唯一，如 BOM-FG-001 */
    private String bomCode;

    /** 产出物料（父件）ID，指向 md_material.id */
    private Long materialId;

    /** BOM 版本号，如 V1、V2；同一物料可以有多个版本 */
    private String bomVersion;

    /** 生效日期，早于该日期的单据不应使用此 BOM */
    private LocalDate effectiveDate;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：0 未删除 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID，当前阶段固定为 0（登录功能未接入） */
    private Long createBy;

    /** 创建时间，由数据库 DEFAULT CURRENT_TIMESTAMP 填充 */
    private LocalDateTime createTime;

    /** 更新人 ID，当前阶段固定为 0 */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE CURRENT_TIMESTAMP 自动维护 */
    private LocalDateTime updateTime;
}

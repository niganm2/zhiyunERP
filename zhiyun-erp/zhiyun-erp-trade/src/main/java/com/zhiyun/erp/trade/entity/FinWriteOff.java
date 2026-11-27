package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 核销主表（erp_trade.fin_write_off）。
 * 无逻辑删除字段，反核销直接物理删除主表 + 明细。
 * targetType 1 应收 / 2 应付；status 1 已核销 / 2 已反核销。
 */
@Data
@TableName("fin_write_off")
public class FinWriteOff {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 核销单号，业务唯一，格式 HX + yyyyMMdd + 4 位流水 */
    private String writeOffNo;

    /** 结算单 ID */
    private Long settleId;

    /** 核销对象类型：1 应收 / 2 应付 */
    private Integer targetType;

    /** 往来方 ID */
    private Long partnerId;

    /** 核销金额 */
    private BigDecimal amount;

    /** 核销日期 */
    private LocalDate writeOffDate;

    /** 状态：1 已核销 / 2 已反核销 */
    private Integer status;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

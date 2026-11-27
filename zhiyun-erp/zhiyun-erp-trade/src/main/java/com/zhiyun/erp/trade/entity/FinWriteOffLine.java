package com.zhiyun.erp.trade.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 核销明细（erp_trade.fin_write_off_line）。
 * 无逻辑删除字段，随主表一起物理删除。
 */
@Data
@TableName("fin_write_off_line")
public class FinWriteOffLine {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 核销主表 ID */
    private Long writeOffId;

    /** 核销对象 ID：应收单 ID 或 应付单 ID */
    private Long targetId;

    /** 本次核销金额 */
    private BigDecimal amount;

    /** 行号 */
    private Integer lineNo;
}

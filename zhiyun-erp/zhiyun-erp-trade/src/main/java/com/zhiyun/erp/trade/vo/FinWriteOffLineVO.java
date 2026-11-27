package com.zhiyun.erp.trade.vo;

import lombok.Data;

/**
 * 核销明细出参。
 */
@Data
public class FinWriteOffLineVO {

    /** 主键 */
    private Long id;

    /** 核销对象 ID：应收单或应付单主键 */
    private Long targetId;

    /** 核销对象单号：应收单号 / 应付单号 */
    private String targetNo;

    /** 本次核销金额 */
    private java.math.BigDecimal amount;

    /** 行号 */
    private Integer lineNo;
}

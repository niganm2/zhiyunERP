package com.zhiyun.erp.trade.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 核销主表列表 / 详情出参。
 */
@Data
public class FinWriteOffVO {

    /** 主键 */
    private Long id;

    /** 核销单号 */
    private String writeOffNo;

    /** 结算单 ID */
    private Long settleId;

    /** 结算单号，关联 FinSettlement 查询 */
    private String settleNo;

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

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 核销明细：仅详情接口填充 */
    private List<FinWriteOffLineVO> lines;
}

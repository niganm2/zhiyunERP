package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 出库请求：一张业务单据一次提交，库存服务在同一事务内校验可用量、扣减库存并逐行写台账。
 * 任一行库存不足则整单失败回滚，不会出现部分出库。
 */
@Data
public class StockOutboundRequest {

    /** 业务类型：2 销售出库（后续可扩展生产领料、调拨等） */
    private Integer bizType;

    /** 业务单据号（销售出库单号），与行号一起构成幂等唯一键 */
    private String bizDocNo;

    /** 操作人，未接入登录时传单据操作人标识 */
    private String operator;

    /**
     * 需核销的预占业务类型（如 1 销售订单预占）。与 releaseBizDocNo 一起使用；
     * 为空表示本次出库不核销任何预占。
     */
    private Integer releaseBizType;

    /**
     * 需核销的预占单据号（如来源销售订单号）。
     * 出库成功时按行 refLineNo 逐行核减对应预占并释放仓库级锁定。
     */
    private String releaseBizDocNo;

    /** 出库明细行 */
    private List<StockOutboundLineDTO> lines;
}

package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 预占释放请求：按业务单据整单释放剩余锁定量（如销售订单关闭）。
 * 已核销的行不受影响，只处理 status=0 生效中的预占。
 */
@Data
public class StockReleaseRequest {

    /** 业务类型：1 销售订单预占 */
    private Integer bizType;

    /** 业务单据号（销售订单号） */
    private String bizDocNo;

    /** 预占仓库 ID：释放时据此定位仓库级锁定行 */
    private Long warehouseId;
}

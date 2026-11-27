package com.zhiyun.erp.api.client;

import com.zhiyun.erp.api.dto.BomOptionDTO;
import com.zhiyun.erp.api.dto.CustomerDTO;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.SupplierDTO;
import com.zhiyun.erp.api.dto.SupplierPriceDefaultDTO;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 主数据服务（erp-platform）的跨服务调用契约。
 * 调用方只需引 zhiyun-erp-api 并开启 @EnableFeignClients，即可像本地方法一样调用。
 * 服务名 erp-platform 对应 Nacos 注册名，由负载均衡解析为具体实例。
 */
@FeignClient(name = "erp-platform", contextId = "platformClient")
public interface PlatformClient {

    /**
     * 启用物料列表（下单选料、保存时校验物料是否存在且启用）。
     */
    @GetMapping("/api/platform/material/options")
    Result<List<MaterialOptionDTO>> listMaterialOptions();

    /**
     * 启用供应商列表（采购下单选择供应商）。
     */
    @GetMapping("/api/platform/supplier/options")
    Result<List<SupplierDTO>> listSupplierOptions();

    /**
     * 物料默认供应商价格：按指定日期取每个物料最新生效的启用供应商价格。
     * 日期传 yyyy-MM-dd 字符串；为空时由平台服务取当天。
     * MRP 生成采购建议时据此回填建议供应商、单价与税率，实现按供应商分组转单。
     */
    @GetMapping("/api/platform/supplier-price/mrp-defaults")
    Result<List<SupplierPriceDefaultDTO>> listSupplierPriceDefaults(
            @RequestParam(value = "date", required = false) String date);

    /**
     * 启用仓库列表（采购入库单选择仓库）。
     */
    @GetMapping("/api/platform/warehouse/options")
    Result<List<WarehouseDTO>> listWarehouseOptions();

    /**
     * 启用货位列表（采购入库单按仓库过滤货位；warehouseId 为空则返回全部启用货位）。
     */
    @GetMapping("/api/platform/location/options")
    Result<List<LocationOptionDTO>> listLocationOptions(@RequestParam(value = "warehouseId", required = false) Long warehouseId);

    /**
     * 启用客户列表（销售下单选择客户、审核时做信用额度校验）。
     */
    @GetMapping("/api/platform/customer/options")
    Result<List<CustomerDTO>> listCustomerOptions();

    /**
     * 启用 BOM 列表（含子件明细），供生产服务 MRP 运算逐层展开。
     * 同一产出物料只返回生效日期最新的启用版本。
     */
    @GetMapping("/api/platform/bom/options")
    Result<List<BomOptionDTO>> listBomOptions();
}

package com.zhiyun.erp.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.api.dto.MaterialAvailabilityDTO;
import com.zhiyun.erp.api.dto.MaterialCostDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.inventory.dto.ReservationQuery;
import com.zhiyun.erp.inventory.dto.StockQuery;
import com.zhiyun.erp.inventory.dto.StockTxnQuery;
import com.zhiyun.erp.inventory.entity.InvReservation;
import com.zhiyun.erp.inventory.entity.InvStock;
import com.zhiyun.erp.inventory.entity.InvStockTxn;
import com.zhiyun.erp.inventory.mapper.InvReservationMapper;
import com.zhiyun.erp.inventory.mapper.InvStockMapper;
import com.zhiyun.erp.inventory.mapper.InvStockTxnMapper;
import com.zhiyun.erp.inventory.vo.ReservationVO;
import com.zhiyun.erp.inventory.vo.StockTxnVO;
import com.zhiyun.erp.inventory.vo.StockVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 库存查询服务：只读，不产生任何库存变动。
 * 物料 / 仓库 / 货位名称由 Feign 调 erp-platform 批量补齐，避免前端多次请求主数据。
 */
@Service
@RequiredArgsConstructor
public class StockQueryService {

    private final InvStockMapper invStockMapper;
    private final InvStockTxnMapper invStockTxnMapper;
    private final InvReservationMapper invReservationMapper;
    private final PlatformDataCacheService platformDataCache;

    /**
     * 库存余额分页：支持按物料 / 仓库 / 货位过滤，可只看有库存的记录。
     */
    public PageResult<StockVO> page(StockQuery query) {
        Page<InvStock> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<InvStock> wrapper = new LambdaQueryWrapper<InvStock>()
                .eq(query.getMaterialId() != null, InvStock::getMaterialId, query.getMaterialId())
                .eq(query.getWarehouseId() != null, InvStock::getWarehouseId, query.getWarehouseId())
                .eq(query.getLocationId() != null, InvStock::getLocationId, query.getLocationId())
                // onlyPositive=true 时过滤零库存与负库存记录
                .gt(Boolean.TRUE.equals(query.getOnlyPositive()), InvStock::getQtyOnHand, BigDecimal.ZERO)
                // 按物料、仓库、货位稳定排序，便于同物料多货位对照查看
                .orderByAsc(InvStock::getMaterialId)
                .orderByAsc(InvStock::getWarehouseId)
                .orderByAsc(InvStock::getLocationId);

        invStockMapper.selectPage(page, wrapper);

        List<InvStock> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap();

        List<StockVO> vos = records.stream()
                .map(stock -> toVO(stock, materialMap, warehouseMap, locationMap))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 库存台账分页：按业务类型 / 方向 / 单号 / 记账日期过滤，时间倒序。
     */
    public PageResult<StockTxnVO> txnPage(StockTxnQuery query) {
        Page<InvStockTxn> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<InvStockTxn> wrapper = new LambdaQueryWrapper<InvStockTxn>()
                .eq(query.getMaterialId() != null, InvStockTxn::getMaterialId, query.getMaterialId())
                .eq(query.getWarehouseId() != null, InvStockTxn::getWarehouseId, query.getWarehouseId())
                .eq(query.getLocationId() != null, InvStockTxn::getLocationId, query.getLocationId())
                .eq(query.getBizType() != null, InvStockTxn::getBizType, query.getBizType())
                .eq(query.getDirection() != null, InvStockTxn::getDirection, query.getDirection())
                .like(StringUtils.hasText(query.getBizDocNo()), InvStockTxn::getBizDocNo, query.getBizDocNo())
                // 日期止按「次日 0 点」开区间，保证当天 23:59:59 的记录也能查到
                .ge(query.getDateFrom() != null, InvStockTxn::getCreateTime,
                        query.getDateFrom() == null ? null : query.getDateFrom().atStartOfDay())
                .lt(query.getDateTo() != null, InvStockTxn::getCreateTime,
                        query.getDateTo() == null ? null : query.getDateTo().plusDays(1).atStartOfDay())
                .orderByDesc(InvStockTxn::getCreateTime)
                .orderByDesc(InvStockTxn::getId);

        invStockTxnMapper.selectPage(page, wrapper);

        List<InvStockTxn> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();
        Map<Long, LocationOptionDTO> locationMap = loadLocationMap();

        List<StockTxnVO> vos = records.stream()
                .map(txn -> toVO(txn, materialMap, warehouseMap, locationMap))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 库存预占分页：回答「谁占用了库存」，按单号 / 物料 / 仓库 / 状态过滤，时间倒序。
     */
    public PageResult<ReservationVO> reservationPage(ReservationQuery query) {
        Page<InvReservation> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<InvReservation> wrapper = new LambdaQueryWrapper<InvReservation>()
                .like(StringUtils.hasText(query.getBizDocNo()), InvReservation::getBizDocNo, query.getBizDocNo())
                .eq(query.getMaterialId() != null, InvReservation::getMaterialId, query.getMaterialId())
                .eq(query.getWarehouseId() != null, InvReservation::getWarehouseId, query.getWarehouseId())
                .eq(query.getBizType() != null, InvReservation::getBizType, query.getBizType())
                .eq(query.getStatus() != null, InvReservation::getStatus, query.getStatus())
                .orderByDesc(InvReservation::getCreateTime)
                .orderByDesc(InvReservation::getId);

        invReservationMapper.selectPage(page, wrapper);

        List<InvReservation> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();
        Map<Long, WarehouseDTO> warehouseMap = loadWarehouseMap();

        List<ReservationVO> vos = records.stream()
                .map(reservation -> toVO(reservation, materialMap, warehouseMap))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 预占实体转 VO：业务类型与状态翻译成中文名称。
     */
    private ReservationVO toVO(InvReservation reservation, Map<Long, MaterialOptionDTO> materialMap,
                               Map<Long, WarehouseDTO> warehouseMap) {
        ReservationVO vo = new ReservationVO();
        vo.setId(reservation.getId());
        vo.setBizType(reservation.getBizType());
        vo.setBizTypeName(reservation.getBizType() != null && reservation.getBizType() == 1
                ? "销售订单预占" : "其他预占");
        vo.setBizDocNo(reservation.getBizDocNo());
        vo.setLineNo(reservation.getLineNo());
        vo.setMaterialId(reservation.getMaterialId());
        vo.setWarehouseId(reservation.getWarehouseId());
        vo.setQty(reservation.getQty());
        vo.setStatus(reservation.getStatus());
        vo.setStatusName(reservationStatusName(reservation.getStatus()));
        vo.setExpireTime(reservation.getExpireTime());
        vo.setConfirmTime(reservation.getConfirmTime());
        vo.setCreateTime(reservation.getCreateTime());

        MaterialOptionDTO material = materialMap.get(reservation.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
        WarehouseDTO warehouse = warehouseMap.get(reservation.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }

    /**
     * 预占状态翻译：0 生效中 / 1 已核销（全部出库） / 2 已释放（单据关闭）。
     */
    private String reservationStatusName(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case 0 -> "生效中";
            case 1 -> "已核销";
            case 2 -> "已释放";
            default -> "其他";
        };
    }

    /**
     * 余额实体转 VO：可用数量、库存金额由后端统一计算，避免前端口径不一致。
     */
    private StockVO toVO(InvStock stock, Map<Long, MaterialOptionDTO> materialMap,
                         Map<Long, WarehouseDTO> warehouseMap, Map<Long, LocationOptionDTO> locationMap) {
        StockVO vo = new StockVO();
        vo.setId(stock.getId());
        vo.setMaterialId(stock.getMaterialId());
        vo.setWarehouseId(stock.getWarehouseId());
        vo.setLocationId(stock.getLocationId());
        vo.setQtyOnHand(stock.getQtyOnHand());
        vo.setQtyLocked(stock.getQtyLocked());

        BigDecimal locked = stock.getQtyLocked() == null ? BigDecimal.ZERO : stock.getQtyLocked();
        vo.setAvailableQty(stock.getQtyOnHand().subtract(locked));
        vo.setAvgCost(stock.getAvgCost());
        vo.setStockAmount(stock.getQtyOnHand().multiply(stock.getAvgCost()).setScale(2, RoundingMode.HALF_UP));
        vo.setVersion(stock.getVersion());
        vo.setUpdateTime(stock.getUpdateTime());

        fillMaterial(vo, stock.getMaterialId(), materialMap);
        fillWarehouse(vo, stock.getWarehouseId(), warehouseMap);
        fillLocation(vo, stock.getLocationId(), locationMap);
        return vo;
    }

    /**
     * 台账实体转 VO：业务类型与方向翻译成中文名称。
     */
    private StockTxnVO toVO(InvStockTxn txn, Map<Long, MaterialOptionDTO> materialMap,
                            Map<Long, WarehouseDTO> warehouseMap, Map<Long, LocationOptionDTO> locationMap) {
        StockTxnVO vo = new StockTxnVO();
        vo.setId(txn.getId());
        vo.setTxnNo(txn.getTxnNo());
        vo.setBizType(txn.getBizType());
        vo.setBizTypeName(bizTypeName(txn.getBizType()));
        vo.setBizDocNo(txn.getBizDocNo());
        vo.setLineNo(txn.getLineNo());
        vo.setDirection(txn.getDirection());
        vo.setDirectionName(txn.getDirection() != null && txn.getDirection() == 1 ? "入库" : "出库");
        vo.setQty(txn.getQty());
        vo.setQtyBefore(txn.getQtyBefore());
        vo.setQtyAfter(txn.getQtyAfter());
        vo.setUnitCost(txn.getUnitCost());
        vo.setAmount(txn.getAmount());
        vo.setMaterialId(txn.getMaterialId());
        vo.setWarehouseId(txn.getWarehouseId());
        vo.setLocationId(txn.getLocationId());
        vo.setOperator(txn.getOperator());
        vo.setRemark(txn.getRemark());
        vo.setCreateTime(txn.getCreateTime());

        fillMaterial(vo, txn.getMaterialId(), materialMap);
        // 台账 VO 没有仓库编码字段，只补名称
        WarehouseDTO warehouse = warehouseMap.get(txn.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        fillLocation(vo, txn.getLocationId(), locationMap);
        return vo;
    }

    /**
     * 查询指定仓库下若干物料的移动加权平均单价。
     * 同一物料可能分布在多个货位（含未启用货位管理时的仓库级行），均价一致；
     * 按物料去重取第一条库存行的均价即可。供生产完工按领料成本估算成品单位成本。
     */
    public List<MaterialCostDTO> listAvgCosts(Long warehouseId, String materialIds) {
        if (warehouseId == null || !StringUtils.hasText(materialIds)) {
            return List.of();
        }
        List<Long> ids = Arrays.stream(materialIds.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(Long::valueOf)
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }

        List<InvStock> stocks = invStockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                .eq(InvStock::getWarehouseId, warehouseId)
                .in(InvStock::getMaterialId, ids)
                // 不排除 location_id=0：未启用货位管理时所有库存行都在仓库级行上
                .orderByAsc(InvStock::getMaterialId)
                .orderByAsc(InvStock::getLocationId));

        Map<Long, BigDecimal> costMap = new LinkedHashMap<>();
        for (InvStock stock : stocks) {
            costMap.putIfAbsent(stock.getMaterialId(),
                    stock.getAvgCost() == null ? BigDecimal.ZERO : stock.getAvgCost());
        }
        // 本次请求中任何物料都未查到库存行时补一条 0，避免调用方再判空
        for (Long id : ids) {
            costMap.putIfAbsent(id, BigDecimal.ZERO);
        }
        return costMap.entrySet().stream().map(entry -> {
            MaterialCostDTO dto = new MaterialCostDTO();
            dto.setMaterialId(entry.getKey());
            dto.setAvgCost(entry.getValue());
            return dto;
        }).toList();
    }

    /**
     * 查询若干物料的跨仓库可用量汇总，供 MRP 做净需求扣减。
     * 同一物料可能分布在多个仓库 / 货位，按物料合计现有量与锁库量；
     * 没有任何库存记录的物料也返回一行零值，避免调用方再做空值处理。
     * materialIds 用英文逗号分隔。
     */
    public List<MaterialAvailabilityDTO> listAvailability(String materialIds) {
        if (!StringUtils.hasText(materialIds)) {
            return List.of();
        }
        List<Long> ids = Arrays.stream(materialIds.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(Long::valueOf)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }

        List<InvStock> stocks = invStockMapper.selectList(new LambdaQueryWrapper<InvStock>()
                .in(InvStock::getMaterialId, ids));

        // materialId → [现有量合计, 锁库量合计]
        Map<Long, BigDecimal[]> aggMap = new LinkedHashMap<>();
        for (InvStock stock : stocks) {
            BigDecimal[] agg = aggMap.computeIfAbsent(stock.getMaterialId(),
                    key -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal onHand = stock.getQtyOnHand() == null ? BigDecimal.ZERO : stock.getQtyOnHand();
            BigDecimal locked = stock.getQtyLocked() == null ? BigDecimal.ZERO : stock.getQtyLocked();
            agg[0] = agg[0].add(onHand);
            agg[1] = agg[1].add(locked);
        }

        return ids.stream().map(id -> {
            BigDecimal[] agg = aggMap.getOrDefault(id, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            MaterialAvailabilityDTO dto = new MaterialAvailabilityDTO();
            dto.setMaterialId(id);
            dto.setQtyOnHand(agg[0]);
            dto.setQtyLocked(agg[1]);
            dto.setAvailableQty(agg[0].subtract(agg[1]));
            return dto;
        }).toList();
    }

    /**
     * 业务类型翻译：与库存服务过账时写入的 biz_type 约定一致，后续扩展在此追加。
     */
    private String bizTypeName(Integer bizType) {
        if (bizType == null) {
            return "";
        }
        return switch (bizType) {
            case 1 -> "采购入库";
            case 2 -> "销售出库";
            case 3 -> "生产领料";
            case 4 -> "生产入库";
            case 5 -> "盘点调整";
            default -> "其他";
        };
    }

    /** 补物料编码、名称、规格、单位 */
    private void fillMaterial(StockVO vo, Long materialId, Map<Long, MaterialOptionDTO> materialMap) {
        MaterialOptionDTO material = materialMap.get(materialId);
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
    }

    /** 补物料编码、名称、规格、单位（台账 VO） */
    private void fillMaterial(StockTxnVO vo, Long materialId, Map<Long, MaterialOptionDTO> materialMap) {
        MaterialOptionDTO material = materialMap.get(materialId);
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
    }

    /** 补仓库编码、名称（余额 VO） */
    private void fillWarehouse(StockVO vo, Long warehouseId, Map<Long, WarehouseDTO> warehouseMap) {
        WarehouseDTO warehouse = warehouseMap.get(warehouseId);
        if (warehouse != null) {
            vo.setWarehouseCode(warehouse.getWarehouseCode());
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
    }

    /** 补货位编码、名称；货位 ID 为 0 表示未指定货位，不补 */
    private void fillLocation(StockVO vo, Long locationId, Map<Long, LocationOptionDTO> locationMap) {
        LocationOptionDTO location = locationMap.get(locationId);
        if (location != null) {
            vo.setLocationCode(location.getLocationCode());
            vo.setLocationName(location.getLocationName());
        }
    }

    /** 补货位编码、名称（台账 VO） */
    private void fillLocation(StockTxnVO vo, Long locationId, Map<Long, LocationOptionDTO> locationMap) {
        LocationOptionDTO location = locationMap.get(locationId);
        if (location != null) {
            vo.setLocationCode(location.getLocationCode());
            vo.setLocationName(location.getLocationName());
        }
    }

    /** 拉取启用物料，转 id → DTO 映射 */
    /** 物料选项：走 60s 本地缓存，避免每次分页都发 Feign */
    private Map<Long, MaterialOptionDTO> loadMaterialMap() {
        return platformDataCache.materialOptions().stream()
                .collect(Collectors.toMap(MaterialOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /** 仓库选项：走 60s 本地缓存 */
    private Map<Long, WarehouseDTO> loadWarehouseMap() {
        return platformDataCache.warehouseOptions().stream()
                .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity(), (a, b) -> a));
    }

    /** 货位选项：走 60s 本地缓存 */
    private Map<Long, LocationOptionDTO> loadLocationMap() {
        return platformDataCache.locationOptions(null).stream()
                .collect(Collectors.toMap(LocationOptionDTO::getId, Function.identity(), (a, b) -> a));
    }
}

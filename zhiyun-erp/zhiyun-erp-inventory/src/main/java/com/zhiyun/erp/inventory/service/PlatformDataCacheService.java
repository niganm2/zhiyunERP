package com.zhiyun.erp.inventory.service;

import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 主数据选项的本地缓存包装。
 * <p>
 * 库存查询页只需要「物料 / 仓库 / 货位」的名称补齐，属于典型的低频变更主数据。
 * 每次分页都发 3 次 Feign 是库存分页耗时的主要来源，这里以短 TTL（60s）缓存结果，
 * 既消掉远程调用，又不会让主数据长时间不可见。
 * <p>
 * 返回值统一为 ArrayList：缓存反序列化要求可实例化的集合类型。
 */
@Service
@RequiredArgsConstructor
public class PlatformDataCacheService {

    private final PlatformClient platformClient;

    @Cacheable(cacheNames = "frontMaterialOptions", key = "'all'")
    public List<MaterialOptionDTO> materialOptions() {
        Result<List<MaterialOptionDTO>> result = platformClient.listMaterialOptions();
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }

    @Cacheable(cacheNames = "frontWarehouseOptions", key = "'all'")
    public List<WarehouseDTO> warehouseOptions() {
        Result<List<WarehouseDTO>> result = platformClient.listWarehouseOptions();
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }

    @Cacheable(cacheNames = "frontLocationOptions",
            key = "#p0 == null ? 'all' : #p0.toString()")
    public List<LocationOptionDTO> locationOptions(Long warehouseId) {
        Result<List<LocationOptionDTO>> result = platformClient.listLocationOptions(warehouseId);
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }
}

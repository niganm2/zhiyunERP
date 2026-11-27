package com.zhiyun.erp.production.service;

import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.BomOptionDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.SupplierPriceDefaultDTO;
import com.zhiyun.erp.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 主数据选项的本地缓存包装。
 * <p>
 * MRP 每次运算都要拉 BOM、物料、供应商默认价格三类主数据，属于低频变更数据。
 * 这些远程调用与算法本身无关，缓存 60 秒即可显著缩短运算耗时。
 * <p>
 * 返回值统一为 ArrayList：缓存反序列化要求可实例化的集合类型。
 */
@Service
@RequiredArgsConstructor
public class PlatformDataCacheService {

    private final PlatformClient platformClient;

    @Cacheable(cacheNames = "frontBomOptions", key = "'all'")
    public List<BomOptionDTO> bomOptions() {
        Result<List<BomOptionDTO>> result = platformClient.listBomOptions();
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }

    @Cacheable(cacheNames = "frontMaterialOptions", key = "'all'")
    public List<MaterialOptionDTO> materialOptions() {
        Result<List<MaterialOptionDTO>> result = platformClient.listMaterialOptions();
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }

    @Cacheable(cacheNames = "frontSupplierPriceDefaults",
            key = "#p0 == null ? 'today' : #p0")
    public List<SupplierPriceDefaultDTO> supplierPriceDefaults(String date) {
        Result<List<SupplierPriceDefaultDTO>> result = platformClient.listSupplierPriceDefaults(date);
        if (result == null || result.getData() == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(result.getData());
    }
}

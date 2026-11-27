package com.fmeca.admin.sys;

import com.fmeca.common.api.Result;
import com.fmeca.framework.param.ParamFacade;
import com.fmeca.framework.sys.facade.DictFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 全局元数据只读接口（字典、业务参数）。
 * 二者均为全局表，在任何工厂下都可读（M0-05 验收项）。
 */
@RestController
@RequestMapping("/sys")
@RequiredArgsConstructor
public class SysMetaController {

    private final DictFacade dictFacade;
    private final ParamFacade paramFacade;

    @GetMapping("/dict/type/{dictType}")
    public Result<List<Map<String, String>>> dict(@PathVariable String dictType) {
        return Result.ok(dictFacade.listByType(dictType));
    }

    @GetMapping("/param/{paramKey}")
    public Result<String> param(@PathVariable String paramKey) {
        return Result.ok(paramFacade.raw(paramKey));
    }

    /** 刷新字典缓存 */
    @PostMapping("/dict/refresh")
    public Result<Void> refreshDict() {
        dictFacade.refresh();
        return Result.ok();
    }
}

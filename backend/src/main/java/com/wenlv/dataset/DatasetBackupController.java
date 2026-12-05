package com.wenlv.dataset;

import com.wenlv.common.Result;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 数据集备份接口，仅 ADMIN 可调用。
 */
@RestController
@Profile({"cloud", "obs"})
@RequestMapping("/api/v1/dataset")
public class DatasetBackupController {

    private final DatasetBackupService datasetBackupService;

    public DatasetBackupController(DatasetBackupService datasetBackupService) {
        this.datasetBackupService = datasetBackupService;
    }

    @PostMapping("/backup")
    public Result<Map<String, Object>> backup(@RequestParam(required = false) String date) {
        return Result.ok(datasetBackupService.backup(date));
    }
}
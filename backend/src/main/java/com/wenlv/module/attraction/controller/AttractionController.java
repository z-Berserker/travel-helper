package com.wenlv.module.attraction.controller;

import com.wenlv.common.PageResult;
import com.wenlv.common.Result;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.service.AttractionService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 景区接口。
 */
@RestController
@RequestMapping("/api/v1/attractions")
public class AttractionController {

    private final AttractionService attractionService;

    public AttractionController(AttractionService attractionService) {
        this.attractionService = attractionService;
    }

    @GetMapping
    public Result<PageResult<Attraction>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String sortOrder) {
        return Result.ok(attractionService.page(page, size, keyword, city, province, level, category,
                minPrice, maxPrice, sortBy, sortOrder));
    }

    @GetMapping("/regions")
    public Result<List<Map<String, Object>>> regions() {
        return Result.ok(attractionService.regions());
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(attractionService.stats());
    }

    @GetMapping("/{id}")
    public Result<Attraction> detail(@PathVariable Long id) {
        return Result.ok(attractionService.getById(id));
    }

    @PostMapping
    public Result<Attraction> create(@RequestBody Attraction attraction) {
        return Result.ok(attractionService.create(attraction));
    }

    @PutMapping("/{id}")
    public Result<Attraction> update(@PathVariable Long id, @RequestBody Attraction attraction) {
        return Result.ok(attractionService.update(id, attraction));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        attractionService.delete(id);
        return Result.ok();
    }
}
package com.wenlv.module.hotel.controller;

import com.wenlv.common.PageResult;
import com.wenlv.common.Result;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.service.HotelService;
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

/**
 * 酒店接口：性价比排行、分页、详情、增删改。
 * 类似千问点外卖的酒店推荐能力，每个酒店带美团预订链接。
 */
@RestController
@RequestMapping("/api/v1/hotels")
public class HotelController {

    private final HotelService hotelService;

    public HotelController(HotelService hotelService) {
        this.hotelService = hotelService;
    }

    /**
     * 性价比推荐排行（核心能力）。
     * GET /api/v1/hotels/recommend?city=广州&keyword=长隆&limit=10
     */
    @GetMapping("/recommend")
    public Result<List<Hotel>> recommend(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "10") Integer limit) {
        return Result.ok(hotelService.recommend(city, keyword, limit));
    }

    /**
     * 有酒店的城市列表。
     */
    @GetMapping("/cities")
    public Result<List<String>> cities() {
        return Result.ok(hotelService.cities());
    }

    /**
     * 分页查询酒店。
     */
    @GetMapping
    public Result<PageResult<Hotel>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice) {
        return Result.ok(hotelService.page(page, size, city, keyword, minPrice, maxPrice));
    }

    @GetMapping("/{id}")
    public Result<Hotel> detail(@PathVariable Long id) {
        return Result.ok(hotelService.getById(id));
    }

    @PostMapping
    public Result<Hotel> create(@RequestBody Hotel hotel) {
        return Result.ok(hotelService.create(hotel));
    }

    @PutMapping("/{id}")
    public Result<Hotel> update(@PathVariable Long id, @RequestBody Hotel hotel) {
        return Result.ok(hotelService.update(id, hotel));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        hotelService.delete(id);
        return Result.ok();
    }
}

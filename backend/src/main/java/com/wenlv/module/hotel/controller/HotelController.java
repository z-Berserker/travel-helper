package com.wenlv.module.hotel.controller;

import com.wenlv.common.PageResult;
import com.wenlv.common.Result;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.entity.HotelPriceCalendar;
import com.wenlv.module.hotel.entity.HotelReview;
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
import java.util.Map;

/**
 * 酒店接口：性价比排行、详情（含价格日历+评论）、价格日历、评论、增删改。
 * 每个酒店带美团深链（直达城市页+酒店名搜索）。
 */
@RestController
@RequestMapping("/api/v1/hotels")
public class HotelController {

    private final HotelService hotelService;

    public HotelController(HotelService hotelService) {
        this.hotelService = hotelService;
    }

    /** 性价比推荐排行（cities：逗号分隔城市集合，选省份时由前端展开） */
    @GetMapping("/recommend")
    public Result<List<Hotel>> recommend(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String cities,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "10") Integer limit) {
        return Result.ok(hotelService.recommend(city, cities, keyword, limit));
    }

    /** 有酒店的城市列表 */
    @GetMapping("/cities")
    public Result<List<String>> cities() {
        return Result.ok(hotelService.cities());
    }

    /** 分页查询酒店（cities：逗号分隔的城市集合，用于“选省份=查全省”场景） */
    @GetMapping
    public Result<PageResult<Hotel>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String cities,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice) {
        return Result.ok(hotelService.page(page, size, city, cities, keyword, minPrice, maxPrice));
    }

    /** 酒店详情（含价格日历30天 + 评论列表） */
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(hotelService.detail(id));
    }

    /** 价格日历 */
    @GetMapping("/{id}/prices")
    public Result<List<HotelPriceCalendar>> priceCalendar(
            @PathVariable Long id,
            @RequestParam(defaultValue = "30") int days) {
        return Result.ok(hotelService.priceCalendar(id, days));
    }

    /** 评论列表 */
    @GetMapping("/{id}/reviews")
    public Result<List<HotelReview>> reviews(@PathVariable Long id) {
        return Result.ok(hotelService.reviews(id));
    }

    /** 添加评论 */
    @PostMapping("/{id}/reviews")
    public Result<HotelReview> addReview(@PathVariable Long id, @RequestBody HotelReview review) {
        return Result.ok(hotelService.addReview(id, review));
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

package com.wenlv.module.hotel.controller;

import com.wenlv.amap.client.CtripClient;
import com.wenlv.common.Result;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.service.HotelService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【携程酒店反查接口】按酒店 ID 实时反查携程详情页直链。
 * 修复存量 meituan_url 与酒店名称对应关系错乱的问题：
 * 点击「携程预订」时由后端按酒店名 + 城市调携程联想接口重新匹配 hotelId，
 * 结果缓存在内存（酒店数据静态，无失效问题）。
 */
@RestController
@RequestMapping("/api/v1/hotels")
public class HotelCtripLinkController {

    private final HotelService hotelService;
    private final CtripClient ctripClient;

    /** hotelId → 携程详情页直链；值可为 null（已确认携程无对应门店，避免重复反查） */
    private final Map<Long, String> linkCache = new ConcurrentHashMap<>();

    public HotelCtripLinkController(HotelService hotelService, CtripClient ctripClient) {
        this.hotelService = hotelService;
        this.ctripClient = ctripClient;
    }

    @GetMapping("/{id}/ctrip-link")
    public Result<Map<String, String>> ctripLink(@PathVariable Long id) {
        String cached = linkCache.get(id);
        if (cached != null) {
            return Result.ok(Map.of("url", cached));
        }
        if (linkCache.containsKey(id)) {
            // 已确认无对应门店：返回 null 让前端降级提示
            return Result.ok(Map.of("url", ""));
        }

        Hotel hotel = hotelService.getById(id);
        if (hotel == null) {
            return Result.ok(Map.of("url", ""));
        }

        List<CtripClient.CtripHotel> candidates = ctripClient.suggestHotels(hotel.getName());
        CtripClient.CtripHotel best = ctripClient.bestMatch(
                hotel.getName(),
                hotel.getCity(),
                hotel.getLat() == null ? null : hotel.getLat().doubleValue(),
                hotel.getLng() == null ? null : hotel.getLng().doubleValue(),
                candidates);

        String url = best == null ? null : "https://hotels.ctrip.com/hotels/" + best.id() + ".html";
        linkCache.put(id, url == null ? "" : url);
        return Result.ok(Map.of("url", url == null ? "" : url));
    }
}

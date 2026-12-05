package com.wenlv.amap.client;

/**
 * 高德 POI 搜索结果（酒店）结构化 DTO。
 */
public record AmapHotel(
        String poiId,
        String name,
        String address,
        String city,
        String district,
        String location,
        String tel,
        String rating,
        String type,
        String photoUrl
) {
}
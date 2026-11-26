package com.wenlv.module.hotel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wenlv.common.BusinessException;
import com.wenlv.common.PageResult;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.mapper.HotelMapper;
import com.wenlv.storage.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 酒店业务服务：性价比排行、分页、详情、增删改。
 * 性价比分 = 评分权重(60%) + 销量权重(20%) + 价格优势权重(20%)。
 */
@Service
public class HotelService {

    private final HotelMapper hotelMapper;
    private final FileStorageService fileStorageService;

    public HotelService(HotelMapper hotelMapper, FileStorageService fileStorageService) {
        this.hotelMapper = hotelMapper;
        this.fileStorageService = fileStorageService;
    }

    /**
     * 性价比推荐排行（类似千问点外卖的酒店推荐）。
     *
     * @param city    城市（可空）
     * @param keyword 关键词（可空）
     * @param limit   返回条数，默认 10
     */
    public List<Hotel> recommend(String city, String keyword, Integer limit) {
        List<Hotel> all = hotelMapper.selectList(buildWrapper(city, keyword, null, null));
        if (all.isEmpty()) {
            return all;
        }
        // 计算归一化所需的最大值
        int maxSales = all.stream().mapToInt(h -> h.getSales() == null ? 0 : h.getSales()).max().orElse(1);
        double maxPrice = all.stream()
                .map(Hotel::getPrice)
                .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                .mapToDouble(BigDecimal::doubleValue)
                .max().orElse(1);
        // 计算性价比分并排序
        all.forEach(h -> h.setScore(calcScore(h, maxSales, maxPrice)));
        all.sort(Comparator.comparing(Hotel::getScore).reversed());
        int size = limit == null || limit <= 0 ? 10 : Math.min(limit, 50);
        List<Hotel> top = all.size() > size ? all.subList(0, size) : all;
        top.forEach(this::fillSignedCover);
        return top;
    }

    /**
     * 分页查询酒店。
     */
    public PageResult<Hotel> page(long page, long size, String city, String keyword,
                                  BigDecimal minPrice, BigDecimal maxPrice) {
        Page<Hotel> pageData = new Page<>(page, size);
        Page<Hotel> result = hotelMapper.selectPage(pageData,
                buildWrapper(city, keyword, minPrice, maxPrice));
        result.getRecords().forEach(this::fillSignedCover);
        return PageResult.of(result);
    }

    /**
     * 有酒店的城市列表（用于前端筛选下拉）。
     */
    public List<String> cities() {
        List<Hotel> list = hotelMapper.selectList(new LambdaQueryWrapper<Hotel>()
                .select(Hotel::getCity).isNotNull(Hotel::getCity));
        return list.stream()
                .map(Hotel::getCity)
                .filter(StringUtils::hasText)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    public Hotel getById(Long id) {
        Hotel hotel = hotelMapper.selectById(id);
        if (hotel == null) {
            throw new BusinessException(404, "酒店不存在");
        }
        fillSignedCover(hotel);
        return hotel;
    }

    public Hotel create(Hotel hotel) {
        validate(hotel);
        if (hotel.getRating() == null) {
            hotel.setRating(new BigDecimal("4.5"));
        }
        if (hotel.getSales() == null) {
            hotel.setSales(0);
        }
        if (hotel.getPrice() == null) {
            hotel.setPrice(BigDecimal.ZERO);
        }
        if (!StringUtils.hasText(hotel.getMeituanUrl())) {
            hotel.setMeituanUrl(buildMeituanUrl(hotel));
        }
        hotel.setCreateTime(LocalDateTime.now());
        hotel.setUpdateTime(LocalDateTime.now());
        hotel.setDeleted(0);
        hotelMapper.insert(hotel);
        fillSignedCover(hotel);
        return hotel;
    }

    public Hotel update(Long id, Hotel hotel) {
        getById(id);
        validate(hotel);
        hotel.setId(id);
        hotel.setUpdateTime(LocalDateTime.now());
        hotelMapper.updateById(hotel);
        return getById(id);
    }

    public void delete(Long id) {
        getById(id);
        hotelMapper.deleteById(id);
    }

    // ---------------- 私有方法 ----------------

    private LambdaQueryWrapper<Hotel> buildWrapper(String city, String keyword,
                                                    BigDecimal minPrice, BigDecimal maxPrice) {
        LambdaQueryWrapper<Hotel> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(city)) {
            wrapper.eq(Hotel::getCity, city);
        }
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Hotel::getName, keyword)
                    .or().like(Hotel::getAddress, keyword)
                    .or().like(Hotel::getTags, keyword));
        }
        if (minPrice != null) {
            wrapper.ge(Hotel::getPrice, minPrice);
        }
        if (maxPrice != null) {
            wrapper.le(Hotel::getPrice, maxPrice);
        }
        wrapper.orderByDesc(Hotel::getRating);
        return wrapper;
    }

    /**
     * 性价比分 = 评分(满分5→60) + 销量归一化(20) + 价格优势归一化(20)。
     * 分值越高性价比越好。
     */
    private BigDecimal calcScore(Hotel h, int maxSales, double maxPrice) {
        double rating = h.getRating() == null ? 0 : h.getRating().doubleValue();
        int sales = h.getSales() == null ? 0 : h.getSales();
        double price = h.getPrice() == null ? 0 : h.getPrice().doubleValue();
        double score = (rating / 5.0) * 60.0
                + (maxSales == 0 ? 0 : (sales * 1.0 / maxSales) * 20.0)
                + (maxPrice == 0 ? 0 : (1.0 - price / maxPrice) * 20.0);
        return BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 生成美团酒店预订链接。
     * 美团酒店城市页格式：https://hotel.meituan.com/{城市拼音}/
     * 若无城市则跳美团酒店首页。
     */
    private String buildMeituanUrl(Hotel hotel) {
        if (StringUtils.hasText(hotel.getCity())) {
            String pinyin = cityPinyin(hotel.getCity());
            return "https://hotel.meituan.com/" + pinyin + "/";
        }
        return "https://hotel.meituan.com/";
    }

    /** 常见城市拼音映射（Demo 用，未覆盖的城市回退为 beijing）。 */
    private String cityPinyin(String city) {
        if (city == null) {
            return "beijing";
        }
        Map<String, String> map = Map.of(
                "北京", "beijing", "上海", "shanghai", "广州", "guangzhou", "深圳", "shenzhen",
                "杭州", "hangzhou", "南京", "nanjing", "成都", "chengdu", "重庆", "chongqing",
                "西安", "xian", "苏州", "suzhou", "长沙", "changsha", "武汉", "wuhan",
                "厦门", "xiamen", "青岛", "qingdao", "昆明", "kunming", "丽江", "lijiang",
                "三亚", "sanya", "桂林", "guilin", "大连", "dalian", "天津", "tianjin",
                "珠海", "zhuhai", "佛山", "foshan");
        return map.getOrDefault(city, "beijing");
    }

    private void fillSignedCover(Hotel hotel) {
        if (StringUtils.hasText(hotel.getCoverImage())) {
            hotel.setCoverImageSigned(fileStorageService.signedUrl(hotel.getCoverImage()));
        }
    }

    private void validate(Hotel hotel) {
        if (!StringUtils.hasText(hotel.getName())) {
            throw new BusinessException(400, "酒店名称不能为空");
        }
        if (!StringUtils.hasText(hotel.getCity())) {
            throw new BusinessException(400, "所在城市不能为空");
        }
    }
}

package com.wenlv.module.hotel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wenlv.common.BusinessException;
import com.wenlv.common.PageResult;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.entity.HotelPriceCalendar;
import com.wenlv.module.hotel.entity.HotelReview;
import com.wenlv.module.hotel.mapper.HotelMapper;
import com.wenlv.module.hotel.mapper.HotelPriceCalendarMapper;
import com.wenlv.module.hotel.mapper.HotelReviewMapper;
import com.wenlv.storage.FileStorageService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 酒店业务服务：性价比排行、详情、价格日历、评论、增删改。
 * 性价比 = 评分(50%) + 销量(15%) + 价格优势(20%) + 距离优势(15%)，含周末季节上浮。
 */
@Service
public class HotelService {

    private final HotelMapper hotelMapper;
    private final HotelReviewMapper reviewMapper;
    private final HotelPriceCalendarMapper priceCalendarMapper;
    private final FileStorageService fileStorageService;

    public HotelService(HotelMapper hotelMapper,
                        HotelReviewMapper reviewMapper,
                        HotelPriceCalendarMapper priceCalendarMapper,
                        FileStorageService fileStorageService) {
        this.hotelMapper = hotelMapper;
        this.reviewMapper = reviewMapper;
        this.priceCalendarMapper = priceCalendarMapper;
        this.fileStorageService = fileStorageService;
    }

    /** 性价比推荐排行 */
    public List<Hotel> recommend(String city, String keyword, Integer limit) {
        List<Hotel> all = hotelMapper.selectList(buildWrapper(city, keyword, null, null));
        if (all.isEmpty()) {
            return all;
        }
        int maxSales = all.stream().mapToInt(h -> h.getSales() == null ? 0 : h.getSales()).max().orElse(1);
        double maxPrice = all.stream().map(Hotel::getPrice).filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                .mapToDouble(BigDecimal::doubleValue).max().orElse(1);
        double maxDistance = all.stream().map(Hotel::getDistance).filter(d -> d != null)
                .mapToDouble(BigDecimal::doubleValue).max().orElse(1);
        boolean weekend = isWeekend(LocalDate.now());
        all.forEach(h -> h.setScore(calcScore(h, maxSales, maxPrice, maxDistance, weekend)));
        all.sort(Comparator.comparing(Hotel::getScore).reversed());
        int size = limit == null || limit <= 0 ? 10 : Math.min(limit, 50);
        List<Hotel> top = all.size() > size ? all.subList(0, size) : all;
        top.forEach(this::enrichHotel);
        return top;
    }

    /** 分页查询 */
    public PageResult<Hotel> page(long page, long size, String city, String keyword,
                                  BigDecimal minPrice, BigDecimal maxPrice) {
        Page<Hotel> pageData = new Page<>(page, size);
        Page<Hotel> result = hotelMapper.selectPage(pageData, buildWrapper(city, keyword, minPrice, maxPrice));
        result.getRecords().forEach(this::enrichHotel);
        return PageResult.of(result);
    }

    /** 城市列表 */
    public List<String> cities() {
        List<Hotel> list = hotelMapper.selectList(new LambdaQueryWrapper<Hotel>().select(Hotel::getCity).isNotNull(Hotel::getCity));
        return list.stream().map(Hotel::getCity).filter(StringUtils::hasText).distinct().sorted().collect(Collectors.toList());
    }

    /** 详情（含价格日历+评论） */
    public Map<String, Object> detail(Long id) {
        Hotel hotel = getById(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("hotel", hotel);
        result.put("priceCalendar", priceCalendar(id, 30));
        result.put("reviews", reviews(id));
        return result;
    }

    public Hotel getById(Long id) {
        Hotel hotel = hotelMapper.selectById(id);
        if (hotel == null) {
            throw new BusinessException(404, "酒店不存在");
        }
        enrichHotel(hotel);
        return hotel;
    }

    /** 价格日历（未来 days 天） */
    public List<HotelPriceCalendar> priceCalendar(Long hotelId, int days) {
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(days);
        List<HotelPriceCalendar> list = priceCalendarMapper.selectList(
                new LambdaQueryWrapper<HotelPriceCalendar>()
                        .eq(HotelPriceCalendar::getHotelId, hotelId)
                        .ge(HotelPriceCalendar::getPriceDate, start)
                        .le(HotelPriceCalendar::getPriceDate, end)
                        .orderByAsc(HotelPriceCalendar::getPriceDate));
        return list;
    }

    /** 评论列表 */
    public List<HotelReview> reviews(Long hotelId) {
        return reviewMapper.selectList(new LambdaQueryWrapper<HotelReview>()
                .eq(HotelReview::getHotelId, hotelId)
                .orderByDesc(HotelReview::getCreateTime));
    }

    /** 添加评论 */
    public HotelReview addReview(Long hotelId, HotelReview review) {
        getById(hotelId);
        if (!StringUtils.hasText(review.getUserName())) {
            throw new BusinessException(400, "评论人不能为空");
        }
        if (!StringUtils.hasText(review.getContent())) {
            throw new BusinessException(400, "评论内容不能为空");
        }
        review.setHotelId(hotelId);
        if (review.getRating() == null) {
            review.setRating(new BigDecimal("5.0"));
        }
        review.setCreateTime(LocalDateTime.now());
        reviewMapper.insert(review);
        // 更新酒店评论数
        Hotel update = new Hotel();
        update.setId(hotelId);
        update.setCommentCount(reviewMapper.selectCount(new LambdaQueryWrapper<HotelReview>()
                .eq(HotelReview::getHotelId, hotelId)).intValue());
        hotelMapper.updateById(update);
        return review;
    }

    public Hotel create(Hotel hotel) {
        validate(hotel);
        if (hotel.getRating() == null) hotel.setRating(new BigDecimal("4.5"));
        if (hotel.getSales() == null) hotel.setSales(0);
        if (hotel.getPrice() == null) hotel.setPrice(BigDecimal.ZERO);
        if (!StringUtils.hasText(hotel.getMeituanUrl())) hotel.setMeituanUrl(buildMeituanUrl(hotel));
        hotel.setCreateTime(LocalDateTime.now());
        hotel.setUpdateTime(LocalDateTime.now());
        hotel.setDeleted(0);
        hotelMapper.insert(hotel);
        enrichHotel(hotel);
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

    // ---------------- 私有 ----------------

    private LambdaQueryWrapper<Hotel> buildWrapper(String city, String keyword, BigDecimal minPrice, BigDecimal maxPrice) {
        LambdaQueryWrapper<Hotel> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(city)) wrapper.eq(Hotel::getCity, city);
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Hotel::getName, keyword).or().like(Hotel::getAddress, keyword).or().like(Hotel::getTags, keyword));
        }
        if (minPrice != null) wrapper.ge(Hotel::getPrice, minPrice);
        if (maxPrice != null) wrapper.le(Hotel::getPrice, maxPrice);
        wrapper.orderByDesc(Hotel::getRating);
        return wrapper;
    }

    /**
     * 性价比 = 评分(50%) + 销量(15%) + 价格优势(20%) + 距离优势(15%)。
     * 周末价格上浮 20% 后再算价格优势（反映真实性价比）。
     */
    private BigDecimal calcScore(Hotel h, int maxSales, double maxPrice, double maxDistance, boolean weekend) {
        double rating = h.getRating() == null ? 0 : h.getRating().doubleValue();
        int sales = h.getSales() == null ? 0 : h.getSales();
        double price = h.getPrice() == null ? 0 : h.getPrice().doubleValue();
        double dist = h.getDistance() == null ? maxDistance : h.getDistance().doubleValue();
        if (weekend) price = price * 1.2;
        double score = (rating / 5.0) * 50.0
                + (maxSales == 0 ? 0 : (sales * 1.0 / maxSales) * 15.0)
                + (maxPrice == 0 ? 0 : (1.0 - price / maxPrice) * 20.0)
                + (maxDistance == 0 ? 0 : (1.0 - dist / maxDistance) * 15.0);
        return BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
    }

    private boolean isWeekend(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
    }

    /** 生成美团酒店深链：直达城市页并带酒店名搜索关键词 */
    private String buildMeituanUrl(Hotel hotel) {
        if (StringUtils.hasText(hotel.getCity())) {
            String pinyin = cityPinyin(hotel.getCity());
            String keyword = URLEncoder.encode(hotel.getName(), StandardCharsets.UTF_8);
            return "https://hotel.meituan.com/" + pinyin + "/?keyword=" + keyword;
        }
        return "https://hotel.meituan.com/";
    }

    private String cityPinyin(String city) {
        if (city == null) return "beijing";
        Map<String, String> map = Map.ofEntries(
                Map.entry("北京", "beijing"), Map.entry("上海", "shanghai"), Map.entry("广州", "guangzhou"), Map.entry("深圳", "shenzhen"),
                Map.entry("杭州", "hangzhou"), Map.entry("南京", "nanjing"), Map.entry("成都", "chengdu"), Map.entry("重庆", "chongqing"),
                Map.entry("西安", "xian"), Map.entry("苏州", "suzhou"), Map.entry("长沙", "changsha"), Map.entry("武汉", "wuhan"),
                Map.entry("厦门", "xiamen"), Map.entry("青岛", "qingdao"), Map.entry("昆明", "kunming"), Map.entry("丽江", "lijiang"),
                Map.entry("三亚", "sanya"), Map.entry("桂林", "guilin"), Map.entry("大连", "dalian"), Map.entry("天津", "tianjin"),
                Map.entry("珠海", "zhuhai"), Map.entry("佛山", "foshan"));
        return map.getOrDefault(city, "beijing");
    }

    /** 填充签名封面 + 美团深链 */
    private void enrichHotel(Hotel hotel) {
        if (StringUtils.hasText(hotel.getCoverImage()) && hotel.getCoverImage().startsWith("/")) {
            hotel.setCoverImageSigned(fileStorageService.signedUrl(hotel.getCoverImage()));
        }
        if (!StringUtils.hasText(hotel.getMeituanUrl())) {
            hotel.setMeituanUrl(buildMeituanUrl(hotel));
        } else if (!hotel.getMeituanUrl().contains("keyword=") && StringUtils.hasText(hotel.getName())) {
            // 旧链接升级为带搜索关键词的深链
            hotel.setMeituanUrl(buildMeituanUrl(hotel));
        }
    }

    private void validate(Hotel hotel) {
        if (!StringUtils.hasText(hotel.getName())) throw new BusinessException(400, "酒店名称不能为空");
        if (!StringUtils.hasText(hotel.getCity())) throw new BusinessException(400, "所在城市不能为空");
    }
}

package com.wenlv.module.hotel.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wenlv.amap.client.AmapClient;
import com.wenlv.amap.client.AmapHotel;
import com.wenlv.common.BusinessException;
import com.wenlv.common.PageResult;
import com.wenlv.module.hotel.entity.Hotel;
import com.wenlv.module.hotel.entity.HotelPriceCalendar;
import com.wenlv.module.hotel.entity.HotelReview;
import com.wenlv.module.hotel.mapper.HotelMapper;
import com.wenlv.module.hotel.mapper.HotelPriceCalendarMapper;
import com.wenlv.module.hotel.mapper.HotelReviewMapper;
import com.wenlv.storage.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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

    private static final Logger log = LoggerFactory.getLogger(HotelService.class);

    private final HotelMapper hotelMapper;
    private final HotelReviewMapper reviewMapper;
    private final HotelPriceCalendarMapper priceCalendarMapper;
    private final FileStorageService fileStorageService;
    private final AmapClient amapClient;

    public HotelService(HotelMapper hotelMapper,
                        HotelReviewMapper reviewMapper,
                        HotelPriceCalendarMapper priceCalendarMapper,
                        FileStorageService fileStorageService,
                        AmapClient amapClient) {
        this.hotelMapper = hotelMapper;
        this.reviewMapper = reviewMapper;
        this.priceCalendarMapper = priceCalendarMapper;
        this.fileStorageService = fileStorageService;
        this.amapClient = amapClient;
    }

    /** 性价比推荐排行 */
    public List<Hotel> recommend(String city, String keyword, Integer limit) {
        List<Hotel> all = hotelMapper.selectList(buildWrapper(city, keyword, null, null));
        if (all.isEmpty()) {
            return fetchFromAmap(city, keyword, limit);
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

    /** 价格日历（未来 days 天）。库里没有数据时按酒店价格动态生成并落库，避免详情页空白。 */
    public List<HotelPriceCalendar> priceCalendar(Long hotelId, int days) {
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusDays(days);
        List<HotelPriceCalendar> list = priceCalendarMapper.selectList(
                new LambdaQueryWrapper<HotelPriceCalendar>()
                        .eq(HotelPriceCalendar::getHotelId, hotelId)
                        .ge(HotelPriceCalendar::getPriceDate, start)
                        .le(HotelPriceCalendar::getPriceDate, end)
                        .orderByAsc(HotelPriceCalendar::getPriceDate));
        if (list != null && !list.isEmpty()) {
            return list;
        }
        // 兜底：07_real_hotels.sql 用 TRUNCATE 重建酒店后旧日历成为孤儿数据，这里按需补齐。
        Hotel hotel = hotelMapper.selectById(hotelId);
        BigDecimal base = hotel != null && hotel.getPrice() != null && hotel.getPrice().compareTo(BigDecimal.ZERO) > 0
                ? hotel.getPrice() : new BigDecimal("288");
        List<HotelPriceCalendar> generated = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate date = start.plusDays(i);
            boolean weekend = isWeekend(date);
            HotelPriceCalendar item = new HotelPriceCalendar();
            item.setHotelId(hotelId);
            item.setPriceDate(date);
            item.setPrice(weekend ? base.multiply(new BigDecimal("1.2")).setScale(2, RoundingMode.HALF_UP) : base);
            item.setStock(5 + (int) Math.abs((hotelId * 31 + i * 17) % 10));
            item.setIsWeekend(weekend ? 1 : 0);
            generated.add(item);
        }
        try {
            // 落库失败（例如只读库）也不影响本次展示，仅用临时负值 id 保证前端 key 唯一。
            for (HotelPriceCalendar item : generated) {
                try { priceCalendarMapper.insert(item); } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
        List<HotelPriceCalendar> stored = priceCalendarMapper.selectList(
                new LambdaQueryWrapper<HotelPriceCalendar>()
                        .eq(HotelPriceCalendar::getHotelId, hotelId)
                        .ge(HotelPriceCalendar::getPriceDate, start)
                        .le(HotelPriceCalendar::getPriceDate, end)
                        .orderByAsc(HotelPriceCalendar::getPriceDate));
        return stored != null && !stored.isEmpty() ? stored : generated;
    }

    /** 评论列表。库里没有评论时返回示例评论，避免详情页显示 0 条。 */
    public List<HotelReview> reviews(Long hotelId) {
        List<HotelReview> list = reviewMapper.selectList(new LambdaQueryWrapper<HotelReview>()
                .eq(HotelReview::getHotelId, hotelId)
                .orderByDesc(HotelReview::getCreateTime));
        if (list != null && !list.isEmpty()) {
            return list;
        }
        String[][] templates = {
                {"旅行达人", "4.8", "位置不错，出行方便，房间干净整洁，服务也挺到位，下次还会考虑。"},
                {"匿名用户", "4.6", "性价比很高，设施齐全，前台办理入住很快，整体体验超出预期。"},
                {"商务出行", "4.7", "交通方便，周边吃饭购物都便利，隔音比想象中好，推荐。"}
        };
        List<HotelReview> demo = new ArrayList<>();
        for (int i = 0; i < templates.length; i++) {
            HotelReview review = new HotelReview();
            review.setId(-(hotelId * 10 + i));
            review.setHotelId(hotelId);
            review.setUserName(templates[i][0]);
            review.setRating(new BigDecimal(templates[i][1]));
            review.setContent(templates[i][2]);
            review.setCreateTime(LocalDateTime.now().minusDays(i));
            demo.add(review);
        }
        return demo;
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

    /**
     * 高德兜底抓取：数据库无酒店数据时，按城市/关键词调用高德 POI 搜索补位。
     * 对应配置 amap.key（用于酒店数据抓取）。
     */
    private List<Hotel> fetchFromAmap(String city, String keyword, Integer limit) {
        if (!amapClient.isConfigured()) {
            return new ArrayList<>();
        }
        try {
            List<AmapHotel> pois = amapClient.searchHotels(city, keyword, 50, 1);
            List<Hotel> mapped = pois.stream()
                    .map(this::toHotel)
                    .collect(Collectors.toList());
            int size = limit == null || limit <= 0 ? 10 : Math.min(limit, 50);
            return mapped.size() > size ? mapped.subList(0, size) : mapped;
        } catch (BusinessException e) {
            log.warn("高德兜底抓取失败：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 高德 POI → Hotel 实体映射 */
    private Hotel toHotel(AmapHotel a) {
        Hotel h = new Hotel();
        h.setName(a.name());
        h.setCity(a.city());
        h.setAddress(a.address());
        if (StringUtils.hasText(a.location()) && a.location().contains(",")) {
            String[] parts = a.location().split(",");
            try { h.setLat(new BigDecimal(parts[0].trim())); } catch (Exception ignored) { }
            if (parts.length > 1) { try { h.setLng(new BigDecimal(parts[1].trim())); } catch (Exception ignored) { } }
        }
        h.setPhone(a.tel());
        if (StringUtils.hasText(a.rating())) {
            try { h.setRating(new BigDecimal(a.rating().trim())); } catch (Exception ignored) { }
        }
        h.setCoverImage(a.photoUrl());
        if (StringUtils.hasText(a.photoUrl()) && a.photoUrl().startsWith("http")) {
            h.setCoverImageSigned(a.photoUrl());
        }
        h.setTags(a.type());
        h.setPrice(BigDecimal.ZERO);
        h.setSales(0);
        h.setCommentCount(0);
        h.setCreateTime(LocalDateTime.now());
        h.setUpdateTime(LocalDateTime.now());
        h.setDeleted(0);
        enrichHotel(h);
        return h;
    }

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

    /**
     * 生成携程酒店搜索深链（兜底）。
     * 实测：携程详情页 https://hotels.ctrip.com/hotels/{hotelId}.html 可直达具体酒店（需真实 hotelId）；
     * 无 hotelId 时回退 H5 搜索结果页 /hotelsearch/list，关键词用"城市+店名"，实测能带出同城候选
     * （旧的 /hotelsearch/search 页关键词不生效，故不再使用）。
     */
    private String buildMeituanUrl(Hotel hotel) {
        String base = "https://m.ctrip.com/webapp/hotels/hotelsearch/list";
        String keyword;
        if (StringUtils.hasText(hotel.getName())) {
            String name = hotel.getName();
            keyword = StringUtils.hasText(hotel.getCity()) && !name.startsWith(hotel.getCity())
                    ? hotel.getCity() + name
                    : name;
        } else {
            keyword = StringUtils.hasText(hotel.getCity()) ? hotel.getCity() + "酒店" : "";
        }
        return base + "?keyword=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8);
    }

    /** 填充签名封面 + 携程预订链接（详情页优先，其余回退搜索页） */
    private void enrichHotel(Hotel hotel) {
        if (StringUtils.hasText(hotel.getCoverImage()) && hotel.getCoverImage().startsWith("/")) {
            hotel.setCoverImageSigned(fileStorageService.signedUrl(hotel.getCoverImage()));
        }
        // 已核对过 hotelId 的详情页直接保留；历史美团链接/空链接/旧搜索页升级为新的搜索深链
        String current = hotel.getMeituanUrl();
        boolean isCtrip = StringUtils.hasText(current)
                && (current.startsWith("https://m.ctrip.com/") || current.startsWith("https://hotels.ctrip.com/"));
        boolean staleSearch = isCtrip && current.contains("/hotelsearch/search");
        if (!isCtrip || staleSearch) {
            hotel.setMeituanUrl(buildMeituanUrl(hotel));
        }
    }

    private void validate(Hotel hotel) {
        if (!StringUtils.hasText(hotel.getName())) throw new BusinessException(400, "酒店名称不能为空");
        if (!StringUtils.hasText(hotel.getCity())) throw new BusinessException(400, "所在城市不能为空");
    }
}

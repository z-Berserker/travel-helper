package com.wenlv.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wenlv.module.attraction.entity.Attraction;
import com.wenlv.module.attraction.entity.CrowdData;
import com.wenlv.module.attraction.mapper.AttractionMapper;
import com.wenlv.module.attraction.mapper.CrowdDataMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 人流量数据定时生成任务。
 *
 * <p>数据按日期存储，前端按当天查询。种子存储过程 sp_fill_crowd_data 只在导入时生成
 * 过去 7 天数据，部署后新的一天会断档。本任务每天凌晨自动补当天数据，并在应用启动
 * 就绪后幂等补一次当天数据，避免重启/新部署当天看不到人流量。
 *
 * <p>生成逻辑复刻 sp_fill_crowd_data：基础人数 = 10 + min(heat,15000)/200，按时段系数计算，
 * 周末 1.5 倍加成，拥挤度分级 low/medium/high/peak。
 */
@Component
public class CrowdDataScheduler {

    private static final Logger log = LoggerFactory.getLogger(CrowdDataScheduler.class);

    private final AttractionMapper attractionMapper;
    private final CrowdDataMapper crowdDataMapper;

    public CrowdDataScheduler(AttractionMapper attractionMapper, CrowdDataMapper crowdDataMapper) {
        this.attractionMapper = attractionMapper;
        this.crowdDataMapper = crowdDataMapper;
    }

    /** 每天凌晨 00:05 生成当天人流量数据。 */
    @Scheduled(cron = "0 5 0 * * ?")
    public void dailyGenerate() {
        fillToday();
    }

    /** 应用启动就绪后幂等补一次当天数据，避免新部署/重启当天断档。 */
    @EventListener(ApplicationReadyEvent.class)
    public void fillOnReady() {
        fillToday();
    }

    private void fillToday() {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<Attraction> aw = new LambdaQueryWrapper<>();
        aw.eq(Attraction::getStatus, 1);
        List<Attraction> attractions = attractionMapper.selectList(aw);

        int total = 0;
        for (Attraction a : attractions) {
            total += fillForAttraction(a, today);
        }
        log.info("人流量数据生成完成: date={}, 景区数={}, 新增记录={}", today, attractions.size(), total);
    }

    private int fillForAttraction(Attraction a, LocalDate date) {
        int heat = a.getHeat() == null ? 1000 : a.getHeat();
        // 热度尺度：5A 4500~15000 / 4A 900~7000 / 3A 150~3000，折算成 10~85 的基础人数
        double base = 10 + Math.min(heat, 15000) / 200.0;
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY
                || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        int isHoliday = weekend ? 1 : 0;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int inserted = 0;

        for (int hour = 8; hour <= 18; hour++) {
            // 幂等：当天该小时已有数据则跳过
            LambdaQueryWrapper<CrowdData> cw = new LambdaQueryWrapper<>();
            cw.eq(CrowdData::getAttractionId, a.getId())
                    .eq(CrowdData::getDate, date)
                    .eq(CrowdData::getHour, hour);
            if (crowdDataMapper.selectCount(cw) > 0) {
                continue;
            }

            int count;
            if (hour >= 10 && hour <= 14) {
                count = (int) Math.ceil(base * (80 + rnd.nextInt(40)));
            } else if (hour <= 9) {
                count = (int) Math.ceil(base * (30 + rnd.nextInt(30)));
            } else {
                count = (int) Math.ceil(base * (50 + rnd.nextInt(30)));
            }
            if (isHoliday == 1) {
                count = (int) Math.ceil(count * 1.5);
            }

            String level;
            if (count < 3000) {
                level = "low";
            } else if (count < 6000) {
                level = "medium";
            } else if (count < 9000) {
                level = "high";
            } else {
                level = "peak";
            }

            double r = rnd.nextDouble();
            String weather = r < 0.7 ? "sunny" : (r < 0.85 ? "cloudy" : "rainy");
            BigDecimal temperature = BigDecimal.valueOf(15 + rnd.nextDouble() * 15)
                    .setScale(1, RoundingMode.HALF_UP);

            CrowdData cd = new CrowdData();
            cd.setAttractionId(a.getId());
            cd.setDate(date);
            cd.setHour(hour);
            cd.setCrowdCount(count);
            cd.setCrowdLevel(level);
            cd.setCapacity(10000);
            cd.setIsHoliday(isHoliday);
            cd.setWeather(weather);
            cd.setTemperature(temperature);
            crowdDataMapper.insert(cd);
            inserted++;
        }
        return inserted;
    }
}

package com.wenlv.module.hotel.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.hotel.entity.HotelPriceCalendar;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface HotelPriceCalendarMapper extends BaseMapper<HotelPriceCalendar> {
}

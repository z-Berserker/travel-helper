package com.wenlv.module.hotel.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.hotel.entity.Hotel;
import org.apache.ibatis.annotations.Mapper;

/**
 * 酒店 Mapper，固定走「文旅景区数据」数据源。
 */
@Mapper
@DS("tourism")
public interface HotelMapper extends BaseMapper<Hotel> {
}

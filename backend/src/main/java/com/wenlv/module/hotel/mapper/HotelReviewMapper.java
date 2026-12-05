package com.wenlv.module.hotel.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.hotel.entity.HotelReview;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface HotelReviewMapper extends BaseMapper<HotelReview> {
}

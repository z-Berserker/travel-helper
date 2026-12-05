package com.wenlv.module.trip.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.trip.entity.TripItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface TripItemMapper extends BaseMapper<TripItem> {}

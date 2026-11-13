package com.wenlv.module.attraction.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.attraction.entity.Attraction;
import org.apache.ibatis.annotations.Mapper;

/**
 * 景区 Mapper，固定走「文旅景区数据」数据源。
 */
@Mapper
@DS("tourism")
public interface AttractionMapper extends BaseMapper<Attraction> {
}
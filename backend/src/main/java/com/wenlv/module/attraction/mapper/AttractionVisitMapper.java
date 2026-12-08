package com.wenlv.module.attraction.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.attraction.entity.AttractionVisit;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface AttractionVisitMapper extends BaseMapper<AttractionVisit> {
}

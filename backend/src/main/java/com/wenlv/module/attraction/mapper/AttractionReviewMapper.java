package com.wenlv.module.attraction.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.attraction.entity.AttractionReview;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface AttractionReviewMapper extends BaseMapper<AttractionReview> {
}

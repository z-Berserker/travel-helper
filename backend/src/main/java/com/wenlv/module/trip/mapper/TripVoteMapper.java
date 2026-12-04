package com.wenlv.module.trip.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.trip.entity.TripVote;
import org.apache.ibatis.annotations.Mapper;

@Mapper
@DS("tourism")
public interface TripVoteMapper extends BaseMapper<TripVote> {}

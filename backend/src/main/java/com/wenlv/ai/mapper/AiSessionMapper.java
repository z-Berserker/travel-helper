package com.wenlv.ai.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.ai.entity.AiSession;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 会话 Mapper，走「文旅景区数据」数据源。
 */
@Mapper
@DS("tourism")
public interface AiSessionMapper extends BaseMapper<AiSession> {
}
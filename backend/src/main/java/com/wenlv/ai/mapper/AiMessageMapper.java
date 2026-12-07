package com.wenlv.ai.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.ai.entity.AiMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 消息 Mapper，走「文旅景区数据」数据源。
 */
@Mapper
@DS("tourism")
public interface AiMessageMapper extends BaseMapper<AiMessage> {
}
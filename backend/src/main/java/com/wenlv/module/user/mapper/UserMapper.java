package com.wenlv.module.user.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wenlv.module.user.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户 Mapper，固定走「文旅用户信息」数据源。
 */
@Mapper
@DS("user")
public interface UserMapper extends BaseMapper<User> {
}
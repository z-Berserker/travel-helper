package com.wenlv.module.hotel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 酒店评论实体。
 */
@TableName("hotel_review")
public class HotelReview {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long hotelId;
    private String userName;
    private BigDecimal rating;
    private String content;
    private LocalDateTime createTime;

    /** 是否为无真实评论时的示例兜底数据（前端据此显示"示例"角标） */
    @TableField(exist = false)
    private Boolean demo;

    public Boolean getDemo() { return demo; }
    public void setDemo(Boolean demo) { this.demo = demo; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getHotelId() { return hotelId; }
    public void setHotelId(Long hotelId) { this.hotelId = hotelId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}

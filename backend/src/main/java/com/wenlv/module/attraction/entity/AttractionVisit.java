package com.wenlv.module.attraction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 景区打卡实体：同一用户对同一景区仅一条记录（唯一索引 user_id + attraction_id）。
 * 打卡为轻量操作，采用物理删除（取消打卡），不做逻辑删除。
 */
@TableName("attraction_visit")
public class AttractionVisit {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long attractionId;
    private LocalDate visitDate;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getAttractionId() { return attractionId; }
    public void setAttractionId(Long attractionId) { this.attractionId = attractionId; }
    public LocalDate getVisitDate() { return visitDate; }
    public void setVisitDate(LocalDate visitDate) { this.visitDate = visitDate; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}

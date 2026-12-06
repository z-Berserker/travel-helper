package com.wenlv.module.trip.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 行程提醒：用户为自己设置的提醒计划。
 * 类型：TRIP_START 出发前提醒 / ITINERARY 每日行程按时间点提醒 / CUSTOM 自定义提醒。
 */
@TableName("trip_reminder")
public class TripReminder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tripId;
    private Long userId;
    private String userName;
    private String type;
    private String title;
    private String content;
    private LocalDateTime remindTime;
    private Integer advanceMinutes;
    private Integer tripDay;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** 关联行程标题（非数据库字段，列表展示用） */
    @TableField(exist = false)
    private String tripTitle;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public LocalDateTime getRemindTime() { return remindTime; }
    public void setRemindTime(LocalDateTime remindTime) { this.remindTime = remindTime; }
    public Integer getAdvanceMinutes() { return advanceMinutes; }
    public void setAdvanceMinutes(Integer advanceMinutes) { this.advanceMinutes = advanceMinutes; }
    public Integer getTripDay() { return tripDay; }
    public void setTripDay(Integer tripDay) { this.tripDay = tripDay; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getTripTitle() { return tripTitle; }
    public void setTripTitle(String tripTitle) { this.tripTitle = tripTitle; }
}
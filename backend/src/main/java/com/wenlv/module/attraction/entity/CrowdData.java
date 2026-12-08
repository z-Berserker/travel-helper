package com.wenlv.module.attraction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("crowd_data")
public class CrowdData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long attractionId;
    private LocalDate date;
    private Integer hour;
    private Integer crowdCount;
    private String crowdLevel;
    private Integer capacity;
    private Integer isHoliday;
    private String weather;
    private BigDecimal temperature;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAttractionId() { return attractionId; }
    public void setAttractionId(Long attractionId) { this.attractionId = attractionId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Integer getHour() { return hour; }
    public void setHour(Integer hour) { this.hour = hour; }
    public Integer getCrowdCount() { return crowdCount; }
    public void setCrowdCount(Integer crowdCount) { this.crowdCount = crowdCount; }
    public String getCrowdLevel() { return crowdLevel; }
    public void setCrowdLevel(String crowdLevel) { this.crowdLevel = crowdLevel; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Integer getIsHoliday() { return isHoliday; }
    public void setIsHoliday(Integer isHoliday) { this.isHoliday = isHoliday; }
    public String getWeather() { return weather; }
    public void setWeather(String weather) { this.weather = weather; }
    public BigDecimal getTemperature() { return temperature; }
    public void setTemperature(BigDecimal temperature) { this.temperature = temperature; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}

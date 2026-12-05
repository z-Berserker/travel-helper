package com.wenlv.module.attraction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("crowd_forecast")
public class CrowdForecast {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long attractionId;
    private LocalDate date;
    private Integer bestHourStart;
    private Integer bestHourEnd;
    private String expectedLevel;
    private String recommendation;
    private BigDecimal confidence;
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAttractionId() { return attractionId; }
    public void setAttractionId(Long attractionId) { this.attractionId = attractionId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Integer getBestHourStart() { return bestHourStart; }
    public void setBestHourStart(Integer bestHourStart) { this.bestHourStart = bestHourStart; }
    public Integer getBestHourEnd() { return bestHourEnd; }
    public void setBestHourEnd(Integer bestHourEnd) { this.bestHourEnd = bestHourEnd; }
    public String getExpectedLevel() { return expectedLevel; }
    public void setExpectedLevel(String expectedLevel) { this.expectedLevel = expectedLevel; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}

package com.wenlv.module.hotel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 酒店实体，存放在「文旅景区数据」库。
 * 对应 hotel 表，扩展了评分、销量、原价、美团链接、标签等字段。
 */
@TableName("hotel")
public class Hotel {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String city;
    private String address;
    private Integer star;
    private BigDecimal price;
    private String coverImage;
    private String description;
    private String phone;
    /** 用户评分（0-5） */
    private BigDecimal rating;
    /** 月销量 */
    private Integer sales;
    /** 原价（用于展示折扣） */
    private BigDecimal originalPrice;
    /** 美团酒店预订链接 */
    private String meituanUrl;
    /** 标签，逗号分隔，如 "免费停车,含早餐,近地铁" */
    private String tags;
    /** 距目标景区距离（km），用于推荐排序 */
    private BigDecimal distance;
    /** 设施，逗号分隔 */
    private String facilities;
    /** 纬度 */
    private BigDecimal lat;
    /** 经度 */
    private BigDecimal lng;
    /** 评论数 */
    private Integer commentCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    @TableLogic
    private Integer deleted;

    /** 性价比分（计算字段，不入库） */
    @TableField(exist = false)
    private BigDecimal score;
    /** 封面图签名 URL（计算字段） */
    @TableField(exist = false)
    private String coverImageSigned;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Integer getStar() { return star; }
    public void setStar(Integer star) { this.star = star; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }
    public Integer getSales() { return sales; }
    public void setSales(Integer sales) { this.sales = sales; }
    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }
    public String getMeituanUrl() { return meituanUrl; }
    public void setMeituanUrl(String meituanUrl) { this.meituanUrl = meituanUrl; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public BigDecimal getDistance() { return distance; }
    public void setDistance(BigDecimal distance) { this.distance = distance; }
    public String getFacilities() { return facilities; }
    public void setFacilities(String facilities) { this.facilities = facilities; }
    public BigDecimal getLat() { return lat; }
    public void setLat(BigDecimal lat) { this.lat = lat; }
    public BigDecimal getLng() { return lng; }
    public void setLng(BigDecimal lng) { this.lng = lng; }
    public Integer getCommentCount() { return commentCount; }
    public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getCoverImageSigned() { return coverImageSigned; }
    public void setCoverImageSigned(String coverImageSigned) { this.coverImageSigned = coverImageSigned; }
}

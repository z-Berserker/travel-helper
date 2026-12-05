package com.wenlv.module.hotel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 酒店价格日历实体（不同日期不同价，周末/节假日上浮）。
 */
@TableName("hotel_price_calendar")
public class HotelPriceCalendar {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long hotelId;
    private LocalDate priceDate;
    private BigDecimal price;
    private Integer stock;
    private Integer isWeekend;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getHotelId() { return hotelId; }
    public void setHotelId(Long hotelId) { this.hotelId = hotelId; }
    public LocalDate getPriceDate() { return priceDate; }
    public void setPriceDate(LocalDate priceDate) { this.priceDate = priceDate; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public Integer getIsWeekend() { return isWeekend; }
    public void setIsWeekend(Integer isWeekend) { this.isWeekend = isWeekend; }
}

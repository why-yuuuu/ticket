package com.curtain.ticket.catalog;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("cinema")
public class Cinema {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String cityCode;
    private String name;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String phone;
    private String status;

    public Long id() { return id; }
    public String cityCode() { return cityCode; }
    public String name() { return name; }
    public String address() { return address; }
    public BigDecimal longitude() { return longitude; }
    public BigDecimal latitude() { return latitude; }
    public String phone() { return phone; }
    public String status() { return status; }
}


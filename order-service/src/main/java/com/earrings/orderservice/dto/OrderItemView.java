package com.earrings.orderservice.dto;

import com.earrings.orderservice.entity.OrderItemEntity;

import java.math.BigDecimal;

/** One product inside an order, as it was at the moment of purchase. */
public class OrderItemView {

    private Long oiid;
    private Long pid;
    private String pname;
    private BigDecimal pprice;
    private int quantity;
    private BigDecimal lineTotal;

    public OrderItemView(Long oiid, Long pid, String pname, BigDecimal pprice,
                         int quantity, BigDecimal lineTotal) {
        this.oiid = oiid;
        this.pid = pid;
        this.pname = pname;
        this.pprice = pprice;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
    }

    public static OrderItemView from(OrderItemEntity item) {
        return new OrderItemView(
                item.getOiid(),
                item.getPid(),
                item.getPname(),
                item.getPprice(),
                item.getQuantity(),
                item.getLineTotal()
        );
    }

    public Long getOiid() {
        return oiid;
    }

    public Long getPid() {
        return pid;
    }

    public String getPname() {
        return pname;
    }

    public BigDecimal getPprice() {
        return pprice;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }
}

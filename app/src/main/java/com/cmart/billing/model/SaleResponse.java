package com.cmart.billing.model;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
public class SaleResponse {
  private Long billNumber; private String billDate; private BigDecimal totalAmount;
  private List<Line> items;
  public Long getBillNumber(){return billNumber;} public String getBillDate(){return billDate;}
  public BigDecimal getTotalAmount(){return totalAmount;} public List<Line> getItems(){return items;}
  public static class Line {
    private Long productId; private String productName; private BigDecimal mrp,salePrice,lineTotal;
    private Integer quantity;
    public Long getProductId(){return productId;} public String getProductName(){return productName;}
    public BigDecimal getMrp(){return mrp;} public BigDecimal getSalePrice(){return salePrice;}
    public BigDecimal getLineTotal(){return lineTotal;} public Integer getQuantity(){return quantity;}
  }
}

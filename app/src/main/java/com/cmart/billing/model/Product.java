package com.cmart.billing.model;
import java.math.BigDecimal;
public class Product {
  private Long productId; private String productName;
  private BigDecimal mrp; private BigDecimal salePrice;
  public Long getProductId(){return productId;} public String getProductName(){return productName;}
  public BigDecimal getMrp(){return mrp;} public BigDecimal getSalePrice(){return salePrice;}
}

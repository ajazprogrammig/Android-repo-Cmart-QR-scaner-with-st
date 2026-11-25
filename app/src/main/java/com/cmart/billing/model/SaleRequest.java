package com.cmart.billing.model;
import java.util.List;
public class SaleRequest {
  private List<Item> items;
  public SaleRequest(List<Item> items){this.items=items;}
  public List<Item> getItems(){return items;}
  public static class Item {
    private Long productId; private Integer quantity;
    public Item(Long id,int qty){productId=id;quantity=qty;}
    public Long getProductId(){return productId;} public Integer getQuantity(){return quantity;}
  }
}

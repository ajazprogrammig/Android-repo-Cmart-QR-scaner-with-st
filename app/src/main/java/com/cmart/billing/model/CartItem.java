package com.cmart.billing.model;
public class CartItem {
  private Product product; private int quantity;
  public CartItem(Product p){product=p;quantity=1;}
  public Product getProduct(){return product;} public int getQuantity(){return quantity;}
  public void setQuantity(int q){quantity=q;}
}

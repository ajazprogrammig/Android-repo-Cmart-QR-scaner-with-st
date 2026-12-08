package com.cmart.billing.model;

import com.google.gson.annotations.SerializedName;
import java.math.BigDecimal;

public class ScanRelay {

    @SerializedName(value = "qrCode", alternate = {"qr_code"})
    private String qrCode;

    @SerializedName(value = "productId", alternate = {"product_id"})
    private String productId;

    @SerializedName(value = "productName", alternate = {"product_name"})
    private String productName;

    @SerializedName("mrp")
    private BigDecimal mrp;

    @SerializedName(value = "salePrice", alternate = {"sale_price", "saleAmount", "sale_amount"})
    private BigDecimal salePrice;

    @SerializedName(value = "scannedAt", alternate = {"scanned_at"})
    private Long scannedAt;

    public ScanRelay() {
    }

    public ScanRelay(String qrCode, String productName, BigDecimal mrp, BigDecimal salePrice) {
        this.qrCode = qrCode;
        this.productId = qrCode;
        this.productName = productName;
        this.mrp = mrp;
        this.salePrice = salePrice;
        this.scannedAt = System.currentTimeMillis();
    }

    public String getQrCode() {
        return qrCode;
    }

    public void setQrCode(String qrCode) {
        this.qrCode = qrCode;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public BigDecimal getMrp() {
        return mrp;
    }

    public void setMrp(BigDecimal mrp) {
        this.mrp = mrp;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(BigDecimal salePrice) {
        this.salePrice = salePrice;
    }

    public Long getScannedAt() {
        return scannedAt;
    }

    public void setScannedAt(Long scannedAt) {
        this.scannedAt = scannedAt;
    }
}
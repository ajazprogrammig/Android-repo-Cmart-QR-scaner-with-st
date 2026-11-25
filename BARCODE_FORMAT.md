# QR code format

Encode this JSON string in each product QR code:

```json
{
  "product_id": 1001,
  "product_name": "Basmati Rice 1 KG",
  "mrp": 100.00,
  "sale_price": 90.00
}
```

The Android app reads all four fields to validate the expected QR payload, then requests the product master by `product_id`. The server's product master is authoritative for price and name at sale time. If the QR contains only the details and no product ID, this implementation cannot safely identify the master product; include `product_id`.

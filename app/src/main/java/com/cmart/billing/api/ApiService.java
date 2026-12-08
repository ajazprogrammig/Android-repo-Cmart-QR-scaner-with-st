package com.cmart.billing.api;

import com.cmart.billing.model.Product;
import com.cmart.billing.model.SaleRequest;
import com.cmart.billing.model.SaleResponse;
import com.cmart.billing.model.ScanRelay;
import java.util.Map;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

public interface ApiService {

  @GET("api/inventory-products/scan/{qrCode}")
  Call<Product> getByQrCode(@Path("qrCode") String qrCode);


  @POST("api/sales/create")
  Call<SaleResponse> createSale(@Body SaleRequest request);

  @POST("api/add-qrcode")
  Call<ScanRelay> pushScannedToWeb(@Body ScanRelay request);
}
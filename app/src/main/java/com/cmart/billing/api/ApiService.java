package com.cmart.billing.api;
import com.cmart.billing.model.*;
import retrofit2.Call;
import retrofit2.http.*;
public interface ApiService {
  @GET("api/products/{id}") Call<Product> getProduct(@Path("id") long id);
  @POST("api/sales/create") Call<SaleResponse> createSale(@Body SaleRequest request);
}

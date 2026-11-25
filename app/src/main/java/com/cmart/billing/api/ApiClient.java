package com.cmart.billing.api;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
public class ApiClient {
  // Change this to your computer's Wi-Fi IPv4 address. Keep trailing slash.
  public static final String BASE_URL = "http://192.168.31.155:8085/";
  private static ApiService service;
  public static ApiService service(){
    if(service==null) service=new Retrofit.Builder().baseUrl(BASE_URL)
      .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);
    return service;
  }
}

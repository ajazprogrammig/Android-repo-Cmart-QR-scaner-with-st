package com.cmart.billing.api;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import com.cmart.billing.LoginActivity;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;


public final class ApiClient {

  private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
  private static volatile ApiService serviceInstance;
  private static volatile String cachedBaseUrl = "";

  private ApiClient() {}

  public static ApiService service(Context ctx) {
    Context appCtx = ctx.getApplicationContext();
    ServerConfig.init(appCtx);
    String baseUrl = ServerConfig.getBaseUrlWithoutSlash(appCtx); // ends with '/'

    if (serviceInstance == null || !baseUrl.equals(cachedBaseUrl)) {
      synchronized (ApiClient.class) {
        if (serviceInstance == null || !baseUrl.equals(cachedBaseUrl)) {
          OkHttpClient client = new OkHttpClient.Builder()
                  .connectTimeout(15, TimeUnit.SECONDS)
                  .readTimeout(20, TimeUnit.SECONDS)
                  .writeTimeout(20, TimeUnit.SECONDS)
                  .addInterceptor(chain -> {
                    Request original = chain.request();
                    String token = ApiCallHandler.getSessionToken(appCtx);
                    Request.Builder reqBuilder = original.newBuilder()
                            .header("X-Login-Session", ApiCallHandler.getLoginSessionJson(appCtx));
                    if (token != null && !token.trim().isEmpty()) {
                      reqBuilder.header("Authorization", "Bearer " + token.trim())
                              .header("X-Session-Token", token.trim());
                    }
                    Response resp = chain.proceed(reqBuilder.build());
                    if (resp.code() == 401) {
                      ApiCallHandler.clearSession(appCtx);
                      MAIN_HANDLER.post(() -> {
                        Intent intent = new Intent(appCtx, LoginActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        appCtx.startActivity(intent);
                      });
                    }
                    return resp;
                  })
                  .build();

          Retrofit retrofit = new Retrofit.Builder()
                  .baseUrl(baseUrl)
                  .client(client)
                  .addConverterFactory(GsonConverterFactory.create())
                  .build();

          serviceInstance = retrofit.create(ApiService.class);
          cachedBaseUrl = baseUrl;
        }
      }
    }
    return serviceInstance;
  }
}
//package com.cmart.billing.api;
//import retrofit2.Retrofit;
//import retrofit2.converter.gson.GsonConverterFactory;
//public class ApiClient {
//  // Change this to your computer's Wi-Fi IPv4 address. Keep trailing slash.
//  public static final String BASE_URL = "http://192.168.31.155:8085/";
//  private static ApiService service;
//  public static ApiService service(){
//    if(service==null) service=new Retrofit.Builder().baseUrl(BASE_URL)
//      .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService.class);
//    return service;
//  }
//}

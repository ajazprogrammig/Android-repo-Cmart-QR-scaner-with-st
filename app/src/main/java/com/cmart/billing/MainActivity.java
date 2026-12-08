package com.cmart.billing;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.cmart.billing.api.ApiCallHandler;
import com.cmart.billing.api.ApiClient;
import com.cmart.billing.model.CartItem;
import com.cmart.billing.model.Product;
import com.cmart.billing.model.ScanRelay;
import com.cmart.billing.model.SaleRequest;
import com.cmart.billing.model.SaleResponse;
import com.cmart.billing.ui.CartAdapter;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {
  private static final int REQ_CAMERA_PERMISSION = 1001;

  private final List<CartItem> cart = new ArrayList<>();
  private CartAdapter adapter;
  private TextView totalText;
  private RadioGroup saleByGroup;
  private ActivityResultLauncher<ScanOptions> scanner;
  private boolean loggingOutToLoginScreen = false;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    setContentView(R.layout.activity_main);
    totalText = findViewById(R.id.totalText);
    saleByGroup = findViewById(R.id.saleByGroup);

    Button btnLogout = findViewById(R.id.btnLogout);
    if (btnLogout != null) {
      btnLogout.setOnClickListener(v -> performLogout(btnLogout));
    }

    RecyclerView recycler = findViewById(R.id.productRecycler);
    adapter = new CartAdapter(cart, this::updateTotal);
    recycler.setLayoutManager(new LinearLayoutManager(this));
    recycler.setAdapter(adapter);

    scanner = registerForActivityResult(new ScanContract(), result -> {
      if (result.getContents() != null) {
        handleScannedPayload(result.getContents());
      }
    });

    findViewById(R.id.scanButton).setOnClickListener(v -> launchScannerWithPermission());
    findViewById(R.id.printButton).setOnClickListener(v -> saveThenPrint());
    findViewById(R.id.clearButton).setOnClickListener(v -> {
      cart.clear();
      adapter.notifyDataSetChanged();
      updateTotal();
    });

    updateTotal();
  }

  private void launchScannerWithPermission() {
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
      ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERMISSION);
      return;
    }
    ScanOptions options = new ScanOptions();
    options.setPrompt("Scan product QR code");
    options.setBeepEnabled(true);
    options.setOrientationLocked(false);
    scanner.launch(options);
  }

  @Override
  public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    if (requestCode == REQ_CAMERA_PERMISSION) {
      if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
        launchScannerWithPermission();
      } else {
        Toast.makeText(this, "Camera permission is required to scan QR codes", Toast.LENGTH_LONG).show();
      }
    }
  }

  private void performLogout(Button btnLogout) {
    if (btnLogout != null) btnLogout.setEnabled(false);
    loggingOutToLoginScreen = true;

    ApiCallHandler.logout(this, new ApiCallHandler.JsonCallback() {
      @Override
      public void onSuccess(JsonObject json) {
        goToLoginScreen();
      }

      @Override
      public void onError(int statusCode, String message) {
        Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
        goToLoginScreen();
      }
    });
  }

  private void goToLoginScreen() {
    Intent intent = new Intent(MainActivity.this, LoginActivity.class);
    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    startActivity(intent);
    finish();
  }

  @Override
  protected void onDestroy() {
    if (!loggingOutToLoginScreen && isFinishing()) {
      ApiCallHandler.sendLogoutOnClose(getApplicationContext());
    }
    super.onDestroy();
  }

  // Supports both JSON QR and plain QR/product ID (e.g. 20261207181603863002)
  private void handleScannedPayload(String raw) {
    if (raw == null || raw.trim().isEmpty()) {
      Toast.makeText(this, "Empty QR code", Toast.LENGTH_SHORT).show();
      return;
    }
    String trimmed = raw.trim();

    if (!trimmed.startsWith("{")) {
      int selectedModeId = saleByGroup != null ? saleByGroup.getCheckedRadioButtonId() : R.id.radioSaleWeb;
      if (selectedModeId == R.id.radioSaleMobile) {
        fetchMasterProduct(trimmed);
      } else {
        sendScannedToWeb(trimmed, trimmed, BigDecimal.ZERO, BigDecimal.ZERO);
      }
      return;
    }

    try {
      JsonObject json = JsonParser.parseString(trimmed).getAsJsonObject();
      if (!hasNonNull(json, "product_id")
              || !hasNonNull(json, "product_name")
              || !hasNonNull(json, "mrp")
              || !hasNonNull(json, "sale_price")) {
        throw new IllegalArgumentException("Missing required fields");
      }

      String qrCode = json.get("product_id").getAsString().trim();
      String name = json.get("product_name").getAsString().trim();
      BigDecimal mrp = json.get("mrp").getAsBigDecimal();
      BigDecimal sale = json.get("sale_price").getAsBigDecimal();

      if (qrCode.isEmpty() || name.isEmpty() || mrp == null || sale == null) {
        throw new IllegalArgumentException("Invalid QR fields");
      }

      int selectedModeId = saleByGroup != null ? saleByGroup.getCheckedRadioButtonId() : R.id.radioSaleWeb;
      if (selectedModeId == R.id.radioSaleWeb) {
        sendScannedToWeb(qrCode, name, mrp, sale);
      } else if (selectedModeId == R.id.radioSaleMobile) {
        fetchMasterProduct(qrCode);
      } else {
        Toast.makeText(this, "Desktop mode coming soon. Please select Web or Mobile.", Toast.LENGTH_SHORT).show();
      }
    } catch (Exception ex) {
      Toast.makeText(this, "QR JSON invalid. Required: product_id, product_name, mrp, sale_price", Toast.LENGTH_LONG).show();
    }
  }

  private boolean hasNonNull(JsonObject json, String key) {
    return json.has(key) && !json.get(key).isJsonNull();
  }

  private void sendScannedToWeb(String qrCode, String name, BigDecimal mrp, BigDecimal sale) {
    ScanRelay payload = new ScanRelay(qrCode, name, mrp, sale);

    ApiClient.service(this).pushScannedToWeb(payload).enqueue(new Callback<ScanRelay>() {
      @Override
      public void onResponse(Call<ScanRelay> call, Response<ScanRelay> response) {
        if (response.isSuccessful()) {
          Toast.makeText(MainActivity.this, "Sent to Web: " + name + " (" + qrCode + ")", Toast.LENGTH_SHORT).show();
        } else if (response.code() == 409) {
          String serverMsg = extractErrorMessage(response, "Ye already saved QR code hai");
          Toast.makeText(MainActivity.this, serverMsg, Toast.LENGTH_LONG).show();
        } else {
          String serverMsg = extractErrorMessage(response, "Web relay failed (" + response.code() + ")");
          Toast.makeText(MainActivity.this, serverMsg, Toast.LENGTH_LONG).show();
        }
      }

      @Override
      public void onFailure(Call<ScanRelay> call, Throwable t) {
        Toast.makeText(MainActivity.this, "API error: " + t.getMessage(), Toast.LENGTH_LONG).show();
      }
    });
  }

  private String extractErrorMessage(Response<?> response, String fallback) {
    try {
      if (response != null && response.errorBody() != null) {
        String raw = response.errorBody().string().trim();
        if (!raw.isEmpty()) {
          if (raw.startsWith("{")) {
            JsonObject errJson = JsonParser.parseString(raw).getAsJsonObject();
            if (errJson.has("message") && !errJson.get("message").isJsonNull()) {
              String msg = errJson.get("message").getAsString().trim();
              if (!msg.isEmpty()) {
                return msg;
              }
            }
          }
          return raw;
        }
      }
    } catch (Exception ignored) {
    }
    return fallback;
  }

  private void fetchMasterProduct(String id) {
    ApiClient.service(this).getByQrCode(id).enqueue(new Callback<Product>() {
      @Override
      public void onResponse(Call<Product> c, Response<Product> r) {
        if (r.isSuccessful() && r.body() != null) {
          Product item = r.body();
          if (item.getProductId() == null || item.getProductId().trim().isEmpty()) {
            item.setProductId(id);
          }
          String key = item.getProductId();
          int existing = -1;
          for (int i = 0; i < cart.size(); i++) {
            Product existingProd = cart.get(i).getProduct();
            if (existingProd != null && Objects.equals(key, existingProd.getProductId())) {
              existing = i;
              break;
            }
          }
          if (existing >= 0) {
            cart.get(existing).setQuantity(cart.get(existing).getQuantity() + 1);
          } else {
            cart.add(new CartItem(item));
          }
          adapter.notifyDataSetChanged();
          updateTotal();
        } else {
          Toast.makeText(MainActivity.this, "QR Code not found: " + id, Toast.LENGTH_LONG).show();
        }
      }

      @Override
      public void onFailure(Call<Product> c, Throwable t) {
        Toast.makeText(MainActivity.this, "API error: " + t.getMessage(), Toast.LENGTH_LONG).show();
      }
    });
  }

  private void updateTotal() {
    BigDecimal total = BigDecimal.ZERO;
    for (CartItem i : cart) {
      total = total.add(i.getProduct().getSalePrice().multiply(BigDecimal.valueOf(i.getQuantity())));
    }
    totalText.setText("Total: ₹" + total.setScale(2, RoundingMode.HALF_UP));
  }

  private void saveThenPrint() {
    if (cart.isEmpty()) {
      Toast.makeText(this, "Scan at least one product", Toast.LENGTH_SHORT).show();
      return;
    }
    List<SaleRequest.Item> items = new ArrayList<>();
    for (CartItem i : cart) {
      items.add(new SaleRequest.Item(i.getProduct().getProductId(), i.getQuantity()));
    }
    findViewById(R.id.printButton).setEnabled(false);
    ApiClient.service(this).createSale(new SaleRequest(items)).enqueue(new Callback<SaleResponse>() {
      @Override
      public void onResponse(Call<SaleResponse> c, Response<SaleResponse> r) {
        findViewById(R.id.printButton).setEnabled(true);
        if (r.isSuccessful() && r.body() != null) {
          Toast.makeText(MainActivity.this, "Bill " + r.body().getBillNumber() + " saved", Toast.LENGTH_SHORT).show();
          startPrint(r.body());
          cart.clear();
          adapter.notifyDataSetChanged();
          updateTotal();
        } else {
          Toast.makeText(MainActivity.this, "Save failed. Not printed.", Toast.LENGTH_LONG).show();
        }
      }

      @Override
      public void onFailure(Call<SaleResponse> c, Throwable t) {
        findViewById(R.id.printButton).setEnabled(true);
        Toast.makeText(MainActivity.this, "Server unavailable. Not printed.", Toast.LENGTH_LONG).show();
      }
    });
  }

  private void startPrint(SaleResponse sale) {
    PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
    String jobName = "C-Mart-Bill-" + sale.getBillNumber();
    pm.print(jobName, new BillPrintAdapter(this, sale), new PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build());
  }

  private static class BillPrintAdapter extends PrintDocumentAdapter {
    private final Context context;
    private final SaleResponse sale;

    BillPrintAdapter(Context c, SaleResponse s) {
      context = c;
      sale = s;
    }

    @Override
    public void onLayout(PrintAttributes oldA, PrintAttributes newA, CancellationSignal signal, LayoutResultCallback cb, Bundle extras) {
      if (signal.isCanceled()) {
        cb.onLayoutCancelled();
        return;
      }
      cb.onLayoutFinished(new PrintDocumentInfo.Builder("Bill-" + sale.getBillNumber() + ".pdf")
              .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true);
    }

    @Override
    public void onWrite(PageRange[] pages, ParcelFileDescriptor dest, CancellationSignal signal, WriteResultCallback cb) {
      PdfDocument pdf = new PdfDocument();
      PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
      PdfDocument.Page page = pdf.startPage(info);
      Canvas canvas = page.getCanvas();
      Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      paint.setColor(Color.BLACK);
      paint.setTextSize(18);
      int y = 45;
      canvas.drawText("C MART", 40, y, paint);
      paint.setTextSize(12);
      y += 28;
      canvas.drawText("Bill No: " + sale.getBillNumber(), 40, y, paint);
      y += 20;
      canvas.drawText("Date: " + sale.getBillDate(), 40, y, paint);
      y += 28;
      canvas.drawText("Product", 40, y, paint);
      canvas.drawText("Qty", 330, y, paint);
      canvas.drawText("Rate", 390, y, paint);
      canvas.drawText("Amount", 470, y, paint);
      y += 18;
      canvas.drawLine(40, y, 550, y, paint);
      y += 22;
      for (SaleResponse.Line line : sale.getItems()) {
        if (y > 770) break;
        canvas.drawText(line.getProductName(), 40, y, paint);
        canvas.drawText(String.valueOf(line.getQuantity()), 330, y, paint);
        canvas.drawText(line.getSalePrice().toPlainString(), 390, y, paint);
        canvas.drawText(line.getLineTotal().toPlainString(), 470, y, paint);
        y += 22;
      }
      y += 15;
      paint.setTextSize(16);
      canvas.drawText("TOTAL: Rs. " + sale.getTotalAmount(), 380, y, paint);
      pdf.finishPage(page);
      try (FileOutputStream out = new FileOutputStream(dest.getFileDescriptor())) {
        pdf.writeTo(out);
        cb.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
      } catch (Exception e) {
        cb.onWriteFailed(e.getMessage());
      } finally {
        pdf.close();
      }
    }
  }
}
package com.cmart.billing;

import android.os.Bundle;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.cmart.billing.api.ApiClient;
import com.cmart.billing.model.*;
import com.cmart.billing.ui.CartAdapter;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import androidx.activity.result.ActivityResultLauncher;
import retrofit2.*;
import java.math.BigDecimal;
import java.util.*;
import android.print.*;
import android.content.Context;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;

public class MainActivity extends AppCompatActivity {
  private final List<CartItem> cart = new ArrayList<>();
  private CartAdapter adapter;
  private TextView totalText;
  private ActivityResultLauncher<ScanOptions> scanner;

  @Override protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState); setContentView(R.layout.activity_main);
    totalText=findViewById(R.id.totalText);
    RecyclerView recycler=findViewById(R.id.productRecycler);
    adapter=new CartAdapter(cart,this::updateTotal);
    recycler.setLayoutManager(new LinearLayoutManager(this)); recycler.setAdapter(adapter);

    scanner=registerForActivityResult(new ScanContract(), result -> {
      if(result.getContents()!=null) handleScannedPayload(result.getContents());
    });
    findViewById(R.id.scanButton).setOnClickListener(v->{
      ScanOptions options=new ScanOptions();
      options.setPrompt("Scan product QR code"); options.setBeepEnabled(true);
      options.setOrientationLocked(false); scanner.launch(options);
    });
    findViewById(R.id.printButton).setOnClickListener(v->saveThenPrint());
    findViewById(R.id.clearButton).setOnClickListener(v->{
      cart.clear(); adapter.notifyDataSetChanged(); updateTotal();
    });
    updateTotal();
  }

  // QR must contain JSON: {"product_id":1001,"product_name":"Rice","mrp":100,"sale_price":90}
  private void handleScannedPayload(String raw) {
    try {
      JsonObject json=JsonParser.parseString(raw).getAsJsonObject();
      long id=json.get("product_id").getAsLong();
      String name=json.get("product_name").getAsString();
      BigDecimal mrp=json.get("mrp").getAsBigDecimal();
      BigDecimal sale=json.get("sale_price").getAsBigDecimal();
      Product p=new Product();
      // Product is populated by Gson in API. For QR payload, use a temporary object via JSON.
      p= new com.google.gson.Gson().fromJson(json, Product.class);
      // Validate QR data against master API: server will use master price when saving.
      fetchMasterProduct(id);
    } catch(Exception ex) {
      Toast.makeText(this,"QR JSON invalid. Required: product_id, product_name, mrp, sale_price",Toast.LENGTH_LONG).show();
    }
  }

  private void fetchMasterProduct(long id) {
    ApiClient.service().getProduct(id).enqueue(new Callback<Product>() {
      @Override public void onResponse(Call<Product> c,Response<Product> r) {
        if(r.isSuccessful() && r.body()!=null) {
          int existing=-1;
          for(int i=0;i<cart.size();i++) if(cart.get(i).getProduct().getProductId().equals(id)){existing=i;break;}
          if(existing>=0) cart.get(existing).setQuantity(cart.get(existing).getQuantity()+1);
          else cart.add(new CartItem(r.body()));
          adapter.notifyDataSetChanged(); updateTotal();
        } else Toast.makeText(MainActivity.this,"Product ID not found in product master",Toast.LENGTH_LONG).show();
      }
      @Override public void onFailure(Call<Product> c,Throwable t) {
        Toast.makeText(MainActivity.this,"API error: "+t.getMessage(),Toast.LENGTH_LONG).show();
      }
    });
  }

  private void updateTotal() {
    BigDecimal total=BigDecimal.ZERO;
    for(CartItem i:cart) total=total.add(i.getProduct().getSalePrice().multiply(BigDecimal.valueOf(i.getQuantity())));
    totalText.setText("Total: ₹"+total.setScale(2,java.math.RoundingMode.HALF_UP));
  }

  private void saveThenPrint() {
    if(cart.isEmpty()){Toast.makeText(this,"Scan at least one product",Toast.LENGTH_SHORT).show();return;}
    List<SaleRequest.Item> items=new ArrayList<>();
    for(CartItem i:cart) items.add(new SaleRequest.Item(i.getProduct().getProductId(),i.getQuantity()));
    findViewById(R.id.printButton).setEnabled(false);
    ApiClient.service().createSale(new SaleRequest(items)).enqueue(new Callback<SaleResponse>() {
      @Override public void onResponse(Call<SaleResponse> c,Response<SaleResponse> r) {
        findViewById(R.id.printButton).setEnabled(true);
        if(r.isSuccessful() && r.body()!=null) {
          Toast.makeText(MainActivity.this,"Bill "+r.body().getBillNumber()+" saved",Toast.LENGTH_SHORT).show();
          startPrint(r.body()); // printing starts only after server confirms commit
          cart.clear(); adapter.notifyDataSetChanged(); updateTotal();
        } else Toast.makeText(MainActivity.this,"Save failed. Not printed.",Toast.LENGTH_LONG).show();
      }
      @Override public void onFailure(Call<SaleResponse> c,Throwable t) {
        findViewById(R.id.printButton).setEnabled(true);
        Toast.makeText(MainActivity.this,"Server unavailable. Not printed.",Toast.LENGTH_LONG).show();
      }
    });
  }

  private void startPrint(SaleResponse sale) {
    PrintManager pm=(PrintManager)getSystemService(Context.PRINT_SERVICE);
    String jobName="C-Mart-Bill-"+sale.getBillNumber();
    pm.print(jobName,new BillPrintAdapter(this,sale),new PrintAttributes.Builder()
      .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
      .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build());
  }

  private static class BillPrintAdapter extends PrintDocumentAdapter {
    private final Context context; private final SaleResponse sale;
    BillPrintAdapter(Context c,SaleResponse s){context=c;sale=s;}
    @Override public void onLayout(PrintAttributes oldA,PrintAttributes newA,CancellationSignal signal,LayoutResultCallback cb,Bundle extras) {
      if(signal.isCanceled()){cb.onLayoutCancelled();return;}
      cb.onLayoutFinished(new PrintDocumentInfo.Builder("Bill-"+sale.getBillNumber()+".pdf")
        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(),true);
    }
    @Override public void onWrite(PageRange[] pages,ParcelFileDescriptor dest,CancellationSignal signal,WriteResultCallback cb) {
      PdfDocument pdf=new PdfDocument();
      PdfDocument.PageInfo info=new PdfDocument.PageInfo.Builder(595,842,1).create();
      PdfDocument.Page page=pdf.startPage(info); Canvas canvas=page.getCanvas();
      Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); paint.setColor(Color.BLACK); paint.setTextSize(18);
      int y=45; canvas.drawText("C MART",40,y,paint); paint.setTextSize(12); y+=28;
      canvas.drawText("Bill No: "+sale.getBillNumber(),40,y,paint); y+=20;
      canvas.drawText("Date: "+sale.getBillDate(),40,y,paint); y+=28;
      canvas.drawText("Product",40,y,paint); canvas.drawText("Qty",330,y,paint);
      canvas.drawText("Rate",390,y,paint); canvas.drawText("Amount",470,y,paint); y+=18;
      canvas.drawLine(40,y,550,y,paint); y+=22;
      for(SaleResponse.Line line:sale.getItems()) {
        if(y>770) break;
        canvas.drawText(line.getProductName(),40,y,paint);
        canvas.drawText(String.valueOf(line.getQuantity()),330,y,paint);
        canvas.drawText(line.getSalePrice().toPlainString(),390,y,paint);
        canvas.drawText(line.getLineTotal().toPlainString(),470,y,paint); y+=22;
      }
      y+=15; paint.setTextSize(16);
      canvas.drawText("TOTAL: Rs. "+sale.getTotalAmount(),380,y,paint);
      pdf.finishPage(page);
      try(FileOutputStream out=new FileOutputStream(dest.getFileDescriptor())) {
        pdf.writeTo(out); cb.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
      } catch(Exception e){cb.onWriteFailed(e.getMessage());}
      finally {pdf.close();}
    }
  }
}

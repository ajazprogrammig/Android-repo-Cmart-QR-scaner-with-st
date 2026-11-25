package com.cmart.billing.ui;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.cmart.billing.R;
import com.cmart.billing.model.CartItem;
import java.math.BigDecimal;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.Holder> {
  public interface Listener { void changed(); }
  private final List<CartItem> items; private final Listener listener;
  public CartAdapter(List<CartItem> items, Listener listener){this.items=items;this.listener=listener;}
  @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup p,int v){
    return new Holder(LayoutInflater.from(p.getContext()).inflate(R.layout.row_product,p,false));
  }
  @Override public void onBindViewHolder(@NonNull Holder h,int pos){
    CartItem item=items.get(pos);
    h.name.setText(item.getProduct().getProductName()+" (ID: "+item.getProduct().getProductId()+")");
    h.price.setText("MRP ₹"+item.getProduct().getMrp()+" | Sale ₹"+item.getProduct().getSalePrice());
    h.qty.setText(String.valueOf(item.getQuantity()));
    h.plus.setOnClickListener(v->{item.setQuantity(item.getQuantity()+1);notifyItemChanged(h.getBindingAdapterPosition());listener.changed();});
    h.minus.setOnClickListener(v->{if(item.getQuantity()>1){item.setQuantity(item.getQuantity()-1);notifyItemChanged(h.getBindingAdapterPosition());listener.changed();}});
    h.remove.setOnClickListener(v->{int i=h.getBindingAdapterPosition();if(i!=RecyclerView.NO_POSITION){items.remove(i);notifyItemRemoved(i);listener.changed();}});
  }
  @Override public int getItemCount(){return items.size();}
  static class Holder extends RecyclerView.ViewHolder {
    TextView name,price,qty; Button plus,minus,remove;
    Holder(View v){super(v);name=v.findViewById(R.id.nameText);price=v.findViewById(R.id.priceText);
      qty=v.findViewById(R.id.quantityText);plus=v.findViewById(R.id.plusButton);
      minus=v.findViewById(R.id.minusButton);remove=v.findViewById(R.id.removeButton);}
  }
}

package com.dinelink.staff;

import com.dinelink.core.data.TableRepository;
import com.dinelink.core.data.ConfigRepository;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dinelink.core.model.DiningTable;
import com.dinelink.core.model.Restaurant;
import com.dinelink.core.ui.BaseFragment;
import com.dinelink.staff.databinding.FragmentOwnerListBinding;
import com.dinelink.staff.databinding.ItemQrCardBinding;

import java.util.ArrayList;
import java.util.List;

/** Owner: every table's QR card in a grid, with "Print all". */
public class QrCodesFragment extends BaseFragment {

    private FragmentOwnerListBinding b;
    private List<DiningTable> tables = new ArrayList<>();
    private Restaurant restaurant = new Restaurant();
    private final CardAdapter adapter = new CardAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle s) {
        b = FragmentOwnerListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        b.title.setText("QR codes");
        OwnerListHeader.back(b, (OwnerActivity) requireActivity());
        OwnerListHeader.primary(b, "Print all", v -> printAll());
        OwnerListHeader.hint(b, "Each code opens an HTTPS link, so it works with or without the app installed. "
                + "Print on sticker paper or table-top cards.");

        int columns = getResources().getInteger(R.integer.floor_columns) - 1; // 2 on phones, 3 on tablets
        b.list.setLayoutManager(new GridLayoutManager(getContext(), columns));
        b.list.setAdapter(adapter);

        listen(ConfigRepository.observeRestaurant(r -> {
            restaurant = r;
            adapter.notifyDataSetChanged();
        }));
        listen(TableRepository.observeTables(list -> {
            tables = list;
            adapter.notifyDataSetChanged();
            b.primaryButton.setText("Print all " + list.size());
        }));
    }

    /** One print job with a page per table (see QrPrintAdapter). */
    private void printAll() {
        if (tables.isEmpty()) return;
        QrPrintAdapter.print(requireContext(), restaurant.name, new ArrayList<>(tables));
    }

    private class CardAdapter extends RecyclerView.Adapter<CardAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final ItemQrCardBinding b;
            Holder(ItemQrCardBinding b) { super(b.getRoot()); this.b = b; }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(ItemQrCardBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            DiningTable t = tables.get(position);
            h.b.restaurant.setText(restaurant.name);
            h.b.tableName.setText(t.label != null && !t.label.isEmpty() ? t.label : "Table " + t.number);
            h.b.qrImage.setImageBitmap(QrHelper.qr(QrHelper.linkFor(t.id), 400));
            h.b.url.setText(QrHelper.linkFor(t.id).replace("https://", ""));
        }

        @Override
        public int getItemCount() { return tables.size(); }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}

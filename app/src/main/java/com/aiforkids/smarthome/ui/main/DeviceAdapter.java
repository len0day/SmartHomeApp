package com.aiforkids.smarthome.ui.main;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.aiforkids.smarthome.R;
import com.aiforkids.smarthome.domain.model.BoundDevice;
import com.aiforkids.smarthome.domain.model.DeviceIcons;
import com.google.android.material.button.MaterialButton;

public class DeviceAdapter extends ListAdapter<BoundDevice, DeviceAdapter.ViewHolder> {

    private final OnDeviceClickListener controlListener;
    private final OnDeviceClickListener editListener;
    private final OnDeviceClickListener unbindListener;

    public interface OnDeviceClickListener {
        void onClick(BoundDevice device);
    }

    public DeviceAdapter(OnDeviceClickListener controlListener,
                         OnDeviceClickListener editListener,
                         OnDeviceClickListener unbindListener) {
        super(DIFF_CALLBACK);
        this.controlListener = controlListener;
        this.editListener = editListener;
        this.unbindListener = unbindListener;
    }

    private static final DiffUtil.ItemCallback<BoundDevice> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<BoundDevice>() {
                @Override
                public boolean areItemsTheSame(@NonNull BoundDevice oldItem, @NonNull BoundDevice newItem) {
                    return oldItem.getId().equals(newItem.getId());
                }

                @Override
                public boolean areContentsTheSame(@NonNull BoundDevice oldItem, @NonNull BoundDevice newItem) {
                    return oldItem.getDeviceName().equals(newItem.getDeviceName()) &&
                           oldItem.getRoom().equals(newItem.getRoom()) &&
                           oldItem.getState() == newItem.getState();
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_device, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BoundDevice device = getItem(position);
        holder.bind(device, controlListener, editListener, unbindListener);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvIcon;
        private final TextView tvDeviceName;
        private final TextView tvInfo;
        private final TextView tvRoom;
        private final TextView tvCapabilities;
        private final MaterialButton btnControl;
        private final MaterialButton btnEdit;
        private final MaterialButton btnUnbind;

        ViewHolder(View itemView) {
            super(itemView);
            tvIcon = itemView.findViewById(R.id.tvIcon);
            tvDeviceName = itemView.findViewById(R.id.tvDeviceName);
            tvInfo = itemView.findViewById(R.id.tvInfo);
            tvRoom = itemView.findViewById(R.id.tvRoom);
            tvCapabilities = itemView.findViewById(R.id.tvCapabilities);
            btnControl = itemView.findViewById(R.id.btnControl);
            btnEdit = itemView.findViewById(R.id.btnEdit);
            btnUnbind = itemView.findViewById(R.id.btnUnbind);
        }

        void bind(BoundDevice device,
                  OnDeviceClickListener controlListener,
                  OnDeviceClickListener editListener,
                  OnDeviceClickListener unbindListener) {
            tvIcon.setText(DeviceIcons.getIcon(device.getDeviceType()));
            tvDeviceName.setText(device.getDeviceName());
            tvInfo.setText(device.isOnline() ? "在线" : "离线");

            String room = device.getRoom();
            tvRoom.setVisibility(room != null && !room.isEmpty() ? View.VISIBLE : View.GONE);
            tvRoom.setText(room);

            // 显示能力标签
            StringBuilder caps = new StringBuilder();
            if (device.getCapabilities() != null) {
                for (var cap : device.getCapabilities()) {
                    if (caps.length() > 0) caps.append(" ");
                    caps.append("[").append(DeviceIcons.getLabel(cap.getDomain())).append("]");
                }
            }
            tvCapabilities.setText(caps.toString());

            // 按钮设置
            btnControl.setText("控制");
            btnControl.setVisibility(View.VISIBLE);
            btnControl.setOnClickListener(v -> controlListener.onClick(device));

            btnEdit.setVisibility(View.VISIBLE);
            btnEdit.setText(R.string.edit);
            btnEdit.setOnClickListener(v -> editListener.onClick(device));

            btnUnbind.setVisibility(View.VISIBLE);
            btnUnbind.setText(R.string.unbind);
            btnUnbind.setOnClickListener(v -> unbindListener.onClick(device));
        }
    }
}
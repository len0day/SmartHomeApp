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
import com.aiforkids.smarthome.domain.model.DeviceCapability;
import com.aiforkids.smarthome.domain.model.DiscoveredDevice;
import com.aiforkids.smarthome.domain.model.DeviceIcons;
import com.google.android.material.button.MaterialButton;

public class DiscoveredDeviceAdapter extends ListAdapter<DiscoveredDevice, DiscoveredDeviceAdapter.ViewHolder> {

    private final OnDeviceClickListener listener;

    public interface OnDeviceClickListener {
        void onClick(DiscoveredDevice device);
    }

    public DiscoveredDeviceAdapter(OnDeviceClickListener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<DiscoveredDevice> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<DiscoveredDevice>() {
                @Override
                public boolean areItemsTheSame(@NonNull DiscoveredDevice oldItem, @NonNull DiscoveredDevice newItem) {
                    return oldItem.getHaDeviceId() != null && oldItem.getHaDeviceId().equals(newItem.getHaDeviceId()) ||
                           (oldItem.getEntityId() != null && oldItem.getEntityId().equals(newItem.getEntityId()));
                }

                @Override
                public boolean areContentsTheSame(@NonNull DiscoveredDevice oldItem, @NonNull DiscoveredDevice newItem) {
                    return oldItem.getName().equals(newItem.getName());
                }
            };

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_discovered_device, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position), listener);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvIcon;
        private final TextView tvDeviceName;
        private final TextView tvRoom;
        private final TextView tvOnlineStatus;
        private final TextView tvDeviceType;
        private final TextView tvCapabilities;
        private final MaterialButton btnBind;

        ViewHolder(View itemView) {
            super(itemView);
            tvIcon = itemView.findViewById(R.id.tvIcon);
            tvDeviceName = itemView.findViewById(R.id.tvDeviceName);
            tvRoom = itemView.findViewById(R.id.tvRoom);
            tvOnlineStatus = itemView.findViewById(R.id.tvOnlineStatus);
            tvDeviceType = itemView.findViewById(R.id.tvDeviceType);
            tvCapabilities = itemView.findViewById(R.id.tvCapabilities);
            btnBind = itemView.findViewById(R.id.btnBind);
        }

        void bind(DiscoveredDevice device, OnDeviceClickListener listener) {
            tvIcon.setText(DeviceIcons.getIcon(device.getDeviceType()));
            tvDeviceName.setText(device.getName());
            tvRoom.setText(device.getArea());

            tvOnlineStatus.setText(device.isOnline() ? "在线" : "离线");
            tvOnlineStatus.setTextColor(itemView.getContext().getColor(
                device.isOnline() ? R.color.success : R.color.text_hint));

            tvDeviceType.setText(DeviceIcons.getLabel(device.getDeviceType()));

            StringBuilder caps = new StringBuilder();
            if (device.getCapabilities() != null) {
                for (DeviceCapability cap : device.getCapabilities()) {
                    if (caps.length() > 0) caps.append(" ");
                    caps.append("[").append(DeviceIcons.getLabel(cap.getDomain())).append("]");
                }
            }
            tvCapabilities.setText(caps.toString());

            btnBind.setText(device.isBound() ? "已绑定" : itemView.getContext().getString(R.string.bind));
            btnBind.setEnabled(!device.isBound());
            btnBind.setOnClickListener(v -> {
                if (!device.isBound()) {
                    listener.onClick(device);
                }
            });
        }
    }
}
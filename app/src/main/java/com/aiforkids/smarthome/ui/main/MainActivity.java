package com.aiforkids.smarthome.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.aiforkids.smarthome.R;
import com.aiforkids.smarthome.SmartHomeApplication;
import com.aiforkids.smarthome.data.api.HAStatusResponse;
import com.aiforkids.smarthome.data.api.XiaomiStatusResponse;
import com.aiforkids.smarthome.data.repository.SmartHomeRepository;
import com.aiforkids.smarthome.databinding.ActivityMainBinding;
import com.aiforkids.smarthome.databinding.DialogConfigBinding;
import com.aiforkids.smarthome.domain.model.BoundDevice;
import com.aiforkids.smarthome.domain.model.DiscoveredDevice;
import com.aiforkids.smarthome.domain.model.HAConfig;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private MainViewModel viewModel;
    private DeviceAdapter deviceAdapter;
    private DiscoveredDeviceAdapter discoveredAdapter;
    private SmartHomeRepository repository;
    private boolean xiaomiConfigured = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        repository = ((SmartHomeApplication) getApplication()).getAppComponent().getRepository();

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupToolbar();
        setupViewModel();
        setupRecyclerViews();
        setupClickListeners();
        observeViewModel();
    }

    private void setupToolbar() {
        binding.toolbar.setTitle(R.string.app_name);
        binding.btnSettings.setOnClickListener(v -> showConfigDialog());
    }

    private void setupViewModel() {
        MainViewModelFactory factory = new MainViewModelFactory(repository);
        viewModel = new ViewModelProvider(this, factory).get(MainViewModel.class);
    }

    private void setupRecyclerViews() {
        // 已绑定设备列表
        deviceAdapter = new DeviceAdapter(
            device -> viewModel.loadDeviceState(device.getId()),
            device -> showEditDeviceDialog(device),
            device -> showUnbindConfirmDialog(device)
        );
        binding.recyclerDevices.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerDevices.setAdapter(deviceAdapter);

        // 发现设备列表
        discoveredAdapter = new DiscoveredDeviceAdapter(device -> {
            showBindDeviceDialog(device);
        });
        binding.recyclerDiscovered.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerDiscovered.setAdapter(discoveredAdapter);
    }

    private void setupClickListeners() {
        binding.swipeRefresh.setOnRefreshListener(() -> {
            viewModel.refresh();
        });

        binding.btnDiscover.setOnClickListener(v -> {
            viewModel.discoverDevices();
            showDiscoverSection(true);
        });

        binding.btnCloseDiscover.setOnClickListener(v -> {
            showDiscoverSection(false);
        });

        binding.btnSetupConfig.setOnClickListener(v -> showConfigDialog());

        binding.btnApiTester.setOnClickListener(v -> {
            if (repository.getHAConfig() != null &&
                    repository.getHAConfig().getUrl() != null &&
                    !repository.getHAConfig().getUrl().isEmpty()) {
                Intent intent = new Intent(this, HAApiTesterActivity.class);
                startActivity(intent);
            } else {
                Toast.makeText(this, "请先配置 HA", Toast.LENGTH_SHORT).show();
            }
        });

        // 小米按钮
        binding.btnXiaomiInstall.setOnClickListener(v -> {
            viewModel.installXiaomi();
        });

        binding.btnXiaomiConfigure.setOnClickListener(v -> {
            XiaomiStatusResponse status = viewModel.getXiaomiStatus().getValue();
            XiaomiConfigFlowDialog dialog = new XiaomiConfigFlowDialog(this, viewModel, status);
            dialog.show();

            // Listen for flow updates
            viewModel.getXiaomiFlow().observe(this, flow -> {
                if (flow != null) {
                    dialog.showStep(flow);
                }
            });
        });

        binding.btnXiaomiUnbind.setOnClickListener(v -> {
            showXiaomiUnbindConfirm();
        });

        binding.btnRefreshHA.setOnClickListener(v -> {
            viewModel.refreshHAStatus();
        });
    }

    private void observeViewModel() {
        viewModel.getIsConfigured().observe(this, isConfigured -> {
            binding.layoutNoConfig.setVisibility(isConfigured ? View.GONE : View.VISIBLE);
            binding.layoutDevices.setVisibility(isConfigured ? View.VISIBLE : View.GONE);
            if (!isConfigured) {
                showDiscoverSection(false);
            }
        });

        viewModel.getIsLoading().observe(this, isLoading -> {
            binding.swipeRefresh.setRefreshing(isLoading);
        });

        viewModel.getDevices().observe(this, devices -> {
            deviceAdapter.submitList(devices);
        });

        viewModel.getDiscoveredDevices().observe(this, devices -> {
            discoveredAdapter.submitList(devices);
            binding.tvDiscoverEmpty.setVisibility(
                devices == null || devices.isEmpty() ? View.VISIBLE : View.GONE
            );
        });

        viewModel.getError().observe(this, error -> {
            if (error != null && !error.isEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                viewModel.clearError();
            }
        });

        viewModel.getDeviceState().observe(this, state -> {
            if (state != null) {
                showControlDialog(state, null);  // 暂时不用 allStates
            }
        });

        viewModel.getAllDeviceStates().observe(this, states -> {
            // States updated
        });

        viewModel.getXiaomiStatus().observe(this, status -> {
            updateXiaomiStatusUI(status);
        });

        viewModel.getHaStatus().observe(this, status -> {
            updateHAStatusUI(status);
        });

        viewModel.getXiaomiFlow().observe(this, flow -> {
            if (flow != null && flow.getStep() != null) {
                showXiaomiConfigFlowDialog(flow);
            }
        });
    }

    private void updateXiaomiStatusUI(XiaomiStatusResponse status) {
        if (status == null) {
            binding.viewXiaomiStatus.setBackgroundResource(R.drawable.shape_circle_red);
            binding.tvXiaomiAccount.setText(R.string.not_bound);
            binding.btnXiaomiInstall.setVisibility(View.VISIBLE);
            binding.btnXiaomiConfigure.setVisibility(View.GONE);
            binding.btnXiaomiUnbind.setVisibility(View.GONE);
            xiaomiConfigured = false;
            return;
        }

        // XiaomiStatusResponse has: configured, account, message
        // Need to check if we have the isConfigured method or use installed field
        boolean configured = status.isConfigured();
        xiaomiConfigured = configured;
        if (configured) {
            binding.viewXiaomiStatus.setBackgroundResource(R.drawable.shape_circle_green);
            String account = status.getAccount();
            binding.tvXiaomiAccount.setText(account != null ? account : getString(R.string.bound));
            binding.btnXiaomiInstall.setVisibility(View.GONE);
            binding.btnXiaomiConfigure.setVisibility(View.GONE);
            binding.btnXiaomiUnbind.setVisibility(View.VISIBLE);
        } else {
            binding.viewXiaomiStatus.setBackgroundResource(R.drawable.shape_circle_red);
            String message = status.getMessage();
            // Show configure button if installed (has version) or message contains success
            boolean isInstalled = status.isInstalled() || (message != null && (message.contains("已安装") || message.contains("成功")));
            if (isInstalled) {
                binding.tvXiaomiAccount.setText(status.getVersion() != null ? "v" + status.getVersion() : "已安装");
                binding.btnXiaomiInstall.setVisibility(View.GONE);
                binding.btnXiaomiConfigure.setVisibility(View.VISIBLE);
            } else {
                binding.tvXiaomiAccount.setText(R.string.not_bound);
                binding.btnXiaomiInstall.setVisibility(View.VISIBLE);
                binding.btnXiaomiConfigure.setVisibility(View.GONE);
            }
            binding.btnXiaomiUnbind.setVisibility(View.GONE);
        }
    }

    private void updateHAStatusUI(HAStatusResponse status) {
        if (status == null) {
            binding.viewHaStatus.setBackgroundResource(R.drawable.shape_circle_red);
            binding.tvHaStatus.setText(R.string.offline);
            return;
        }

        if (status.isOnline()) {
            binding.viewHaStatus.setBackgroundResource(R.drawable.shape_circle_green);
            binding.tvHaStatus.setText("在线 · " + status.getEntityCount() + " 个实体");
        } else {
            binding.viewHaStatus.setBackgroundResource(R.drawable.shape_circle_red);
            binding.tvHaStatus.setText(status.getMessage() != null ? status.getMessage() : getString(R.string.offline));
        }
    }

    private void showXiaomiUnbindConfirm() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.confirm_xiaomi_unbind)
            .setMessage(R.string.confirm_xiaomi_unbind_message)
            .setPositiveButton(R.string.unbind, (d, w) -> viewModel.unbindXiaomi())
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void showXiaomiConfigFlowDialog(Object flowResponse) {
        // TODO: 实现小米配置流程对话框
        Toast.makeText(this, "配置流程功能开发中", Toast.LENGTH_SHORT).show();
    }

    private void showDiscoverSection(boolean show) {
        binding.layoutDiscover.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    public void showConfigDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, R.style.Theme_SmartHome_BottomSheet);
        DialogConfigBinding binding = DialogConfigBinding.inflate(getLayoutInflater());
        dialog.setContentView(binding.getRoot());

        // Load existing HA config
        HAConfig haConfig = repository.getHAConfig();
        if (haConfig != null) {
            binding.etHaUrl.setText(haConfig.getUrl());
            binding.etHaToken.setText(haConfig.getToken());
        }

        binding.getRoot().findViewById(R.id.btnSave).setOnClickListener(v -> {
            String haUrl = binding.etHaUrl.getText() != null ? binding.etHaUrl.getText().toString().trim() : "";
            String haToken = binding.etHaToken.getText() != null ? binding.etHaToken.getText().toString().trim() : "";

            if (!haUrl.isEmpty() && !haToken.isEmpty()) {
                viewModel.saveConfig(haUrl, haToken, "");
                dialog.dismiss();
            } else {
                Toast.makeText(this, "请填写 HA 地址和 Token", Toast.LENGTH_SHORT).show();
            }
        });

        binding.getRoot().findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void showBindDeviceDialog(DiscoveredDevice device) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_bind_device, null);
        TextInputEditText etDeviceName = dialogView.findViewById(R.id.etDeviceName);
        TextInputEditText etRoom = dialogView.findViewById(R.id.etRoom);
        etDeviceName.setText(device.getName());

        new AlertDialog.Builder(this)
            .setTitle(R.string.bind_device)
            .setView(dialogView)
            .setPositiveButton(R.string.bind, (d, w) -> {
                String name = etDeviceName.getText() != null ? etDeviceName.getText().toString().trim() : "";
                String room = etRoom.getText() != null ? etRoom.getText().toString().trim() : "";
                if (!name.isEmpty()) {
                    viewModel.bindDevice(device, name, room);
                }
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void showEditDeviceDialog(BoundDevice device) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_bind_device, null);
        TextInputEditText etDeviceName = dialogView.findViewById(R.id.etDeviceName);
        TextInputEditText etRoom = dialogView.findViewById(R.id.etRoom);
        etDeviceName.setText(device.getDeviceName());
        etRoom.setText(device.getRoom());

        new AlertDialog.Builder(this)
            .setTitle(R.string.edit_device)
            .setView(dialogView)
            .setPositiveButton(R.string.save, (d, w) -> {
                String name = etDeviceName.getText() != null ? etDeviceName.getText().toString().trim() : "";
                String room = etRoom.getText() != null ? etRoom.getText().toString().trim() : "";
                viewModel.updateDevice(device.getId(), name, room);
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void showUnbindConfirmDialog(BoundDevice device) {
        new AlertDialog.Builder(this)
            .setTitle(R.string.confirm_unbind)
            .setMessage(getString(R.string.confirm_unbind_message, device.getDeviceName()))
            .setPositiveButton(R.string.unbind, (d, w) -> viewModel.unbindDevice(device.getId()))
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void showControlDialog(MainViewModel.DeviceStateWithDevice state, Map<String, Map<String, Object>> allStates) {
        DeviceControlDialog dialog = DeviceControlDialog.newInstance(state, allStates);
        dialog.setOnControlListener(action -> viewModel.controlDevice(state.getDevice().getId(), action));
        dialog.show(getSupportFragmentManager(), "control");
    }

    @Override
    protected void onResume() {
        super.onResume();
        viewModel.refresh();
        viewModel.refreshXiaomiStatus();
        viewModel.refreshHAStatus();
    }
}
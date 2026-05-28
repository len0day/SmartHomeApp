package com.aiforkids.smarthome.ui.main;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.aiforkids.smarthome.data.repository.SmartHomeRepository;

public class MainViewModelFactory implements ViewModelProvider.Factory {
    private final SmartHomeRepository repository;

    public MainViewModelFactory(SmartHomeRepository repository) {
        this.repository = repository;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(MainViewModel.class)) {
            return (T) new MainViewModel(repository);
        }
        throw new IllegalArgumentException("Unknown ViewModel class");
    }
}
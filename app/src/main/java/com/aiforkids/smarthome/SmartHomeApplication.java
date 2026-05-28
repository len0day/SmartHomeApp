package com.aiforkids.smarthome;

import android.app.Application;

public class SmartHomeApplication extends Application {

    private AppComponent appComponent;

    @Override
    public void onCreate() {
        super.onCreate();
        appComponent = new AppComponent(this);
    }

    public AppComponent getAppComponent() {
        return appComponent;
    }
}
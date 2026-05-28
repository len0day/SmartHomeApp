package com.aiforkids.smarthome.domain.model;

import java.util.HashMap;
import java.util.Map;

/**
 * 设备类型图标工具类
 */
public class DeviceIcons {
    private static final Map<String, String> icons = new HashMap<>();
    private static final Map<String, String> labels = new HashMap<>();

    static {
        icons.put("light", "💡");
        icons.put("switch", "🔌");
        icons.put("climate", "❄️");
        icons.put("cover", "🪟");
        icons.put("fan", "🌀");
        icons.put("media_player", "📺");
        icons.put("humidifier", "💧");
        icons.put("sensor", "🌡️");
        icons.put("button", "🔘");
        icons.put("number", "📊");
        icons.put("select", "📋");

        labels.put("light", "灯光");
        labels.put("switch", "开关");
        labels.put("climate", "温控");
        labels.put("cover", "窗帘");
        labels.put("fan", "风扇");
        labels.put("media_player", "媒体");
        labels.put("humidifier", "加湿器");
        labels.put("sensor", "传感器");
        labels.put("button", "按键");
        labels.put("number", "数值");
        labels.put("select", "选择");
    }

    public static String getIcon(String domain) {
        return icons.getOrDefault(domain, "🔌");
    }

    public static String getLabel(String domain) {
        return labels.getOrDefault(domain, domain);
    }
}
package com.zcshou.gogogo;

import android.os.Build;

import java.util.Locale;

/** On-device text guides. Menu names can vary between OS versions of the same brand. */
enum DeveloperOptionsGuide {
    XIAOMI("小米／Redmi",
            "设置 → 我的设备或关于手机 → 全部参数与信息。连续点「OS 版本」或「MIUI 版本」，直到出现开启提示。",
            "设置 → 更多设置 → 开发者选项",
            "https://www.mi.com/global/support/faq/details/KA-168765/"),
    OPPO("OPPO／一加／realme",
            "设置 → 关于本机或关于手机 → 版本信息。连续点「版本号」通常 7 次，直到出现开启提示。",
            "设置 → 系统与更新或其他设置 → 开发者选项",
            "https://support.oppo.com/au/answer/?aid=neu9332"),
    VIVO("vivo／iQOO",
            "设置 → 系统管理 → 关于手机 → 版本信息。连续点「软件版本号」7 次，直到出现开启提示。",
            "设置 → 系统管理 → 开发者选项",
            "https://www.vivo.com.cn/instructions/index?androidVersion=13.0&funtouchVersion=13.5&modelName=PD2318&modelNameExt=vivo+Y36s&pageId=233974"),
    HUAWEI("华为／荣耀",
            "设置 → 关于手机。连续点「版本号」或「HarmonyOS 版本号」7 次，按系统提示确认。",
            "设置 → 系统和更新 → 开发人员选项",
            "https://consumer.huawei.com/cn/support/content/zh-cn16125049/"),
    SAMSUNG("三星",
            "设置 → 关于手机 → 软件信息。连续点「编译编号」或「版本号」7 次，按提示确认。",
            "返回设置首页，在底部找「开发者选项」",
            "https://developer.samsung.com/health/data/guide/phone-developer-options.html"),
    ANDROID("通用 Android",
            "设置 → 关于手机。找到「版本号」或「编译编号」，连续点 7 次，按系统提示确认。",
            "返回系统设置，搜索「开发者选项」",
            "https://developer.android.com/studio/debug/dev-options");

    final String device;
    final String enable;
    final String path;
    final String source;

    DeveloperOptionsGuide(String device, String enable, String path, String source) {
        this.device = device;
        this.enable = enable;
        this.path = path;
        this.source = source;
    }

    static DeveloperOptionsGuide current() {
        String brand = (Build.BRAND + " " + Build.MANUFACTURER).toLowerCase(Locale.ROOT);
        if (brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")) return XIAOMI;
        if (brand.contains("oppo") || brand.contains("oneplus") || brand.contains("realme")) return OPPO;
        if (brand.contains("vivo") || brand.contains("iqoo")) return VIVO;
        if (brand.contains("huawei") || brand.contains("honor")) return HUAWEI;
        if (brand.contains("samsung")) return SAMSUNG;
        return ANDROID;
    }
}

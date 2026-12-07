package com.rent2start.common.models;

public class DashboardStat {
    public String label;
    public String value;
    public int iconRes;
    public int containerColorRes;
    public String trend; // "up", "down", "neutral"

    public DashboardStat(String label, String value, int iconRes, int containerColorRes, String trend) {
        this.label = label;
        this.value = value;
        this.iconRes = iconRes;
        this.containerColorRes = containerColorRes;
        this.trend = trend;
    }
}
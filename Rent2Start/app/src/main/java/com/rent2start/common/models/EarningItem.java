package com.rent2start.common.models;

public class EarningItem {
    public String label;
    public String period;
    public double value;
    public int iconRes;
    public int containerColorRes;

    public EarningItem(String label, String period, double value, int iconRes, int containerColorRes) {
        this.label = label;
        this.period = period;
        this.value = value;
        this.iconRes = iconRes;
        this.containerColorRes = containerColorRes;
    }
}
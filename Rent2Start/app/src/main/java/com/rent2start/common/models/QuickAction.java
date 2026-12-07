package com.rent2start.common.models;

public class QuickAction {
    public String title;
    public String subtitle;
    public int iconRes;
    public int containerColorRes;
    public String actionId; // Identifier for the action to handle

    public QuickAction(String title, String subtitle, int iconRes, int containerColorRes, String actionId) {
        this.title = title;
        this.subtitle = subtitle;
        this.iconRes = iconRes;
        this.containerColorRes = containerColorRes;
        this.actionId = actionId;
    }
}
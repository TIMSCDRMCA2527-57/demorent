package com.rent2start.common;

public class PricingEngine {

    public static final double DAILY_DIVISOR = 29.0;
    public static final double WEEKLY_DIVISOR = 27.5;
    public static final double WEEKLY_MULTIPLIER = 6.0;
    public static final double QUARTERLY_MULTIPLIER = 2.6;
    public static final double HALF_YEARLY_MULTIPLIER = 5.5;
    public static final double YEARLY_MULTIPLIER = 11.0;

    public static class PricingTiers {
        public Double monthly;
        public Double daily;
        public Double weekly;
        public Double quarterly;
        public Double halfYearly;
        public Double yearly;

        public         PricingTiers(Double monthly) {
            this.monthly = monthly;
        }
    }

    private PricingEngine() {}

    public static PricingTiers calculate(Double monthly) {
        if (monthly == null) {
            monthly = 0.0;
        }
        PricingTiers tiers = new PricingTiers(monthly);
        tiers.daily = round2(monthly / DAILY_DIVISOR);
        tiers.weekly = round2((monthly / WEEKLY_DIVISOR) * WEEKLY_MULTIPLIER);
        tiers.quarterly = round2(monthly * QUARTERLY_MULTIPLIER);
        tiers.halfYearly = round2(monthly * HALF_YEARLY_MULTIPLIER);
        tiers.yearly = round2(monthly * YEARLY_MULTIPLIER);
        return tiers;
    }

    private static Double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}

package com.rent2start.common.utils;

import com.rent2start.common.models.Order;
import com.rent2start.common.models.OrderItem;

import java.util.Locale;

public final class OrderAmountUtils {

    private OrderAmountUtils() {}

    public static double calculateRentalCharge(Order order) {
        double charge = 0;
        if (order != null && order.items != null) {
            for (OrderItem item : order.items) {
                charge += item.unit_price * item.quantity;
            }
        }
        return charge;
    }

    public static double calculateDeposit(Order order) {
        double deposit = 0;
        if (order != null && order.items != null) {
            for (OrderItem item : order.items) {
                deposit += item.deposit * item.quantity;
            }
        }
        return deposit;
    }

    public static double calculateTax(double rentalCharge) {
        return Math.ceil(rentalCharge * 0.18);
    }

    public static double calculateTotal(Order order) {
        double rentalCharge = calculateRentalCharge(order);
        double deposit = calculateDeposit(order);
        double tax = calculateTax(rentalCharge);
        double delivery = order != null ? order.deliveryCharge : 200;
        double platformFee = order != null ? order.platformFee : 20;
        double expressFee = 0;
        if (order != null) {
            if (order.expressFee > 0) {
                expressFee = order.expressFee;
            } else if (order.expressDelivery) {
                expressFee = 50;
            }
        }
        return Math.ceil(rentalCharge + deposit + tax + delivery + platformFee + expressFee);
    }

    public static double calculateDeliveryCharge(Order order) {
        return order != null ? order.deliveryCharge : 200;
    }

    public static double calculatePlatformFee(Order order) {
        return order != null ? order.platformFee : 20;
    }

    public static double calculateExpressFee(Order order) {
        return order != null ? order.expressFee : 0;
    }

    public static String formatAmount(double amount) {
        return String.format(Locale.US, "₹%.0f", Math.ceil(amount));
    }

    public static String formatItemLine(OrderItem item) {
        return String.format(Locale.US, "₹%.0f × %d = ₹%.0f",
                Math.ceil(item.unit_price), item.quantity, Math.ceil(item.unit_price * item.quantity));
    }
}

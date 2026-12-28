package dev.confirmou.message;

record Delivery(Long messageId, int attempt, String orderNumber, String phone, String text) {

}

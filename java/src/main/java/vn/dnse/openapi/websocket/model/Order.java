package vn.dnse.openapi.websocket.model;

import java.math.BigDecimal;

/**
 * Private order event model ported from the Python SDK.
 *
 * @param id order identifier
 * @param side order side (buy/sell code supplied by DNSE)
 * @param accountNo account number associated with the order
 * @param symbol security symbol
 * @param price submitted/order price
 * @param priceSecure secured/reference price supplied by the private feed
 * @param averagePrice average execution price of filled quantity
 * @param quantity original order quantity
 * @param fillQuantity quantity already filled
 * @param canceledQuantity quantity canceled
 * @param leaveQuantity quantity still open/unfilled
 * @param orderType DNSE order type
 * @param orderStatus current order status
 * @param loanPackageId margin/loan package identifier when applicable
 * @param marketType market type, e.g. STOCK
 * @param transDate transaction/trading date string from DNSE
 * @param createdDate order creation timestamp string
 * @param modifiedDate latest order modification timestamp string
 * @param receivedAtEpochMillis local SDK receipt time
 * @param orderCategory optional order category
 * @param stopPrice optional trigger price
 * @param stopOrderPrice optional stop order price
 * @param conditionOperator optional trigger condition
 * @param durationType optional duration type
 * @param durationDateTime optional expiry timestamp
 * @param errorMessage optional error message
 * @param externalOrderId optional external order identifier
 */
public record Order(
        String id, String side, String accountNo, String symbol,
        BigDecimal price, BigDecimal priceSecure, BigDecimal averagePrice,
        long quantity, long fillQuantity, long canceledQuantity, long leaveQuantity,
        String orderType, String orderStatus, long loanPackageId, String marketType,
        String transDate, String createdDate, String modifiedDate,
        long receivedAtEpochMillis,
        String orderCategory, BigDecimal stopPrice, BigDecimal stopOrderPrice,
        String conditionOperator, String durationType, String durationDateTime,
        String errorMessage, Long externalOrderId
) {
    public Order(String id, String side, String accountNo, String symbol,
                 BigDecimal price, BigDecimal priceSecure, BigDecimal averagePrice,
                 long quantity, long fillQuantity, long canceledQuantity, long leaveQuantity,
                 String orderType, String orderStatus, long loanPackageId, String marketType,
                 String transDate, String createdDate, String modifiedDate, long receivedAtEpochMillis) {
        this(id, side, accountNo, symbol, price, priceSecure, averagePrice, quantity,
                fillQuantity, canceledQuantity, leaveQuantity, orderType, orderStatus, loanPackageId,
                marketType, transDate, createdDate, modifiedDate, receivedAtEpochMillis,
                null, null, null, null, null, null, null, null);
    }
}

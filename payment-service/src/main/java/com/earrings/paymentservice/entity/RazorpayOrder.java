package com.earrings.paymentservice.entity;

import com.earrings.paymentservice.dto.CreateRazorpayOrderResponse;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.Map;

/**
 * The JSON that Razorpay returns from POST /orders.
 *
 * Unknown fields are ignored so a Razorpay upgrade cannot break
 * deserialisation, and only what we need is mapped.
 *
 * amount/currency are objects: { "value": 129900, "currency": "INR" }
 * where the value is in the SMALLEST unit -- paise, not rupees.
 * Multiplying by 100 is why "pay Rs. 1299.00" must be sent as 129900.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class RazorpayOrder {

    @JsonProperty("id")
    private String id;

    @JsonProperty("entity")
    private String entity;

    @JsonProperty("amount")
    private Amount amount;

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("receipt")
    private String receipt;

    @JsonProperty("status")
    private String status;

    @JsonProperty("notes")
    private Map<String, String> notes;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Amount {
        @JsonProperty("value")
        private Long value;

        @JsonProperty("currency")
        private String currency;

        public Amount() {
        }

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public Amount(long value) {
            this.value = value;
        }

        public Long getValue() {
            return value;
        }

        public void setValue(Long value) {
            this.value = value;
        }

        public String getCurrency() {
            return currency;
        }

        public void setCurrency(String currency) {
            this.currency = currency;
        }
    }

    /**
     * Everything the browser needs to open the Razorpay checkout.
     * Note there is no secret here -- only the public key id.
     */
    public CreateRazorpayOrderResponse toCheckoutResponse(String keyId, String brandName) {
        return new CreateRazorpayOrderResponse(
                id,
                keyId,
                amount == null ? null : BigDecimal.valueOf(amount.getValue(), 2),
                currency,
                brandName,
                receipt
        );
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEntity() {
        return entity;
    }

    public void setEntity(String entity) {
        this.entity = entity;
    }

    public Amount getAmount() {
        return amount;
    }

    public void setAmount(Amount amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getReceipt() {
        return receipt;
    }

    public void setReceipt(String receipt) {
        this.receipt = receipt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Map<String, String> getNotes() {
        return notes;
    }

    public void setNotes(Map<String, String> notes) {
        this.notes = notes;
    }
}

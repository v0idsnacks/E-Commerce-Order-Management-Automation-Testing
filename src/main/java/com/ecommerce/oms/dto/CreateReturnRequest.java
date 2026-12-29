package com.ecommerce.oms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateReturnRequest {

    @NotBlank(message = "Please provide a reason for the return")
    @Size(max = 500, message = "Reason must be at most 500 characters")
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}

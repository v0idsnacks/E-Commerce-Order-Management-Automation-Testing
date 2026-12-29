package com.ecommerce.oms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ApplyCouponRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(max = 40, message = "Coupon code is too long")
    private String code;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}

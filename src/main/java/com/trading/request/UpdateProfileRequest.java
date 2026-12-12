package com.trading.request;

import lombok.Data;

@Data
public class UpdateProfileRequest {
    private String fullName;
    private String mobile;
    private String dateOfBirth;
    private String nationality;
    private String address;
    private String city;
    private String postcode;
    private String country;
    private String preferredCurrency;
}

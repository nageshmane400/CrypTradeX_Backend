package com.trading.modal;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.trading.domain.USER_ROLE;
import com.trading.domain.UserStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private String fullName;
    private String email;
    private String mobile;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    private UserStatus status= UserStatus.PENDING;

    private boolean isVerified = false;

    @Embedded
    private TwoFactorAuth twoFactorAuth= new TwoFactorAuth();

    private String picture;

    private String dateOfBirth;
    private String nationality;
    private String address;
    private String city;
    private String postcode;
    private String country;
    private String preferredCurrency = "USD";

    private USER_ROLE role= USER_ROLE.ROLE_USER;

}
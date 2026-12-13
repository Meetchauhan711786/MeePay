package com.seven11.merchant.service;

import com.seven11.merchant.dto.request.LoginRequest;
import com.seven11.merchant.dto.response.LoginResponse;
import com.seven11.merchant.dto.response.MerchantResponse;
import com.seven11.merchant.dto.request.MerchantSignupRequest;
import jakarta.validation.Valid;
import org.jspecify.annotations.Nullable;

public interface AuthService {
    MerchantResponse signup(MerchantSignupRequest request);

    LoginResponse login(LoginRequest request);
}

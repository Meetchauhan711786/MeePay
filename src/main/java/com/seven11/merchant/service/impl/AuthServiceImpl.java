package com.seven11.merchant.service.impl;

import com.seven11.common.enums.MerchantStatus;
import com.seven11.common.enums.UserRole;
import com.seven11.common.exceptions.DuplicateResourceException;
import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.merchant.dto.request.LoginRequest;
import com.seven11.merchant.dto.response.LoginResponse;
import com.seven11.merchant.dto.response.MerchantResponse;
import com.seven11.merchant.dto.request.MerchantSignupRequest;
import com.seven11.merchant.entities.AppUser;
import com.seven11.merchant.entities.Merchant;
import com.seven11.merchant.mapper.MerchantMapper;
import com.seven11.merchant.repository.AppUserRepository;
import com.seven11.merchant.repository.MerchantRepository;
import com.seven11.merchant.security.JwtUtil;
import com.seven11.merchant.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final MerchantRepository merchantRepository;
    private final AppUserRepository appUserRepository;
    private final MerchantMapper merchantMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    @Override
    @Transactional
    public MerchantResponse signup(MerchantSignupRequest request) {
        if (merchantRepository.existsByEmail(request.email())){
            throw new DuplicateResourceException("DUPLICATE_MERCHANT_EMAIL",
                     "Merchant with email already exist"+request.email());
        }

       Merchant merchant= merchantMapper.toEntityFromSignUpRequest(request);
        merchant.setStatus(MerchantStatus.PENDING_KYC);

        merchant=merchantRepository.save(merchant);

        AppUser appUser= AppUser.builder()
                .email(request.email())
                .merchant(merchant)

                .passwordHash(passwordEncoder.encode(request.password()))
                .role(UserRole.OWNER)
                .build();
            appUserRepository.save(appUser);

        return merchantMapper.toResponse(merchant);
    }

    @Override
    public LoginResponse login(@Valid LoginRequest request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(),request.password())
        );

        AppUser appUser=appUserRepository.findByEmail(request.email())
                .orElseThrow(()->new ResourceNotFoundException("User",request.email()));

        String token= jwtUtil.generateAccessToken(request.email(),appUser.getMerchant().getId(),appUser.getRole().toString());
        return new LoginResponse(token);
    }
}

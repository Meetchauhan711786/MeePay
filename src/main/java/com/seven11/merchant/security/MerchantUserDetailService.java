package com.seven11.merchant.security;

import com.seven11.common.exceptions.ResourceNotFoundException;
import com.seven11.merchant.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Slf4j
@Service
public class MerchantUserDetailService implements UserDetailsService
{

    private final AppUserRepository appUserRepository;
    @Override

    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {

        return appUserRepository.findByEmail(email)

                .map(UserPrincipal::new)
                .orElseThrow(()->new ResourceNotFoundException("User",email));

    }
}

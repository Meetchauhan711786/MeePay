package com.seven11.merchant.mapper;

import com.seven11.merchant.dto.request.MerchantSignupRequest;
import com.seven11.merchant.dto.response.MerchantResponse;
import com.seven11.merchant.entities.Merchant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface MerchantMapper {

    Merchant toEntityFromSignUpRequest(MerchantSignupRequest merchantSignupRequest);

    @Mapping(source = "status", target = "merchantStatus")
    MerchantResponse toResponse(Merchant merchant);
}

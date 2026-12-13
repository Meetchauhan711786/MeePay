package com.seven11.payment.mapper;

import com.seven11.payment.dto.response.OrderResponse;
import com.seven11.payment.entity.OrderRecord;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OrderMapper
{

    OrderResponse toResponse(OrderRecord order);
}

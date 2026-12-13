package com.seven11.common.exceptions;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)

public record ErrorResponse(
        String errorCode,
        String errorDescription,
        LocalDateTime timeStamp,
        List<FieldError> fieldErrors
){

    public record FieldError(
            String field,
            String message
    ){}
        public static ErrorResponse of(String errorCode, String errorDiscription,List<FieldError>fieldErrors){
            return new ErrorResponse(errorCode,errorDiscription,LocalDateTime.now(),fieldErrors);
        }
    public static ErrorResponse of(String errorCode, String errorDiscription){
        return new ErrorResponse(errorCode,errorDiscription,LocalDateTime.now(),null);
    }

}

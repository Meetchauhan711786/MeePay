package com.seven11.common.exceptions;

import lombok.Getter;

@Getter
public class ResourceNotFoundException extends RuntimeException
{

    private final String resourcecName;
    private final Object identifier;

    public ResourceNotFoundException( String resourcecName, Object identifier) {
        super(resourcecName+" not found "+identifier);
        this.resourcecName = resourcecName;
        this.identifier = identifier;
    }

}

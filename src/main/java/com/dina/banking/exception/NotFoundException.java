package com.dina.banking.exception;

import org.springframework.http.HttpStatus;

public class NotFoundException extends ApiException {

    public NotFoundException(String resource, String id) {
        super(HttpStatus.NOT_FOUND, resource.toUpperCase() + "_NOT_FOUND", resource + " '" + id + "' was not found");
    }
}

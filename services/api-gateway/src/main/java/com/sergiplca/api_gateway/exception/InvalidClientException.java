package com.sergiplca.api_gateway.exception;

public class InvalidClientException extends RuntimeException {

    public InvalidClientException(String detail) {
        super(detail);
    }
}

package com.erp.common;

import org.springframework.http.HttpStatus;

public class NotFoundException extends BusinessException {
    public NotFoundException(String what, Object id) {
        super(what + " not found: " + id, HttpStatus.NOT_FOUND);
    }
}

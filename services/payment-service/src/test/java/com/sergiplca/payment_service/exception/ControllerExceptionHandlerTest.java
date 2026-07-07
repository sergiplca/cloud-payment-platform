package com.sergiplca.payment_service.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

class ControllerExceptionHandlerTest {

    private final ControllerExceptionHandler handler = new ControllerExceptionHandler();

    @Test
    void givenNotFoundExceptionWhenHandleNotFoundThenProblemDetailHasNotFoundStatusTitleAndDetail() {

        var problem = handler.handleNotFound(new NotFoundException("Order with id 1 was not found"));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
        assertThat(problem.getTitle()).isEqualTo("Not Found");
        assertThat(problem.getDetail()).isEqualTo("Order with id 1 was not found");
    }
}
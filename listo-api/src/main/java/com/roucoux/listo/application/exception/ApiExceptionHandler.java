package com.roucoux.listo.application.exception;

import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.BusinessException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.InvalidNameException;
import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import com.roucoux.listo.domain.exception.business.ItemNotFoundException;
import com.roucoux.listo.domain.exception.business.ListNotFoundException;
import com.roucoux.listo.domain.exception.business.MealNotFoundException;
import com.roucoux.listo.domain.exception.business.PasskeyNotFoundException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.exception.business.StoreNotFoundException;
import com.roucoux.listo.domain.exception.technical.TechnicalException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    ProblemDetail handleBusiness(BusinessException exception) {
        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage());
        problem.setTitle("Business rule violated");
        if (exception.code() != null) {
            problem.setProperty("code", exception.code());
        }
        return problem;
    }

    @ExceptionHandler(InvalidNameException.class)
    ProblemDetail handleInvalidName() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Invalid name");
        return problem;
    }

    @ExceptionHandler(PasskeyNotFoundException.class)
    ProblemDetail handleUnknownPasskey() {
        return ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(InvalidRequestException.class)
    ProblemDetail handleInvalidRequest() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Invalid request");
        return problem;
    }

    @ExceptionHandler({
        ArticleNotFoundException.class,
        ItemNotFoundException.class,
        ListNotFoundException.class,
        MealNotFoundException.class,
        RecipeNotFoundException.class,
        StoreNotFoundException.class
    })
    ProblemDetail handleUnknownEntry(BusinessException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setProperty("code", exception.code());
        return problem;
    }

    @ExceptionHandler(HouseholdMissingException.class)
    ProblemDetail handleMissingHousehold() {
        return ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(TechnicalException.class)
    ProblemDetail handleTechnical(TechnicalException exception) {
        log.error("upstream dependency failed: {}", exception.getMessage(), exception);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, exception.getMessage());
        problem.setTitle("Upstream dependency failed");
        return problem;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail handleInvalidParameter() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Invalid request parameter");
        return problem;
    }
}

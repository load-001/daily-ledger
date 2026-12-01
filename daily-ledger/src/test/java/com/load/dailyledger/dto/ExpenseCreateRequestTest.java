package com.load.dailyledger.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseCreateRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private ExpenseCreateRequest validRequest() {
        return new ExpenseCreateRequest(new BigDecimal("35.50"), 1L,
                LocalDate.of(2026, 11, 30), "午饭");
    }

    @Test
    void validRequestHasNoViolation() {
        assertTrue(validator.validate(validRequest()).isEmpty());
    }

    @Test
    void amountZeroIsRejected() {
        ExpenseCreateRequest req = new ExpenseCreateRequest(
                new BigDecimal("0"), 1L, LocalDate.of(2026, 11, 30), null);
        Set<ConstraintViolation<ExpenseCreateRequest>> violations = validator.validate(req);
        assertEquals(1, violations.size());
        assertEquals("金额必须大于 0", violations.iterator().next().getMessage());
    }

    @Test
    void amountWithThreeFractionDigitsIsRejected() {
        ExpenseCreateRequest req = new ExpenseCreateRequest(
                new BigDecimal("12.345"), 1L, LocalDate.of(2026, 11, 30), null);
        Set<ConstraintViolation<ExpenseCreateRequest>> violations = validator.validate(req);
        assertEquals(1, violations.size());
        assertEquals("金额最多两位小数", violations.iterator().next().getMessage());
    }

    @Test
    void categoryIdIsRequired() {
        ExpenseCreateRequest req = new ExpenseCreateRequest(
                new BigDecimal("35.50"), null, LocalDate.of(2026, 11, 30), null);
        Set<ConstraintViolation<ExpenseCreateRequest>> violations = validator.validate(req);
        assertEquals(1, violations.size());
        assertEquals("分类不能为空", violations.iterator().next().getMessage());
    }

    @Test
    void futureDateIsRejected() {
        ExpenseCreateRequest req = new ExpenseCreateRequest(
                new BigDecimal("35.50"), 1L, LocalDate.now().plusDays(1), null);
        Set<ConstraintViolation<ExpenseCreateRequest>> violations = validator.validate(req);
        assertEquals(1, violations.size());
        assertEquals("不能记未来日期", violations.iterator().next().getMessage());
    }

    @Test
    void noteLongerThan200IsRejected() {
        ExpenseCreateRequest req = new ExpenseCreateRequest(
                new BigDecimal("35.50"), 1L, LocalDate.of(2026, 11, 30), "a".repeat(201));
        Set<ConstraintViolation<ExpenseCreateRequest>> violations = validator.validate(req);
        assertEquals(1, violations.size());
        assertEquals("备注最多 200 字", violations.iterator().next().getMessage());
    }
}

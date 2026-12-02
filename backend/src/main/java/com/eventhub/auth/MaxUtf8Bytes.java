package com.eventhub.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Строка не длиннее заданного числа байт в UTF-8. {@code @Size} считает символы, а BCrypt — байты:
 * пароль из 40 кириллических букв проходит {@code @Size(max = 72)}, но занимает 80 байт.
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.ANNOTATION_TYPE, ElementType.CONSTRUCTOR,
		ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {

	int value();

	String message() default "must be at most {value} bytes long";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}

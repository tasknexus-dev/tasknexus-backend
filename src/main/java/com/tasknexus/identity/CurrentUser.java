package com.tasknexus.identity;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * Inyecta en un parámetro de controlador el {@link UserId} del usuario autenticado, leído del
 * claim {@code sub} del JWT. Parte de la API pública de identity, para que los demás contextos no
 * dependan de los detalles del token.
 *
 * <pre>{@code
 * @GetMapping
 * List<ProjectResponse> list(@CurrentUser UserId me) { ... }
 * }</pre>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "T(com.tasknexus.identity.UserId).of(subject)", errorOnInvalidType = true)
public @interface CurrentUser {

}

package com.tasknexus.identity.application;

/** Resultado de registro, login, refresh o cambio de contraseña: el usuario y su nueva sesión. */
public record AuthResult(UserView user, SessionTokens tokens) {

}

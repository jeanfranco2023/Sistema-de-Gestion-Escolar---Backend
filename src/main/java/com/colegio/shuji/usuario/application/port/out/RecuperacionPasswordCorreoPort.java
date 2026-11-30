package com.colegio.shuji.usuario.application.port.out;

public interface RecuperacionPasswordCorreoPort {
  /**
   * Envía el enlace de restablecimiento si el SMTP está configurado; si no hay SMTP configurado
   * degrada de forma segura registrando solo en log de desarrollo y retorna false.
   */
  boolean enviarEnlaceRecuperacion(
      String emailDestino,
      String nombreUsuario,
      String enlaceRecuperacion,
      int expiracionMinutos);
}

package com.colegio.shuji.comunicado.application.port.out;

import java.util.List;

/** Puerto de salida para envío masivo de comunicados oficiales por correo electrónico. */
public interface ComunicadoCorreoPort {

  ResultadoEnvioLote enviarComunicadoEnLote(
      Long comunicadoId, String titulo, String contenido, List<String> correosDestino);

  record ResultadoEnvioLote(
      int totalDestinatarios, int enviados, int fallidos, boolean smtpConfigurado) {}
}

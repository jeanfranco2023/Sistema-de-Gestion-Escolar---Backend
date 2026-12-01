package com.colegio.shuji.tesoreria.application.port.out;

import com.colegio.shuji.tesoreria.application.dto.out.ComprobanteMatriculaPdfDto;

public interface ComprobantePagoCorreoPort {
  void enviarComprobantePago(ComprobanteMatriculaPdfDto datos);
}

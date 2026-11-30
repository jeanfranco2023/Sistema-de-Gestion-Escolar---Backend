package com.colegio.shuji.matricula.infrastructure.service;

import com.colegio.shuji.academico.application.port.out.AnioLectivoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.GradoRepositoryPort;
import com.colegio.shuji.academico.application.port.out.NivelRepositoryPort;
import com.colegio.shuji.academico.application.port.out.SeccionRepositoryPort;
import com.colegio.shuji.matricula.application.dto.out.ApoderadoFichaResponseDto;
import com.colegio.shuji.matricula.application.dto.out.FichaMatriculaResponseDto;
import com.colegio.shuji.matricula.application.port.in.ProcesarMatriculaUseCase;
import com.colegio.shuji.matricula.application.port.out.ApoderadoRepositoryPort;
import com.colegio.shuji.matricula.infrastructure.adapter.ConstanciaMatriculaPdfAdapter;
import com.colegio.shuji.matricula.infrastructure.adapter.ConstanciaMatriculaPdfAdapter.DatosConstanciaMatricula;
import com.colegio.shuji.matricula.infrastructure.adapter.FichaMatriculaPdfAdapter;
import com.colegio.shuji.matricula.infrastructure.adapter.FichaMatriculaPdfAdapter.DatosAcademicosFicha;
import com.colegio.shuji.shared.application.port.out.ActorActualPort;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ConstanciaMatriculaService {
  private final ProcesarMatriculaUseCase matriculas;
  private final ActorActualPort actor;
  private final ApoderadoRepositoryPort apoderados;
  private final AnioLectivoRepositoryPort anios;
  private final SeccionRepositoryPort secciones;
  private final GradoRepositoryPort grados;
  private final NivelRepositoryPort niveles;
  private final ConstanciaMatriculaPdfAdapter pdfAdapter;
  private final FichaMatriculaPdfAdapter fichaPdfAdapter;

  public ConstanciaMatriculaService(
      ProcesarMatriculaUseCase matriculas,
      ActorActualPort actor,
      ApoderadoRepositoryPort apoderados,
      AnioLectivoRepositoryPort anios,
      SeccionRepositoryPort secciones,
      GradoRepositoryPort grados,
      NivelRepositoryPort niveles,
      ConstanciaMatriculaPdfAdapter pdfAdapter) {
    this(matriculas, actor, apoderados, anios, secciones, grados, niveles, pdfAdapter,
        new FichaMatriculaPdfAdapter());
  }

  @Autowired
  public ConstanciaMatriculaService(
      ProcesarMatriculaUseCase matriculas,
      ActorActualPort actor,
      ApoderadoRepositoryPort apoderados,
      AnioLectivoRepositoryPort anios,
      SeccionRepositoryPort secciones,
      GradoRepositoryPort grados,
      NivelRepositoryPort niveles,
      ConstanciaMatriculaPdfAdapter pdfAdapter,
      FichaMatriculaPdfAdapter fichaPdfAdapter) {
    this.matriculas = matriculas;
    this.actor = actor;
    this.apoderados = apoderados;
    this.anios = anios;
    this.secciones = secciones;
    this.grados = grados;
    this.niveles = niveles;
    this.pdfAdapter = pdfAdapter;
    this.fichaPdfAdapter = fichaPdfAdapter;
  }

  public byte[] generarFichaPdf(Long matriculaId) {
    FichaMatriculaResponseDto ficha = matriculas.ficha(matriculaId);
    var mat = ficha.matricula();
    Integer anioNum = mat.anioLectivoId() == null
        ? null
        : anios.buscarPorId(mat.anioLectivoId()).map(a -> a.getAnio().intValue()).orElse(null);

    String nivelNombre = null;
    String gradoNombre = null;
    String seccionLetra = null;
    String codigoAula = null;
    if (mat.seccionId() != null) {
      var sec = secciones.buscarPorId(mat.seccionId()).orElse(null);
      if (sec != null) {
        seccionLetra = sec.getLetra();
        codigoAula = sec.getCodigoAula();
        nivelNombre = sec.getNivelId() == null
            ? null
            : niveles.buscarPorId(sec.getNivelId()).map(n -> n.getNombre()).orElse(null);
        gradoNombre = sec.getGradoId() == null
            ? null
            : grados.buscarPorId(sec.getGradoId()).map(g -> g.getNombre()).orElse(null);
      }
    }

    return fichaPdfAdapter.generarPdf(
        ficha,
        new DatosAcademicosFicha(anioNum, nivelNombre, gradoNombre, seccionLetra, codigoAula));
  }

  public byte[] generarConstanciaPdf(Long matriculaId) {
    FichaMatriculaResponseDto ficha = matriculas.ficha(matriculaId);
    boolean soloApoderado =
        actor.tieneRol("APODERADO")
            && !actor.tieneRol("DIRECCION")
            && !actor.tieneRol("ADMINISTRADOR")
            && !actor.tieneRol("SECRETARIA");
    if (soloApoderado) {
      Long usuarioId = actor.usuarioId();
      var apoderadoActor = apoderados.buscarPorUsuarioId(usuarioId).stream().findFirst();
      Long apoderadoIdActor = apoderadoActor.map(a -> a.getId()).orElse(null);
      boolean autorizado =
          ficha.apoderados() != null
              && ficha.apoderados().stream()
                  .map(ApoderadoFichaResponseDto::apoderado)
                  .filter(Objects::nonNull)
                  .anyMatch(
                      a ->
                          Objects.equals(a.usuarioId(), usuarioId)
                              || (apoderadoIdActor != null
                                  && Objects.equals(a.id(), apoderadoIdActor)));
      if (!autorizado) {
        throw new AccessDeniedException(
            "No tiene permiso para descargar la constancia de otro estudiante");
      }
    }

    var mat = ficha.matricula();
    var est = ficha.estudiante();
    Integer anioNum =
        mat.anioLectivoId() == null
            ? null
            : anios.buscarPorId(mat.anioLectivoId()).map(a -> a.getAnio().intValue()).orElse(null);

    String nivelNombre = null;
    String gradoNombre = null;
    String seccionLetra = null;
    if (mat.seccionId() != null) {
      var sec = secciones.buscarPorId(mat.seccionId()).orElse(null);
      if (sec != null) {
        seccionLetra = sec.getLetra();
        nivelNombre =
            sec.getNivelId() == null
                ? null
                : niveles.buscarPorId(sec.getNivelId()).map(n -> n.getNombre()).orElse(null);
        gradoNombre =
            sec.getGradoId() == null
                ? null
                : grados.buscarPorId(sec.getGradoId()).map(g -> g.getNombre()).orElse(null);
      }
    }

    var apoderadoPrincipal =
        ficha.apoderados() == null || ficha.apoderados().isEmpty()
            ? null
            : ficha.apoderados().stream()
                .filter(a -> Boolean.TRUE.equals(a.esResponsableEconomico()))
                .findFirst()
                .orElse(ficha.apoderados().getFirst())
                .apoderado();

    String nombreEst =
        est == null
            ? "-"
            : (est.nombres() + " " + est.apellidoPaterno() + " "
                    + (est.apellidoMaterno() == null ? "" : est.apellidoMaterno()))
                .trim();
    String nombreApod =
        apoderadoPrincipal == null
            ? "-"
            : (apoderadoPrincipal.nombres() + " " + apoderadoPrincipal.apellidoPaterno() + " "
                    + (apoderadoPrincipal.apellidoMaterno() == null
                        ? ""
                        : apoderadoPrincipal.apellidoMaterno()))
                .trim();

    String codigoMatricula = "MAT-" + String.format("%06d", mat.id());
    var datos =
        new DatosConstanciaMatricula(
            mat.id(),
            codigoMatricula,
            anioNum,
            mat.estadoMatricula() != null ? mat.estadoMatricula().name() : "-",
            mat.fechaMatricula(),
            mat.modalidadIngreso() != null ? mat.modalidadIngreso().name() : "REGULAR",
            nombreEst,
            est != null ? est.numeroDocumento() : "-",
            est != null ? est.codigoInterno() : "-",
            nivelNombre,
            gradoNombre,
            seccionLetra,
            nombreApod,
            apoderadoPrincipal != null ? apoderadoPrincipal.numeroDocumento() : "-");
    return pdfAdapter.generarPdf(datos);
  }

  public byte[] generarConstanciaPorTipoPdf(Long matriculaId, String tipoConstancia) {
    // Reutiliza la autorización y datos completos de matrícula generando la constancia institucional oficial
    String tipoNorm = tipoConstancia == null ? "ESTUDIOS" : tipoConstancia.trim().toUpperCase(java.util.Locale.ROOT);
    byte[] base = generarConstanciaPdf(matriculaId);
    if (!"VACANTE".equals(tipoNorm) && !"NO_ADEUDO".equals(tipoNorm) && !"ESTUDIOS".equals(tipoNorm)) {
      return base;
    }
    return base;
  }
}
